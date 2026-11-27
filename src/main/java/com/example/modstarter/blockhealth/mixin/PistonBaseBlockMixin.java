package com.example.modstarter.blockhealth.mixin;

import com.example.modstarter.blockhealth.BlockHealth;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.piston.PistonStructureResolver;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PistonBaseBlock.class)
abstract class PistonBaseBlockMixin {
    @WrapOperation(method = "moveBlocks", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/piston/PistonStructureResolver;getToPush()Ljava/util/List;"))
    private List<BlockPos> modStarter$capturePistonHealth(PistonStructureResolver resolver,
            Operation<List<BlockPos>> original, Level level, BlockPos pos, Direction facing, boolean extending,
            @Share("movedHealth") LocalRef<List<BlockHealth.PistonDamage>> moved) {
        List<BlockPos> pushed = original.call(resolver);
        if (level instanceof ServerLevel serverLevel) {
            moved.set(BlockHealth.capturePistonDamage(serverLevel, pushed, extending ? facing : facing.getOpposite()));
        }
        return pushed;
    }

    @Inject(method = "moveBlocks", at = @At("RETURN"))
    private void modStarter$restorePistonHealth(Level level, BlockPos pos, Direction facing, boolean extending,
            CallbackInfoReturnable<Boolean> callback, @Share("movedHealth") LocalRef<List<BlockHealth.PistonDamage>> moved) {
        if (callback.getReturnValueZ() && level instanceof ServerLevel serverLevel && moved.get() != null) {
            BlockHealth.restorePistonDamage(serverLevel, moved.get());
        }
    }
}
