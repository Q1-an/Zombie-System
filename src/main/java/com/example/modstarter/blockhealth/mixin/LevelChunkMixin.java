package com.example.modstarter.blockhealth.mixin;

import com.example.modstarter.blockhealth.BlockHealth;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LevelChunk.class)
abstract class LevelChunkMixin {
    @Inject(method = "setBlockState", at = @At("RETURN"))
    private void modStarter$clearReplacedHealth(BlockPos pos, BlockState state, boolean moving,
            CallbackInfoReturnable<BlockState> callback) {
        BlockHealth.onBlockChanged((LevelChunk) (Object) this, pos);
    }
}
