package com.ancientarcana.client.model;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.entity.LightCreature;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;

import javax.annotation.Nullable;

/** The people of the sanctuary share their skeleton and movements; only what they wear and carry differs. */
public final class SanctuaryModel<T extends Mob & LightCreature> extends HierarchicalModel<T> {
    public static final ModelLayerLocation GUARDIAN = layer("fallen_guardian"), SENTINEL = layer("cathedral_sentinel"), ACOLYTE = layer("lost_acolyte"), ARCHANGEL = layer("fallen_archangel");
    private static final CubeDeformation LOOSE = new CubeDeformation(0.5f);
    private final ModelPart root, head, rightArm, leftArm, rightLeg, leftLeg;
    @Nullable private final ModelPart rightWing, leftWing;

    public SanctuaryModel(ModelPart root) {
        this.root = root;
        head = root.getChild("head");
        rightArm = root.getChild("right_arm");
        leftArm = root.getChild("left_arm");
        rightLeg = root.getChild("right_leg");
        leftLeg = root.getChild("left_leg");
        rightWing = root.hasChild("right_wing") ? root.getChild("right_wing") : null;
        leftWing = root.hasChild("left_wing") ? root.getChild("left_wing") : null;
    }

    private static ModelLayerLocation layer(String name) { return new ModelLayerLocation(AncientArcana.id(name), "main"); }

    public static LayerDefinition guardian() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-4, -8, -4, 8, 8, 8).texOffs(32, 0).addBox(-0.5f, -11, -4, 1, 4, 8), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 16).addBox(-4.5f, 0, -2.5f, 9, 12, 5), PartPose.offset(0, 0, 0));
        PartDefinition arm = root.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(28, 16).addBox(-3.5f, -2, -2, 4, 12, 4)
                .texOffs(32, 32).addBox(-4.5f, -3, -3, 6, 3, 6), PartPose.offset(-5, 2, 0));
        arm.addOrReplaceChild("sword", CubeListBuilder.create().texOffs(56, 41).addBox(-1, -19, -0.5f, 2, 16, 1).texOffs(32, 42).addBox(-3, -3, -1, 6, 1, 2)
                .texOffs(50, 42).addBox(-0.5f, -2, -0.5f, 1, 4, 1), PartPose.offsetAndRotation(-1.5f, 9, 0, 1.4f, 0, 0));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(44, 16).addBox(-0.5f, -2, -2, 4, 12, 4)
                .texOffs(32, 32).addBox(-1.5f, -3, -3, 6, 3, 6), PartPose.offset(5, 2, 0));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(0, 33).addBox(-2, 0, -2, 4, 12, 4), PartPose.offset(-2.2f, 12, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(16, 33).addBox(-2, 0, -2, 4, 12, 4), PartPose.offset(2.2f, 12, 0));
        return LayerDefinition.create(mesh, 64, 64);
    }

    public static LayerDefinition sentinel() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-4, -9, -4, 8, 9, 8), PartPose.offset(0, -7, 0));
        root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 17).addBox(-8, 0, -4.5f, 16, 17, 9), PartPose.offset(0, -7, 0));
        PartDefinition right = root.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(50, 0).addBox(-6, -2, -3.5f, 6, 19, 7)
                .texOffs(50, 26).addBox(-7, -4, -4.5f, 8, 5, 9), PartPose.offset(-8, -4, 0));
        right.addOrReplaceChild("hammer", CubeListBuilder.create().texOffs(102, 0).addBox(-1, -20, -1, 2, 26, 2).texOffs(60, 43).addBox(-5, -25, -3.5f, 10, 7, 7),
                PartPose.offsetAndRotation(-3, 15, 0, 1.2f, 0, 0));
        PartDefinition left = root.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(76, 0).addBox(0, -2, -3.5f, 6, 19, 7)
                .texOffs(50, 26).addBox(-1, -4, -4.5f, 8, 5, 9), PartPose.offset(8, -4, 0));
        left.addOrReplaceChild("shield", CubeListBuilder.create().texOffs(0, 65).addBox(-7, -11, -1, 14, 22, 2), PartPose.offsetAndRotation(7, 11, 0, 0, -Mth.HALF_PI, 0));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(0, 43).addBox(-3.5f, 0, -4, 7, 14, 8), PartPose.offset(-4, 10, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(30, 43).addBox(-3.5f, 0, -4, 7, 14, 8), PartPose.offset(4, 10, 0));
        return LayerDefinition.create(mesh, 128, 128);
    }

    public static LayerDefinition acolyte() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-4, -8, -4, 8, 8, 8).texOffs(32, 0).addBox(-4, -8, -4, 8, 8, 8, LOOSE), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(16, 16).addBox(-4, 0, -2, 8, 12, 4).texOffs(0, 32).addBox(-5, 10, -3, 10, 12, 6), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(40, 16).addBox(-3, -2, -2, 4, 12, 4, new CubeDeformation(0.2f)), PartPose.offset(-5, 2, 0));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(40, 16).mirror().addBox(-1, -2, -2, 4, 12, 4, new CubeDeformation(0.2f)), PartPose.offset(5, 2, 0));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(0, 16).addBox(-2, 0, -2, 4, 12, 4), PartPose.offset(-1.9f, 12, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(0, 16).mirror().addBox(-2, 0, -2, 4, 12, 4), PartPose.offset(1.9f, 12, 0));
        return LayerDefinition.create(mesh, 64, 64);
    }

    /** One of its wings is only half there. */
    public static LayerDefinition archangel() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-4, -8, -4, 8, 8, 8), PartPose.offset(0, -4, 0));
        head.addOrReplaceChild("halo", CubeListBuilder.create().texOffs(32, 0).addBox(-6, -0.5f, -6, 12, 1, 12), PartPose.offsetAndRotation(0, -11, 1, -0.25f, 0, 0.12f));
        root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 16).addBox(-5, 0, -3, 10, 14, 6).texOffs(0, 36).addBox(-5.5f, 12, -3.5f, 11, 6, 7), PartPose.offset(0, -4, 0));
        PartDefinition arm = root.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(36, 16).addBox(-3.5f, -2, -2, 4, 14, 4)
                .texOffs(68, 16).addBox(-5, -4, -3.5f, 7, 4, 7), PartPose.offset(-5.5f, -1.5f, 0));
        arm.addOrReplaceChild("sword", CubeListBuilder.create().texOffs(100, 16).addBox(-1.5f, -28, -0.5f, 3, 24, 1).texOffs(68, 27).addBox(-4.5f, -4, -1.5f, 9, 2, 3)
                .texOffs(92, 27).addBox(-0.5f, -2, -0.5f, 1, 5, 1), PartPose.offsetAndRotation(-1.5f, 11, 0, 1.4f, 0, 0));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(52, 16).addBox(-0.5f, -2, -2, 4, 14, 4)
                .texOffs(68, 16).addBox(-2, -4, -3.5f, 7, 4, 7), PartPose.offset(5.5f, -1.5f, 0));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(0, 49).addBox(-2, 0, -2, 4, 14, 4), PartPose.offset(-2.5f, 10, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(16, 49).addBox(-2, 0, -2, 4, 14, 4), PartPose.offset(2.5f, 10, 0));
        root.addOrReplaceChild("right_wing", CubeListBuilder.create().texOffs(0, 70).addBox(-28, -10, 0, 28, 26, 1), PartPose.offset(-1.5f, 0, 3));
        root.addOrReplaceChild("left_wing", CubeListBuilder.create().texOffs(60, 70).addBox(0, -8, 0, 16, 22, 1), PartPose.offset(1.5f, 0, 3));
        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override public ModelPart root() { return root; }

    @Override
    public void setupAnim(T entity, float walk, float walkSpeed, float age, float headYaw, float headPitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        float partial = age - entity.tickCount;
        head.yRot = headYaw * Mth.DEG_TO_RAD;
        head.xRot = headPitch * Mth.DEG_TO_RAD;
        float swing = Mth.cos(walk * 0.6f) * Math.min(1, walkSpeed), breath = Mth.sin(age * 0.06f) * 0.04f;
        rightLeg.xRot = swing;
        leftLeg.xRot = -swing;
        rightArm.xRot = -swing * 0.6f - entity.raisedArms(partial) * 2.4f - Mth.sin(attackTime * Mth.PI) * 1.9f;
        leftArm.xRot = swing * 0.6f;
        rightArm.zRot = 0.08f + breath;
        leftArm.zRot = -0.08f - breath;
        if (entity.isGuarding()) {
            leftArm.xRot = -1.1f;
            leftArm.yRot = 0.9f;
        }
        if (rightWing == null || leftWing == null) return;
        float open = entity.wings(partial), beat = Mth.sin(age * 0.35f) * 0.25f * open;
        rightWing.yRot = 1.1f - open * 0.9f + beat;
        leftWing.yRot = -1.1f + open * 0.9f - beat;
        rightWing.zRot = 0.15f - open * 0.25f;
        leftWing.zRot = -0.15f + open * 0.25f;
    }
}
