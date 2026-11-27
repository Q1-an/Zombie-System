package com.example.modstarter.zombie;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.model.ZombieModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

final class VomiterModel extends ZombieModel<VomiterZombie> {
    private static final float FLOOR_Y = 24.0F;
    private final ModelPart jaw;

    VomiterModel(ModelPart root) {
        super(root);
        jaw = head.getChild("jaw");
    }

    static LayerDefinition createLayer() {
        Map<String, CubeListBuilder> parts = new LinkedHashMap<>();
        for (String part : new String[]{"head", "jaw", "body", "right_arm", "left_arm", "right_leg", "left_leg"}) {
            parts.put(part, CubeListBuilder.create());
        }
        VomiterGeometry.addCubes(parts);
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("head", parts.get("head"), PartPose.ZERO)
                .addOrReplaceChild("jaw", parts.get("jaw"), PartPose.offset(0, -2, -2.5F));
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
        root.addOrReplaceChild("body", parts.get("body"), PartPose.ZERO);
        root.addOrReplaceChild("right_arm", parts.get("right_arm"), PartPose.offset(-7, 3, 0));
        root.addOrReplaceChild("left_arm", parts.get("left_arm"), PartPose.offset(7, 3, 0));
        root.addOrReplaceChild("right_leg", parts.get("right_leg"), PartPose.offset(-3.4F, 14, 0));
        root.addOrReplaceChild("left_leg", parts.get("left_leg"), PartPose.offset(3.4F, 14, 0));
        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public void setupAnim(VomiterZombie zombie, float stride, float amount, float age, float yaw, float pitch) {
        head.resetPose();
        body.resetPose();
        rightArm.resetPose();
        leftArm.resetPose();
        rightLeg.resetPose();
        leftLeg.resetPose();
        super.setupAnim(zombie, stride, amount, age, yaw, pitch);

        // The humanoid animation resets the limbs to the ordinary zombie's pivots.
        rightLeg.y += 2;
        leftLeg.y += 2;
        rightArm.y += 1;
        leftArm.y += 1;
        rightArm.x *= 1.4F;
        leftArm.x *= 1.4F;
        rightArm.z *= 1.4F;
        leftArm.z *= 1.4F;
        head.y += 1.5F;
        head.z -= 1.2F;

        float phase = stride * 0.6662F;
        float swing = Mth.cos(phase) * amount;
        float sway = Mth.sin(phase) * amount;
        if (attackTime <= 0) {
            rightArm.xRot = -0.14F - swing * 0.39F;
            leftArm.xRot = -0.12F + swing * 0.36F;
        }
        rightArm.zRot = 0.20F + sway * 0.045F;
        leftArm.zRot = -0.22F + sway * 0.045F;
        body.zRot += sway * 0.055F;
        rightLeg.xRot *= 0.6F;
        leftLeg.xRot *= 0.6F;
        jaw.xRot = 0.08F + 0.04F * Mth.sin(age * 0.22F);
        if (zombie.isWindingUp()) {
            float strain = Mth.sin(age * 0.72F);
            head.xRot += -0.34F + strain * 0.06F;
            jaw.xRot = 0.68F + strain * 0.09F;
            rightArm.xRot = -0.26F;
            leftArm.xRot = -0.38F;
        }
        if (zombie.onGround() && !zombie.isInWater() && !zombie.isPassenger()) {
            float correction = FLOOR_Y - Math.max(soleBottom(rightLeg), soleBottom(leftLeg));
            head.y += correction;
            body.y += correction;
            rightArm.y += correction;
            leftArm.y += correction;
            rightLeg.y += correction;
            leftLeg.y += correction;
        }
        hat.copyFrom(head);
    }

    private static float soleBottom(ModelPart leg) {
        float sin = Mth.sin(leg.xRot);
        float edge = sin >= 0 ? -3.98F : 3.02F;
        return leg.y + 10.0F * Mth.cos(leg.xRot) - edge * sin;
    }
}
