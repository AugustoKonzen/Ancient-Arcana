package com.ancientarcana.client.model;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.entity.FirstArcanist;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.ArmedModel;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

/**
 * The First Arcanist: a tall and thin armor under a crown of thorns, with a single wing of dark blades opposite to its sword and a torn mantle that
 * always flows to the side of the wing. Unbound, a second wing appears, made of light.
 */
public final class ArcanistModel extends HierarchicalModel<FirstArcanist> implements ArmedModel {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(AncientArcana.id("the_first_arcanist"), "main");
    /** Length of the arm beyond that of a player, to which the game puts the item. */
    private static final float LONGER = 5.5f / 16;
    private static final int SKIRT = 10, LIGHT_FEATHERS = 6;
    /** Angle from the vertical, and length: the long blades above, and shorter ones below. */
    private static final float[][] FEATHERS = {{-0.42f, 40}, {-0.68f, 40}, {-0.92f, 38}, {-1.16f, 34}, {-1.42f, 30}, {-1.72f, 25}, {-2.05f, 20}, {-2.4f, 15}};
    private final ModelPart root, head, crystal, body, rightArm, leftArm, rightLeg, leftLeg, wing, light;
    private final ModelPart[] cape = new ModelPart[3], skirt = new ModelPart[SKIRT], ribbons = new ModelPart[4];

    public ArcanistModel(ModelPart root) {
        this.root = root;
        head = root.getChild("head");
        crystal = head.getChild("crystal");
        body = root.getChild("body");
        rightArm = root.getChild("right_arm");
        leftArm = root.getChild("left_arm");
        rightLeg = root.getChild("right_leg");
        leftLeg = root.getChild("left_leg");
        wing = body.getChild("wing");
        light = body.getChild("light");
        ModelPart part = body;
        for (int i = 0; i < cape.length; i++) cape[i] = part = part.getChild("cape" + i);
        for (int i = 0; i < SKIRT; i++) skirt[i] = root.getChild("skirt" + i);
        for (int i = 0; i < ribbons.length; i++) ribbons[i] = body.getChild("ribbon" + i);
    }

    private static CubeListBuilder cube(int u, int v) { return CubeListBuilder.create().texOffs(u, v); }

    public static LayerDefinition create() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition head = root.addOrReplaceChild("head", cube(0, 0).addBox(-3.5f, -8, -3.5f, 7, 8, 7).texOffs(28, 0).addBox(-4, -8.5f, -4, 8, 2, 8), PartPose.offset(0, -16, 0));
        for (int i = 0; i < 10; i++) {
            float angle = i * Mth.TWO_PI / 10;
            boolean tall = i % 2 == 0;
            // Thorns that open and close again, like a hand around the crystal.
            PartDefinition thorn = head.addOrReplaceChild("thorn" + i, cube(tall ? 60 : 64, 0).addBox(-0.5f, tall ? -5 : -3, -0.5f, 1, tall ? 5 : 3, 1), PartPose.offsetAndRotation(Mth.sin(angle) * 3.8f, -8, Mth.cos(angle) * 3.8f, -0.35f, angle, 0));
            if (tall) thorn.addOrReplaceChild("tip", cube(60, 8).addBox(-0.5f, -4, -0.5f, 1, 4, 1), PartPose.offsetAndRotation(0, -4.8f, 0, 0.6f, 0, 0));
        }
        head.addOrReplaceChild("crystal", cube(68, 0).addBox(-1, -3, -1, 2, 6, 2), PartPose.offset(0, -13, 0));

        PartDefinition body = root.addOrReplaceChild("body", cube(0, 16).addBox(-5.5f, 0, -3, 11, 10, 6).texOffs(34, 16).addBox(-1.5f, 3, -4, 3, 4, 1).texOffs(0, 32).addBox(-3.5f, 9.5f, -2.5f, 7, 6, 5).texOffs(24, 32).addBox(-4.5f, 15, -3, 9, 4, 6), PartPose.offset(0, -16, 0));
        body.addOrReplaceChild("collar", cube(44, 16).addBox(-5, -4, 0, 10, 5, 1), PartPose.offsetAndRotation(0, 0.5f, 2.2f, -0.35f, 0, 0));
        for (int side = -1; side <= 1; side += 2) {
            body.addOrReplaceChild(side < 0 ? "right_tasset" : "left_tasset", cube(28, 48).mirror(side > 0).addBox(-2.5f, 0, -0.5f, 5, 9, 1), PartPose.offsetAndRotation(side * 3.4f, 17, -3, -0.18f, -side * 0.35f, -side * 0.12f));
            body.addOrReplaceChild(side < 0 ? "right_hip" : "left_hip", cube(28, 48).mirror(side > 0).addBox(-2.5f, 0, -0.5f, 5, 9, 1), PartPose.offsetAndRotation(side * 4.8f, 16.5f, 0, -0.3f, -side * 1.5f, 0));
        }
        arm(root, "right_arm", -1);
        arm(root, "left_arm", 1);
        for (int side = -1; side <= 1; side += 2) root.addOrReplaceChild(side < 0 ? "right_leg" : "left_leg", cube(112, 24).mirror(side > 0).addBox(-1.5f, 0, -1.5f, 3, 22, 3), PartPose.offset(side * 2.2f, 2, 0));
        for (int i = 0; i < SKIRT; i++) {
            float angle = (i + 0.5f) * Mth.TWO_PI / SKIRT;
            root.addOrReplaceChild("skirt" + i, cube(i % 2 * 14, 48).addBox(-3, 0, -0.5f, 6, 22, 1), PartPose.offsetAndRotation(Mth.sin(angle) * 3.9f, 1, Mth.cos(angle) * 2.8f, 0.16f, angle, 0));
        }

        PartDefinition wing = body.addOrReplaceChild("wing", cube(70, 48).addBox(-9, -6, -1, 10, 12, 2), PartPose.offset(-3.5f, 3, 4));
        for (int i = 0; i < FEATHERS.length; i++) {
            float length = FEATHERS[i][1];
            // The texture starts at the tip, so all of them can share it.
            wing.addOrReplaceChild("feather" + i, cube(44, 48).addBox(-2.5f, -length, -0.5f, 5, (int) length, 1), PartPose.offsetAndRotation(-5 - i * 0.4f, -2 + i * 0.7f, 0.2f + i * 0.35f, 0, 0, FEATHERS[i][0]));
            if (i % 2 == 0 && i < 6) wing.addOrReplaceChild("covert" + i, cube(94, 48).addBox(-2, -length * 0.5f, -0.5f, 4, (int) (length * 0.5f), 1), PartPose.offsetAndRotation(-4, -1 + i * 0.7f, -0.8f, 0, 0, FEATHERS[i][0] - 0.12f));
        }
        for (int i = 0; i < 2; i++) wing.addOrReplaceChild("blade" + i, cube(70, 64).addBox(-1, -24 + i * 6, -0.5f, 2, 24 - i * 6, 1), PartPose.offsetAndRotation(-1 - i * 3, -5, 0.5f, 0, 0, 0.08f - i * 0.3f));
        PartDefinition light = body.addOrReplaceChild("light", CubeListBuilder.create(), PartPose.offset(4, 3, 4.5f));
        for (int i = 0; i < LIGHT_FEATHERS; i++) light.addOrReplaceChild("feather" + i, cube(56, 90).addBox(-2, -30 + i * 3, 0, 4, 28 - i * 3, 1), PartPose.offsetAndRotation(0, i * 0.6f, i * 0.4f, 0, 0, 0.5f + i * 0.3f));

        PartDefinition cape = body;
        int[][] cloth = {{14, 72}, {17, 88}, {20, 104}};
        for (int i = 0; i < cloth.length; i++) cape = cape.addOrReplaceChild("cape" + i, cube(0, cloth[i][1]).addBox(-cloth[i][0] / 2f, 0, 0, cloth[i][0], 14, 1), PartPose.offset(0, i == 0 ? 1 : 13.5f, i == 0 ? 3.2f : 0));
        for (int i = 0; i < 4; i++) body.addOrReplaceChild("ribbon" + i, cube(104, 52).addBox(-1, 0, 0, 2, 30, 1), PartPose.offset(-4.5f + i * 2.2f, 15, 3.5f));
        return LayerDefinition.create(mesh, 128, 128);
    }

    private static void arm(PartDefinition root, String name, int side) {
        PartDefinition arm = root.addOrReplaceChild(name, cube(60, 24).mirror(side > 0).addBox(-1.5f, -1, -1.5f, 3, 17, 3).texOffs(72, 24).mirror(side > 0).addBox(-2, 7, -2, 4, 8, 4), PartPose.offset(side * 7, -14, 0));
        PartDefinition plate = arm.addOrReplaceChild("pauldron", cube(88, 0).mirror(side > 0).addBox(-4, -3.5f, -3.5f, 8, 6, 7), PartPose.offsetAndRotation(side * 1.2f, -0.5f, 0, 0, 0, side * 0.25f));
        plate.addOrReplaceChild("spike0", cube(118, 0).addBox(-1, -8, -1, 2, 8, 2), PartPose.offsetAndRotation(side * 2, -2.5f, 0, 0, 0, side * 0.35f));
        plate.addOrReplaceChild("spike1", cube(118, 11).addBox(-0.5f, -6, -0.5f, 1, 6, 1), PartPose.offsetAndRotation(side * 0.5f, -3, -2.2f, 0.3f, 0, side * 0.1f));
        plate.addOrReplaceChild("spike2", cube(118, 11).addBox(-0.5f, -6, -0.5f, 1, 6, 1), PartPose.offsetAndRotation(side * 0.5f, -3, 2.2f, -0.3f, 0, side * 0.1f));
        arm.addOrReplaceChild("elbow", cube(118, 11).addBox(-0.5f, -6, -0.5f, 1, 6, 1), PartPose.offsetAndRotation(side * 1.4f, 9, 1.4f, -0.5f, 0, side * 0.5f));
    }

    @Override public ModelPart root() { return root; }

    @Override
    public void setupAnim(FirstArcanist entity, float walk, float walkSpeed, float age, float headYaw, float headPitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        float raised = entity.raisedArms(age - entity.tickCount), pace = Math.min(1, walkSpeed), swing = Mth.cos(walk * 0.5f) * pace, unbound = entity.unboundProgress();
        head.yRot = headYaw * Mth.DEG_TO_RAD;
        head.xRot = headPitch * Mth.DEG_TO_RAD;
        crystal.yRot = age * 0.08f;
        crystal.y += Mth.sin(age * 0.09f) * 0.8f;
        float size = 1 + unbound * 0.7f;
        crystal.xScale = crystal.yScale = crystal.zScale = size;

        boolean left = entity.getMainArm() == HumanoidArm.LEFT;
        ModelPart sword = left ? leftArm : rightArm, free = left ? rightArm : leftArm;
        int side = left ? 1 : -1;
        rightLeg.xRot = swing * 0.8f;
        leftLeg.xRot = -swing * 0.8f;
        // At rest the sword points down and away, as if it weighed nothing.
        sword.xRot = -0.25f - swing * 0.2f;
        sword.zRot = -side * (0.28f + Mth.sin(age * 0.05f) * 0.03f);
        free.xRot = swing * 0.3f + 0.1f;
        free.zRot = side * 0.18f;
        switch (entity.action()) {
            case JUDGEMENT -> {
                // Both hands on the hilt of the sword that is in the ground.
                sword.xRot = free.xRot = Mth.lerp(raised, 0, -1.05f);
                sword.zRot = Mth.lerp(raised, sword.zRot, side * 0.45f);
                free.zRot = Mth.lerp(raised, free.zRot, -side * 0.45f);
                head.xRot += raised * 0.4f;
            }
            case ANNIHILATION, EARTHBREAKER, CLEAVE, SLASH -> {
                sword.xRot -= raised * 2.5f;
                if (entity.action() == FirstArcanist.Action.ANNIHILATION) free.xRot -= raised * 2.4f;
            }
            case PURSUIT -> sword.xRot += raised * 1.2f;
            case DRAIN, GRASP, VERDICT -> free.xRot -= raised * 1.6f;
            default -> {
                free.xRot -= raised * 2.3f;
                free.zRot += side * raised * 0.4f;
            }
        }
        float blow = Mth.sin(attackTime * Mth.PI);
        sword.xRot -= blow * 1.7f;
        body.yRot = side * blow * 0.15f;

        float open = 0.12f + raised * 0.22f + Mth.sin(age * 0.05f) * 0.05f;
        for (int i = 0; i < FEATHERS.length; i++) wing.getChild("feather" + i).zRot -= open * (i - 2) * 0.14f;
        wing.yRot = 0.35f - raised * 0.3f + Mth.sin(age * 0.05f) * 0.06f + pace * 0.25f;
        light.visible = unbound > 0;
        light.xScale = light.yScale = light.zScale = unbound;
        light.yRot = -0.35f + raised * 0.3f - Mth.sin(age * 0.05f) * 0.06f - pace * 0.25f;

        for (int i = 0; i < cape.length; i++) {
            float wave = Mth.sin(age * 0.07f - i * 0.9f);
            cape[i].xRot = (i == 0 ? 0.12f : 0.1f) + pace * 0.28f + wave * 0.06f;
            cape[i].zRot = 0.14f + i * 0.05f + Mth.sin(age * 0.045f - i * 0.7f) * 0.06f;
        }
        for (int i = 0; i < ribbons.length; i++) {
            ribbons[i].xRot = 0.55f + pace * 0.4f + Mth.sin(age * 0.06f + i * 1.7f) * 0.12f;
            ribbons[i].zRot = 0.75f - i * 0.17f + Mth.cos(age * 0.05f + i * 1.3f) * 0.12f;
        }
        for (int i = 0; i < SKIRT; i++) skirt[i].xRot += Mth.sin(age * 0.06f + i * 1.9f) * 0.03f + Math.abs(swing) * 0.22f;
    }

    @Override
    public void translateToHand(HumanoidArm arm, PoseStack pose) {
        root.translateAndRotate(pose);
        (arm == HumanoidArm.LEFT ? leftArm : rightArm).translateAndRotate(pose);
        pose.translate(0, LONGER, 0);
    }
}
