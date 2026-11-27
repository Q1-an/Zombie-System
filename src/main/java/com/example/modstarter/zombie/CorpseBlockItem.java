package com.example.modstarter.zombie;

import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.gameevent.GameEvent;

final class CorpseBlockItem extends BlockItem {
    CorpseBlockItem(CorpseBlock block, Properties properties) {
        super(block, properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        var pos = context.getClickedPos();
        var current = context.getLevel().getBlockState(pos);
        if (context.getClickedFace() != Direction.UP || !current.is(getBlock())
                || current.getValue(CorpseBlock.SIZE) == CorpseBlock.FULL_SIZE) {
            return super.useOn(context);
        }
        if (!(context.getLevel() instanceof ServerLevel level)) {
            return InteractionResult.SUCCESS;
        }

        var stack = context.getItemInHand();
        var incoming = stack.getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY)
                .apply(getBlock().defaultBlockState());
        if (!CorpsePile.mergeByHand(level, pos, current, incoming.getValue(CorpseBlock.SIZE))) {
            return InteractionResult.FAIL;
        }

        var player = context.getPlayer();
        var result = level.getBlockState(pos);
        var sound = result.getSoundType(level, pos, player);
        level.playSound(null, pos, sound.getPlaceSound(), SoundSource.BLOCKS,
                (sound.getVolume() + 1.0F) / 2.0F, sound.getPitch() * 0.8F);
        level.gameEvent(GameEvent.BLOCK_PLACE, pos, GameEvent.Context.of(player, result));
        stack.consume(1, player);
        return InteractionResult.CONSUME;
    }
}
