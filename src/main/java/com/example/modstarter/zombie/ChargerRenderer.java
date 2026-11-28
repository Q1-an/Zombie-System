package com.example.modstarter.zombie;

import com.example.modstarter.ModStarter;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

final class ChargerRenderer extends GeoEntityRenderer<ChargerZombie> {
    ChargerRenderer(EntityRendererProvider.Context context) {
        super(context, new DefaultedEntityGeoModel<>(ResourceLocation.fromNamespaceAndPath(ModStarter.MOD_ID, "charger")));
        shadowRadius = 1.2F;
    }
}
