package com.example.modstarter.zombie;

import java.util.EnumSet;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

final class VomiterZombie extends ZombiePrototype.SizedZombie {
    // In the neutral pose, the model's feet are at Y=24 and its head starts at Y=-5.9.
    static final float STANDING_HEIGHT = 29.9F / 16.0F;
    static final float SCALE = 4.0F / STANDING_HEIGHT;
    private static final double VOMIT_RANGE = 7;
    private static final double BURST_RADIUS = 4;
    private static final int WINDUP_TICKS = 20;
    private static final int VOMIT_COOLDOWN = 20 * 20;
    private static final int BILE_DURATION = 12 * 20;
    private static final EntityDataAccessor<Boolean> WINDING_UP =
            SynchedEntityData.defineId(VomiterZombie.class, EntityDataSerializers.BOOLEAN);
    private static final DustParticleOptions BILE = new DustParticleOptions(new Vector3f(0.44F, 0.61F, 0.13F), 1.5F);
    private static final DustParticleOptions BLOOD = new DustParticleOptions(new Vector3f(0.52F, 0.045F, 0.055F), 1.6F);

    private int cooldown;

    VomiterZombie(EntityType<? extends Zombie> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        goalSelector.addGoal(1, new VomitGoal());
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(WINDING_UP, false);
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide() && cooldown > 0) {
            cooldown--;
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("VomitCooldown", cooldown);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        updateSavedDefaultScale(SCALE, 2.2F);
        cooldown = Math.max(0, tag.getInt("VomitCooldown"));
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return random.nextInt(4) == 0 ? SoundEvents.SLIME_SQUISH : SoundEvents.ZOMBIE_AMBIENT;
    }

    @Override
    public float getVoicePitch() {
        return super.getVoicePitch() * 0.62F;
    }

    boolean isWindingUp() {
        return entityData.get(WINDING_UP);
    }

    void burst(ServerLevel level) {
        Vec3 center = position().add(0, getBbHeight() * 0.46, 0);
        level.playSound(null, center.x, center.y, center.z, SoundEvents.GENERIC_EXPLODE.value(),
                SoundSource.HOSTILE, 1.0F, 0.68F);
        level.sendParticles(ParticleTypes.EXPLOSION, center.x, center.y, center.z, 1, 0, 0, 0, 0);
        level.sendParticles(BLOOD, center.x, center.y, center.z, 65, 1.0, 0.65, 1.0, 0.14);
        level.sendParticles(BILE, center.x, center.y, center.z, 55, 1.15, 0.38, 1.15, 0.15);
        level.sendParticles(ParticleTypes.ITEM_SLIME, center.x, center.y, center.z, 24, 0.7, 0.38, 0.7, 0.28);
        for (ServerPlayer player : level.players()) {
            Vec3 body = bodyCenter(player);
            if (BileEffects.canCoat(player) && body.distanceToSqr(center) <= BURST_RADIUS * BURST_RADIUS
                    && hasClearPath(level, center, body)) {
                BileEffects.coat(player, BILE_DURATION);
            }
        }
    }

    private void spray(ServerLevel level, Player target) {
        Vec3 mouth = mouthPosition();
        Vec3 direction = bodyCenter(target).subtract(mouth).normalize();
        level.playSound(null, mouth.x, mouth.y, mouth.z, SoundEvents.SLIME_SQUISH, SoundSource.HOSTILE, 1.2F, 0.56F);
        for (double distance = 0.7; distance <= VOMIT_RANGE; distance += 0.65) {
            Vec3 point = mouth.add(direction.scale(distance));
            if (!hasClearPath(level, mouth, point)) {
                break;
            }
            double spread = 0.08 + 0.052 * distance;
            level.sendParticles(BILE, point.x, point.y, point.z, 5, spread, spread, spread, 0.02);
            level.sendParticles(ParticleTypes.ITEM_SLIME, point.x, point.y, point.z, 2, spread, spread, spread, 0.09);
        }
        for (ServerPlayer player : level.players()) {
            if (!BileEffects.canCoat(player)) {
                continue;
            }
            Vec3 body = bodyCenter(player);
            Vec3 offset = body.subtract(mouth);
            if (offset.lengthSqr() <= VOMIT_RANGE * VOMIT_RANGE && offset.normalize().dot(direction) >= 0.86
                    && hasClearPath(level, mouth, body)) {
                BileEffects.coat(player, BILE_DURATION);
            }
        }
    }

    private Vec3 mouthPosition() {
        return getEyePosition().subtract(0, 0.68, 0);
    }

    private boolean hasClearPath(ServerLevel level, Vec3 from, Vec3 to) {
        return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this))
                .getType() == HitResult.Type.MISS;
    }

    private static Vec3 bodyCenter(Player player) {
        return player.position().add(0, player.getBbHeight() * 0.65, 0);
    }

    private final class VomitGoal extends Goal {
        private Player victim;
        private int remaining;

        VomitGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (cooldown > 0 || !(getTarget() instanceof Player player) || !BileEffects.canCoat(player)
                    || isInWater() || !(level() instanceof ServerLevel level)) {
                return false;
            }
            Vec3 mouth = mouthPosition();
            Vec3 body = bodyCenter(player);
            if (mouth.distanceToSqr(body) > VOMIT_RANGE * VOMIT_RANGE || !hasClearPath(level, mouth, body)) {
                return false;
            }
            victim = player;
            return true;
        }

        @Override
        public boolean canContinueToUse() {
            return remaining > 0 && isAlive() && victim == getTarget() && BileEffects.canCoat(victim)
                    && victim.level() == level() && !isInWater();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            remaining = WINDUP_TICKS;
            stopInPlace();
            entityData.set(WINDING_UP, true);
            playSound(SoundEvents.PLAYER_BURP, 0.95F, 0.55F);
        }

        @Override
        public void tick() {
            stopInPlace();
            getLookControl().setLookAt(victim, 30, 30);
            if (--remaining == 0 && level() instanceof ServerLevel level) {
                cooldown = VOMIT_COOLDOWN + 1;
                spray(level, victim);
            }
        }

        @Override
        public void stop() {
            entityData.set(WINDING_UP, false);
            remaining = 0;
            victim = null;
            if (cooldown == 0) {
                cooldown = 2 * 20;
            }
        }
    }
}
