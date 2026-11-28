package com.example.modstarter.zombie;

import com.example.modstarter.ModStarter;
import net.minecraft.world.entity.EntityType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid = ModStarter.MOD_ID, value = Dist.CLIENT)
final class ZombiePrototypeClient {
    @SubscribeEvent
    static void registerLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(VomiterRenderer.LAYER, VomiterModel::createLayer);
        for (int i = 0; i < OrdinaryZombieAppearance.COUNT; i++) {
            int appearance = i;
            event.registerLayerDefinition(OrdinaryZombieRenderer.layer(appearance),
                    () -> OrdinaryZombieModel.createLayer(appearance));
        }
    }

    @SubscribeEvent
    static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ZombiePrototype.TANK.get(), TankRenderer::new);
        event.registerEntityRenderer(ZombiePrototype.CHARGER.get(), ChargerRenderer::new);
        event.registerEntityRenderer(ZombiePrototype.HUNTER.get(), HunterRenderer::new);
        event.registerEntityRenderer(ZombiePrototype.VOMITER.get(), VomiterRenderer::new);
        event.registerEntityRenderer(ZombiePrototype.MEDIUM_ZOMBIE.get(), OrdinaryZombieRenderer::new);
        event.registerEntityRenderer(ZombiePrototype.AGILE_ZOMBIE.get(), OrdinaryZombieRenderer::new);
        event.registerEntityRenderer(EntityType.ZOMBIE, OrdinaryZombieRenderer::new);
    }
}
