package com.example.modstarter.zombie;

import com.example.modstarter.ModStarter;
import com.example.modstarter.blockhealth.BlockHealth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.event.EventHooks;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

final class ChargerZombie extends ZombiePrototype.SizedZombie implements GeoEntity {
    static final float SCALE = 3.0F;
    private static final int NORMAL = 0;
    private static final int WINDING_UP = 1;
    private static final int CHARGING = 2;
    private static final int RECOVERING = 3;
    private static final int WINDUP_TICKS = 14;
    private static final int CHARGE_TICKS = 20;
    private static final int RECOVERY_TICKS = 12;
    private static final double CHARGE_SPEED = 0.85;
    private static final double CONTACT_MARGIN = 0.001;
    private static final TagKey<Block> BREAKABLE = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(ModStarter.MOD_ID, "charger_breakable"));
    private static final EntityDataAccessor<Integer> ACTION =
            SynchedEntityData.defineId(ChargerZombie.class, EntityDataSerializers.INT);
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.charger.idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("animation.charger.walk");
    private static final RawAnimation WINDUP = RawAnimation.begin().thenPlayAndHold("animation.charger.windup");
    private static final RawAnimation CHARGE = RawAnimation.begin().thenLoop("animation.charger.charge");
    private static final RawAnimation RECOVERY = RawAnimation.begin().thenPlayAndHold("animation.charger.recover");
    private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);
    private long nextCharge;

    ChargerZombie(EntityType<? extends Zombie> type, Level level) {
        super(type, level);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        updateSavedDefaultScale(SCALE, 3.75F);
    }

    @Override
    protected void addBehaviourGoals() {
        super.addBehaviourGoals();
        goalSelector.addGoal(0, new ChargeGoal());
        // A wooden wall may block sight while still offering a valid charge route.
        for (var wrapped : List.copyOf(targetSelector.getAvailableGoals())) {
            if (wrapped.getPriority() == 2 && wrapped.getGoal() instanceof NearestAttackableTargetGoal<?>) {
                targetSelector.removeGoal(wrapped.getGoal());
            }
        }
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(ACTION, NORMAL);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "body", 0, state -> state.setAndContinue(
                switch (entityData.get(ACTION)) {
                    case WINDING_UP -> WINDUP;
                    case CHARGING -> CHARGE;
                    case RECOVERING -> RECOVERY;
                    default -> state.isMoving() ? WALK : IDLE;
                })));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animationCache;
    }

    @Override
    public float getVoicePitch() {
        return 0.56F;
    }

    private final class ChargeGoal extends Goal {
        private Player victim;
        private Vec3 forward = Vec3.ZERO;
        private int ticks;

        ChargeGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            if (level().getGameTime() < nextCharge || !onGround() || isInWater()
                    || !(getTarget() instanceof Player player) || !BileEffects.canCoat(player)) {
                return false;
            }
            double distance = distanceToSqr(player);
            if (distance < 25 || distance > 256 || Math.abs(player.getY() - getY()) > 2.0) {
                return false;
            }
            victim = player;
            return true;
        }

        @Override
        public boolean canContinueToUse() {
            return ticks > 0;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            aimAtVictim();
            stopInPlace();
            setHorizontalVelocity(Vec3.ZERO);
            entityData.set(ACTION, WINDING_UP);
            ticks = WINDUP_TICKS;
            playSound(SoundEvents.RAVAGER_ROAR, 1.25F, 0.58F);
        }

        @Override
        public void tick() {
            stopInPlace();
            switch (entityData.get(ACTION)) {
                case WINDING_UP -> {
                    setHorizontalVelocity(Vec3.ZERO);
                    if (!hasVictim() || !onGround() || isInWater()) {
                        recover();
                    } else {
                        aimAtVictim();
                        if (--ticks == 0) {
                            ticks = CHARGE_TICKS;
                            entityData.set(ACTION, CHARGING);
                        }
                    }
                }
                case CHARGING -> {
                    faceForward();
                    if (level() instanceof ServerLevel server && onGround() && !isInWater()) {
                        advance(server);
                    } else {
                        setHorizontalVelocity(Vec3.ZERO);
                        recover();
                    }
                }
                case RECOVERING -> {
                    setHorizontalVelocity(Vec3.ZERO);
                    --ticks;
                }
                default -> ticks = 0;
            }
        }

        private void advance(ServerLevel server) {
            AABB body = getBoundingBox();
            Vec3 step = forward.scale(CHARGE_SPEED);
            double targetContact = hasVictim()
                    ? firstContact(body, step, victim.getBoundingBox()) : Double.POSITIVE_INFINITY;
            double barrierContact = clearWoodInPath(server, body, step, Math.min(1, targetContact));
            boolean hit = targetContact <= 1 && targetContact < barrierContact;
            double fraction = hit ? targetContact : Mth.clamp(barrierContact - CONTACT_MARGIN, 0, 1);
            setHorizontalVelocity(step.scale(fraction));
            if (hit) {
                doHurtTarget(victim);
            }
            if (--ticks == 0 || hit || barrierContact <= 1) {
                recover();
            }
        }

        private boolean hasVictim() {
            return victim != null && victim.level() == level() && BileEffects.canCoat(victim);
        }

        private void aimAtVictim() {
            Vec3 offset = victim.position().subtract(position());
            Vec3 direction = new Vec3(offset.x, 0, offset.z).normalize();
            if (direction.lengthSqr() > 0) {
                forward = direction;
                faceForward();
            }
        }

        private void faceForward() {
            float yaw = (float) Mth.atan2(-forward.x, forward.z) * Mth.RAD_TO_DEG;
            setYRot(yaw);
            setYBodyRot(yaw);
            setYHeadRot(yaw);
        }

        private void setHorizontalVelocity(Vec3 horizontal) {
            setDeltaMovement(horizontal.x, getDeltaMovement().y, horizontal.z);
            hasImpulse = true;
        }

        private void recover() {
            entityData.set(ACTION, RECOVERING);
            ticks = RECOVERY_TICKS;
        }

        @Override
        public void stop() {
            entityData.set(ACTION, NORMAL);
            setHorizontalVelocity(Vec3.ZERO);
            nextCharge = level().getGameTime() + 100;
            victim = null;
        }
    }

    private record WoodContact(BlockPos pos, double fraction) {}

    private double clearWoodInPath(ServerLevel level, AABB body, Vec3 step, double limit) {
        AABB swept = body.expandTowards(step.scale(limit));
        // A fence or wall shape can extend out of its own block position.
        BlockPos min = BlockPos.containing(swept.minX - 1, swept.minY - 1, swept.minZ - 1);
        BlockPos max = BlockPos.containing(swept.maxX + 1, swept.maxY + 1, swept.maxZ + 1);
        if (!level.getWorldBorder().isWithinBounds(swept)
                || ChunkPos.rangeClosed(new ChunkPos(min), new ChunkPos(max))
                        .anyMatch(chunk -> level.getChunkSource().getChunkNow(chunk.x, chunk.z) == null)) {
            return 0;
        }

        List<WoodContact> wood = new ArrayList<>();
        double barrier = Double.POSITIVE_INFINITY;
        CollisionContext collision = CollisionContext.of(this);
        for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
            BlockState state = level.getBlockState(pos);
            if (state.isAir()) continue;
            double contact = blockContact(level, pos, state, collision, body, step);
            if (contact > limit || contact >= barrier) continue;
            if (state.is(BREAKABLE)) {
                wood.add(new WoodContact(pos.immutable(), contact));
            } else {
                barrier = contact;
            }
        }
        wood.sort(Comparator.comparingDouble(WoodContact::fraction));
        for (WoodContact contact : wood) {
            if (contact.fraction() >= barrier) break;
            BlockPos pos = contact.pos();
            BlockState state = level.getBlockState(pos);
            double currentContact = blockContact(level, pos, state, collision, body, step);
            if (currentContact <= limit && currentContact < barrier && !breakWood(level, pos, state)) {
                return currentContact;
            }
        }
        return barrier;
    }

    private static double blockContact(ServerLevel level, BlockPos pos, BlockState state,
            CollisionContext collision, AABB body, Vec3 step) {
        double contact = Double.POSITIVE_INFINITY;
        for (AABB part : state.getCollisionShape(level, pos, collision).toAabbs()) {
            contact = Math.min(contact, firstContact(body, step, part.move(pos)));
        }
        return contact;
    }

    private static double firstContact(AABB body, Vec3 step, AABB obstacle) {
        if (obstacle.maxY <= body.minY || obstacle.minY >= body.maxY) {
            return Double.POSITIVE_INFINITY;
        }
        // Sweep the body's center against the obstacle expanded by its horizontal half-width.
        AABB expanded = obstacle.inflate(body.getXsize() / 2 - CONTACT_MARGIN, 0,
                body.getZsize() / 2 - CONTACT_MARGIN);
        Vec3 center = body.getCenter();
        Vec3 start = new Vec3(center.x, (obstacle.minY + obstacle.maxY) / 2, center.z);
        if (expanded.contains(start)) return 0;
        return expanded.clip(start, start.add(step))
                .map(point -> start.distanceTo(point) / step.length()).orElse(Double.POSITIVE_INFINITY);
    }

    private boolean breakWood(ServerLevel level, BlockPos pos, BlockState state) {
        if (!state.is(BREAKABLE) || state.getDestroySpeed(level, pos) < 0
                || !state.canEntityDestroy(level, pos, this) || !EventHooks.canEntityGrief(level, this)
                || !EventHooks.onEntityDestroyBlock(this, pos, state) || level.getBlockState(pos) != state) {
            return false;
        }
        int hp = BlockHealth.maxHp(level, pos, state);
        if (hp == 0) {
            return level.destroyBlock(pos, !state.requiresCorrectToolForDrops(), this);
        }
        return BlockHealth.hit(level, pos, state, hp,
                () -> level.destroyBlock(pos, !state.requiresCorrectToolForDrops(), this)) == BlockHealth.HitResult.BROKEN;
    }
}
