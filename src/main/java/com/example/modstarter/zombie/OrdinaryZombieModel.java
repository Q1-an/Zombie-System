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
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.monster.Zombie;

final class OrdinaryZombieModel extends ZombieModel<Zombie> {
    private final ModelPart rightForearm;
    private final ModelPart leftForearm;
    private final int appearance;

    OrdinaryZombieModel(ModelPart root, int appearance) {
        super(root);
        this.appearance = appearance;
        rightForearm = rightArm.getChild("right_forearm");
        leftForearm = leftArm.getChild("left_forearm");
    }

    static LayerDefinition createLayer(int appearance) {
        Map<String, CubeListBuilder> parts = new LinkedHashMap<>();
        for (String part : new String[]{"head", "hat", "body", "right_arm", "left_arm", "right_forearm",
                "left_forearm", "right_leg", "left_leg"}) {
            parts.put(part, CubeListBuilder.create());
        }
        OrdinaryZombieGeometry.addCubes(appearance, parts);

        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("head", parts.get("head"), PartPose.ZERO);
        root.addOrReplaceChild("hat", parts.get("hat"), PartPose.ZERO);
        root.addOrReplaceChild("body", parts.get("body"), PartPose.ZERO);
        root.addOrReplaceChild("right_arm", parts.get("right_arm"), PartPose.offset(-5, 2, 0))
                .addOrReplaceChild("right_forearm", parts.get("right_forearm"), PartPose.offset(0, 4, 0));
        root.addOrReplaceChild("left_arm", parts.get("left_arm"), PartPose.offset(5, 2, 0))
                .addOrReplaceChild("left_forearm", parts.get("left_forearm"), PartPose.offset(0, 4, 0));
        root.addOrReplaceChild("right_leg", parts.get("right_leg"), PartPose.offset(-2.02F, 12, 0));
        root.addOrReplaceChild("left_leg", parts.get("left_leg"), PartPose.offset(2.02F, 12, 0));
        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public void setupAnim(Zombie zombie, float stride, float amount, float age, float headYaw, float headPitch) {
        head.resetPose();
        body.resetPose();
        rightArm.resetPose();
        leftArm.resetPose();
        rightLeg.resetPose();
        leftLeg.resetPose();
        super.setupAnim(zombie, stride, amount, age, headYaw, headPitch);

        boolean reaching = zombie.isAggressive() || attackTime > 0;
        boolean groundedPose = !zombie.isInWater() && !zombie.isPassenger() && !crouching;
        boolean agile = appearance == OrdinaryZombieAppearance.TRACK_RUNNER || appearance == OrdinaryZombieAppearance.BASKETBALL;
        boolean rightHanded = zombie.getMainArm() == HumanoidArm.RIGHT;
        rightForearm.xRot = bend(zombie, rightHanded, reaching ? -0.24F : -0.11F);
        leftForearm.xRot = bend(zombie, !rightHanded, reaching ? -0.12F : -0.23F);
        if (groundedPose) {
            body.xRot += 0.13F;
            body.z -= 0.8F;
            head.xRot += 0.15F;
            head.z -= 1.7F;
            head.y += 0.65F;
            rightArm.z -= 0.8F;
            leftArm.z -= 0.65F;

            if (reaching) {
                rightArm.xRot += 0.14F;
                leftArm.xRot -= 0.08F;
            } else {
                rightArm.xRot = Mth.cos(stride * 0.6662F + Mth.PI) * 0.43F * amount - 0.06F;
                leftArm.xRot = Mth.cos(stride * 0.6662F) * 0.48F * amount - 0.16F;
                rightArm.yRot = 0.04F;
                leftArm.yRot = -0.04F;
            }
            if (agile) {
                applyAgileStance(zombie, rightHanded);
                if (amount > 0) {
                    applyRunningPose(zombie, stride, amount, rightHanded);
                }
            } else if (attackTime <= 0) {
                head.zRot += 0.09F;
                leftArm.xRot += reaching ? 0.32F : 0.12F;
                rightArm.zRot += 0.09F;
                leftArm.zRot -= 0.13F;
                leftLeg.xRot *= 0.72F;
            }
        }
        hat.copyFrom(head);
    }

    private void applyAgileStance(Zombie zombie, boolean rightHanded) {
        boolean track = appearance == OrdinaryZombieAppearance.TRACK_RUNNER;
        leanForward(track ? 0.17F : 0.14F);
        if (attackTime > 0) {
            return;
        }
        rightArm.xRot = track ? -0.24F : -0.38F;
        leftArm.xRot = track ? -0.12F : -0.28F;
        rightArm.yRot = 0;
        leftArm.yRot = 0;
        rightArm.zRot = track ? 0.10F : 0.30F;
        leftArm.zRot = track ? -0.10F : -0.38F;
        rightForearm.xRot = bend(zombie, rightHanded, track ? -0.70F : -0.55F);
        leftForearm.xRot = bend(zombie, !rightHanded, track ? -0.55F : -0.44F);
    }

    private void applyRunningPose(Zombie zombie, float stride, float amount, boolean rightHanded) {
        boolean track = appearance == OrdinaryZombieAppearance.TRACK_RUNNER;
        float weight = Mth.clamp(amount * 2.4F, 0, 1);
        float phase = stride * (track ? 0.80F : 1.02F);
        float swing = Mth.cos(phase);
        float legAngle = swing * (track ? 1.03F : 0.77F);
        rightLeg.xRot = Mth.lerp(weight, rightLeg.xRot, legAngle);
        leftLeg.xRot = Mth.lerp(weight, leftLeg.xRot, -legAngle);

        leanForward((track ? 0.18F : 0.12F) * weight);

        // Let vanilla's melee swing take over the arms while the legs keep moving.
        float armWeight = weight * Mth.clamp(1 - (float) Math.sin(attackTime * Math.PI), 0, 1);
        float armSwing = swing * (track ? 0.81F : 0.57F);
        rightArm.xRot = Mth.lerp(armWeight, rightArm.xRot, -armSwing + (track ? 0.08F : -0.16F));
        leftArm.xRot = Mth.lerp(armWeight, leftArm.xRot, armSwing + (track ? 0.08F : -0.02F));
        rightArm.zRot = Mth.lerp(armWeight, rightArm.zRot, track ? 0.10F : 0.31F);
        leftArm.zRot = Mth.lerp(armWeight, leftArm.zRot, track ? -0.10F : -0.40F);
        rightForearm.xRot = Mth.lerp(armWeight, rightForearm.xRot,
                bend(zombie, rightHanded, track ? -1.12F : -0.80F));
        leftForearm.xRot = Mth.lerp(armWeight, leftForearm.xRot,
                bend(zombie, !rightHanded, track ? -1.05F : -0.60F));
    }

    private void leanForward(float tilt) {
        // Keep the hip end of the torso in place when rotating its shoulder pivot.
        float drop = 11.0F * (Mth.cos(body.xRot) - Mth.cos(body.xRot + tilt));
        float forward = 11.0F * (Mth.sin(body.xRot) - Mth.sin(body.xRot + tilt));
        body.xRot += tilt;
        body.y += drop;
        body.z += forward;
        head.y += drop;
        head.z += forward;
        head.xRot -= tilt * 0.45F;
        rightArm.y += drop;
        leftArm.y += drop;
        rightArm.z += forward;
        leftArm.z += forward;
    }

    private static float bend(Zombie zombie, boolean mainHand, float angle) {
        return zombie.getItemInHand(mainHand ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND).isEmpty() ? angle : 0;
    }
}
