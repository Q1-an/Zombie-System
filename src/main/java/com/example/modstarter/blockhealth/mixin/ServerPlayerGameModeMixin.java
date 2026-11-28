package com.example.modstarter.blockhealth.mixin;

import com.example.modstarter.blockhealth.BlockHealth;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ClientboundLevelEventPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerPlayerGameMode.class)
abstract class ServerPlayerGameModeMixin {
    @Shadow protected ServerLevel level;
    @Shadow @Final protected ServerPlayer player;
    @Shadow private GameType gameModeForPlayer;
    @Shadow private boolean isDestroyingBlock;
    @Shadow private boolean hasDelayedDestroy;
    @Shadow private BlockPos destroyPos;
    @Shadow private int lastSentState;
    @Shadow public abstract boolean destroyBlock(BlockPos pos);

    @Unique private BlockPos modStarter$miningPos;
    @Unique private Block modStarter$miningBlock;
    @Unique private long modStarter$lastHitTick = Long.MIN_VALUE;
    @Unique private BlockPos modStarter$authorizedBreak;

    @Inject(method = "handleBlockBreakAction", at = @At(value = "INVOKE", ordinal = 0,
            target = "Lnet/minecraft/world/level/block/state/BlockState;getDestroyProgress(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)F"),
            cancellable = true)
    private void modStarter$startHealthMining(BlockPos pos, ServerboundPlayerActionPacket.Action action, Direction face,
            int buildHeight, int sequence, CallbackInfo callback, @Local BlockState state,
            @Local PlayerInteractEvent.LeftClickBlock click) {
        int max = BlockHealth.maxHp(level, pos, state);
        if (max == 0) {
            if (modStarter$miningPos != null) {
                modStarter$resetMining();
            }
            return;
        }
        callback.cancel();
        hasDelayedDestroy = false;
        if (lastSentState >= 0) {
            level.destroyBlockProgress(player.getId(), destroyPos, -1);
        }
        modStarter$resetMining();
        if (click.getUseItem().isFalse() || !level.isLoaded(pos) || !player.isAlive()
                || CommonHooks.fireBlockBreak(level, gameModeForPlayer, player, pos, state).isCanceled()) {
            return;
        }

        // A tap can finish a block before the next server tick, when an abort may already have arrived.
        if (modStarter$hitOnce(state, pos, max)) {
            destroyPos = pos.immutable();
            modStarter$miningPos = destroyPos;
            modStarter$miningBlock = state.getBlock();
            isDestroyingBlock = true;
        }
    }

    @Inject(method = "handleBlockBreakAction", at = @At("HEAD"), cancellable = true)
    private void modStarter$stopHealthMining(BlockPos pos, ServerboundPlayerActionPacket.Action action, Direction face,
            int buildHeight, int sequence, CallbackInfo callback) {
        if (action == ServerboundPlayerActionPacket.Action.ABORT_DESTROY_BLOCK && modStarter$miningPos != null) {
            modStarter$resetMining();
        }
        if (action == ServerboundPlayerActionPacket.Action.STOP_DESTROY_BLOCK && !gameModeForPlayer.isCreative()
                && level.isLoaded(pos) && BlockHealth.maxHp(level, pos, level.getBlockState(pos)) > 0) {
            if (pos.equals(modStarter$miningPos)) {
                modStarter$resetMining();
            }
            callback.cancel();
        }
    }

    @Inject(method = "incrementDestroyProgress", at = @At("HEAD"), cancellable = true)
    private void modStarter$applyMiningDamage(BlockState state, BlockPos pos, int started,
            CallbackInfoReturnable<Float> callback) {
        int max = BlockHealth.maxHp(level, pos, state);
        if (max == 0 && modStarter$miningPos == null) {
            return;
        }
        callback.setReturnValue(0.0F);
        if (!isDestroyingBlock || !pos.equals(modStarter$miningPos)) {
            return;
        }
        if (max == 0 || !state.is(modStarter$miningBlock) || !player.isAlive() || gameModeForPlayer.isCreative()
                || !level.isLoaded(pos) || !level.mayInteract(player, pos) || !player.canInteractWithBlock(pos, 1.0)
                || player.blockActionRestricted(level, pos, gameModeForPlayer)
                || !player.getMainHandItem().getItem().canAttackBlock(state, level, pos, player)) {
            modStarter$resetMining();
            return;
        }
        if (!modStarter$hitOnce(state, pos, max)) {
            modStarter$resetMining();
        }
    }

    @Unique
    private boolean modStarter$hitOnce(BlockState state, BlockPos pos, int max) {
        if (modStarter$lastHitTick == level.getGameTime()) {
            return true;
        }
        modStarter$lastHitTick = level.getGameTime();
        // Zero-hardness blocks have infinite vanilla progress, which represents one complete hit.
        double amount = max * Math.min(1.0, state.getDestroyProgress(player, level, pos));
        return !(amount > 0) || BlockHealth.hit(level, pos, state, amount, () -> modStarter$finishBreak(pos, state))
                == BlockHealth.HitResult.DAMAGED;
    }

    @Inject(method = "destroyBlock", at = @At("HEAD"), cancellable = true)
    private void modStarter$requireDepletedHealth(BlockPos pos, CallbackInfoReturnable<Boolean> callback) {
        if (!pos.equals(modStarter$authorizedBreak) && !gameModeForPlayer.isCreative() && level.isLoaded(pos)
                && BlockHealth.maxHp(level, pos, level.getBlockState(pos)) > 0) {
            callback.setReturnValue(false);
        }
    }

    @Inject(method = "setLevel", at = @At("HEAD"))
    private void modStarter$clearOnDimensionChange(ServerLevel newLevel, CallbackInfo callback) {
        if (modStarter$miningPos != null) {
            modStarter$resetMining();
        }
        modStarter$lastHitTick = Long.MIN_VALUE;
    }

    @Unique
    private boolean modStarter$finishBreak(BlockPos pos, BlockState state) {
        modStarter$authorizedBreak = pos;
        try {
            boolean destroyed = destroyBlock(pos);
            if (destroyed && level.getBlockState(pos) != state) {
                // Vanilla excludes the miner from this event because its client normally predicts the break.
                player.connection.send(new ClientboundLevelEventPacket(2001, pos, Block.getId(state), false));
            }
            return destroyed;
        } finally {
            modStarter$authorizedBreak = null;
        }
    }

    @Unique
    private void modStarter$resetMining() {
        modStarter$miningPos = null;
        modStarter$miningBlock = null;
        isDestroyingBlock = false;
        lastSentState = -1;
    }
}
