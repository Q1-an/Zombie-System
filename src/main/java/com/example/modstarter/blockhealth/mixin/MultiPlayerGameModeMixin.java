package com.example.modstarter.blockhealth.mixin;

import com.example.modstarter.blockhealth.BlockHealth;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(MultiPlayerGameMode.class)
abstract class MultiPlayerGameModeMixin {
    @Redirect(method = {"lambda$startDestroyBlock$1", "continueDestroyBlock"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/BlockState;getDestroyProgress(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)F"))
    private float modStarter$waitForHealthBreak(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        return BlockHealth.maxHp(player.level(), pos, state) > 0 ? 0.0F : state.getDestroyProgress(player, level, pos);
    }
}
