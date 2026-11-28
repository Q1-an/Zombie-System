package com.example.modstarter.zombie;

import com.example.modstarter.ModStarter;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

final class HunterRenderer extends GeoEntityRenderer<HunterZombie> {
    HunterRenderer(EntityRendererProvider.Context context) {
        super(context, new DefaultedEntityGeoModel<>(
                ResourceLocation.fromNamespaceAndPath(ModStarter.MOD_ID, "hunter")));
        shadowRadius = 0.38F;
    }

    @Override
    protected void applyRotations(HunterZombie hunter, PoseStack poseStack, float age, float yaw, float partialTick,
            float scale) {
        Direction wall = hunter.climbWall();
        super.applyRotations(hunter, poseStack, age, wall.getAxis().isHorizontal() ? wall.toYRot() : yaw,
                partialTick, scale);
    }
}
