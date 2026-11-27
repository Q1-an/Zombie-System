package com.example.modstarter.blockhealth;

import com.example.modstarter.ModStarter;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;

@WailaPlugin
public final class BlockHealthJadePlugin implements IWailaPlugin {
    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(HealthTooltip.INSTANCE, Block.class);
    }

    private enum HealthTooltip implements IBlockComponentProvider {
        INSTANCE;

        private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(ModStarter.MOD_ID, "block_health");

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            if (accessor.isFakeBlock()) {
                return;
            }
            int max = BlockHealth.maxHp(accessor.getLevel(), accessor.getPosition(), accessor.getBlockState());
            if (max > 0) {
                int hp = BlockHealth.remainingHp(accessor.getLevel(), accessor.getPosition(), accessor.getBlockState());
                tooltip.add(Component.translatable("tooltip.mod_starter.block_health", hp, max));
            }
        }

        @Override
        public ResourceLocation getUid() {
            return ID;
        }
    }
}
