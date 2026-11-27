package com.example.modstarter.zombie;

import com.example.modstarter.ModStarter;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.ZombieModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.AbstractZombieRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.monster.Zombie;

final class OrdinaryZombieRenderer extends AbstractZombieRenderer<Zombie, ZombieModel<Zombie>> {
    // Both agile meshes span -8.15 to 24 model units before posing.
    private static final float AGILE_VERTICAL_STRETCH = 2.2F * 16.0F / (32.15F * ZombiePrototype.AGILE_SCALE);
    private static final ResourceLocation[] TEXTURES = {
        texture("worker"), texture("suit"), texture("swimmer"), texture("raincoat"),
        texture("track_runner"), texture("basketball")
    };
    private final OrdinaryZombieModel[] adults = new OrdinaryZombieModel[OrdinaryZombieAppearance.COUNT];
    private final ZombieModel<Zombie> vanilla;

    OrdinaryZombieRenderer(EntityRendererProvider.Context context) {
        super(context, new ZombieModel<>(context.bakeLayer(ModelLayers.ZOMBIE)),
                new ZombieModel<>(context.bakeLayer(ModelLayers.ZOMBIE_INNER_ARMOR)),
                new ZombieModel<>(context.bakeLayer(ModelLayers.ZOMBIE_OUTER_ARMOR)));
        vanilla = model;
        for (int i = 0; i < adults.length; i++) {
            adults[i] = new OrdinaryZombieModel(context.bakeLayer(layer(i)), i);
        }
    }

    static ModelLayerLocation layer(int appearance) {
        return new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(ModStarter.MOD_ID, "ordinary_zombie/" + appearance), "main");
    }

    private static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath(ModStarter.MOD_ID, "textures/entity/ordinary_zombie/" + name + ".png");
    }

    @Override
    public ResourceLocation getTextureLocation(Zombie zombie) {
        return zombie.isBaby() ? super.getTextureLocation(zombie) : TEXTURES[OrdinaryZombieAppearance.get(zombie)];
    }

    @Override
    protected void scale(Zombie zombie, PoseStack pose, float partialTick) {
        super.scale(zombie, pose, partialTick);
        if (zombie.getType() == ZombiePrototype.AGILE_ZOMBIE.get()) {
            pose.scale(1, AGILE_VERTICAL_STRETCH, 1);
        }
    }

    @Override
    public void render(Zombie zombie, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        ZombieModel<Zombie> previous = model;
        model = zombie.isBaby() ? vanilla : adults[OrdinaryZombieAppearance.get(zombie)];
        try {
            super.render(zombie, yaw, partialTick, pose, buffers, light);
        } finally {
            model = previous;
        }
    }
}
