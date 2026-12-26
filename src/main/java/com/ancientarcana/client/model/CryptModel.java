package com.ancientarcana.client.model;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.entity.AncientLich;
import com.ancientarcana.entity.DarkCreature;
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

/** The dead of the crypt share their skeleton and movements; only what is left of each one differs. */
public final class CryptModel<T extends Mob> extends HierarchicalModel<T> {
    public static final ModelLayerLocation SOUL = layer("restless_soul"), KNIGHT = layer("crypt_knight"), STALKER = layer("grave_stalker"), COLOSSUS = layer("bone_colossus"), LICH = layer("ancient_lich");
    private static final CubeDeformation LOOSE = new CubeDeformation(0.5f);
    /** How far forward an arm with a staff rests. */
    private static final float HELD = 0.9f;
    private final ModelPart root, head, rightArm, leftArm;
    /** Only the soul has a tail instead of legs, and only some have a barrier of bones. */
    @Nullable private final ModelPart rightLeg, leftLeg, tail, ward, staff;

    public CryptModel(ModelPart root) {
        this.root = root;
        head = root.getChild("head");
        rightArm = root.getChild("right_arm");
        leftArm = root.getChild("left_arm");
        rightLeg = child("right_leg");
        leftLeg = child("left_leg");
        tail = child("tail");
        ward = child("ward");
        staff = rightArm.hasChild("staff") ? rightArm.getChild("staff") : null;
    }

    @Nullable private ModelPart child(String name) { return root.hasChild(name) ? root.getChild(name) : null; }

    private static ModelLayerLocation layer(String name) { return new ModelLayerLocation(AncientArcana.id(name), "main"); }

    private static CubeListBuilder cube(int u, int v) { return CubeListBuilder.create().texOffs(u, v); }

    public static LayerDefinition soul() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("head", cube(0, 0).addBox(-4, -8, -4, 8, 8, 8).texOffs(32, 0).addBox(-4, -8, -4, 8, 8, 8, LOOSE), PartPose.offset(0, 8, 0));
        root.addOrReplaceChild("body", cube(0, 16).addBox(-4, 0, -2, 8, 10, 4), PartPose.offset(0, 8, 0));
        root.addOrReplaceChild("tail", cube(24, 16).addBox(-3, 0, -1.5f, 6, 7, 3), PartPose.offset(0, 17.5f, 0));
        root.addOrReplaceChild("right_arm", cube(44, 16).addBox(-2.5f, -1, -1.5f, 3, 8, 3), PartPose.offset(-4.5f, 9.5f, 0));
        root.addOrReplaceChild("left_arm", cube(44, 16).mirror().addBox(-0.5f, -1, -1.5f, 3, 8, 3), PartPose.offset(4.5f, 9.5f, 0));
        return LayerDefinition.create(mesh, 64, 32);
    }

    public static LayerDefinition knight() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("head", cube(0, 0).addBox(-4, -8, -4, 8, 8, 8).texOffs(32, 0).addBox(-4, -8, -4, 8, 8, 8, LOOSE), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("body", cube(16, 16).addBox(-4, 0, -2, 8, 12, 4).texOffs(16, 32).addBox(-4, 0, -2, 8, 12, 4, LOOSE), PartPose.offset(0, 0, 0));
        PartDefinition arm = root.addOrReplaceChild("right_arm", cube(40, 16).addBox(-1.5f, -2, -1, 2, 12, 2).texOffs(40, 32).addBox(-3.5f, -3, -2.5f, 5, 4, 5), PartPose.offset(-5, 2, 0));
        arm.addOrReplaceChild("sword", cube(56, 42).addBox(-1, -19, -0.5f, 2, 16, 1).texOffs(40, 42).addBox(-3, -3, -1, 6, 1, 2).texOffs(40, 46).addBox(-0.5f, -2, -0.5f, 1, 4, 1),
                PartPose.offsetAndRotation(-0.5f, 9, 0, 1.4f, 0, 0));
        root.addOrReplaceChild("left_arm", cube(48, 16).addBox(-0.5f, -2, -1, 2, 12, 2).texOffs(40, 32).addBox(-1.5f, -3, -2.5f, 5, 4, 5), PartPose.offset(5, 2, 0));
        root.addOrReplaceChild("right_leg", cube(0, 16).addBox(-1, 0, -1, 2, 12, 2).texOffs(0, 32).addBox(-1.5f, 6, -1.5f, 3, 6, 3), PartPose.offset(-2, 12, 0));
        root.addOrReplaceChild("left_leg", cube(8, 16).addBox(-1, 0, -1, 2, 12, 2).texOffs(0, 32).addBox(-1.5f, 6, -1.5f, 3, 6, 3), PartPose.offset(2, 12, 0));
        return LayerDefinition.create(mesh, 64, 64);
    }

    public static LayerDefinition stalker() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("head", cube(0, 0).addBox(-4, -8, -4, 8, 8, 8).texOffs(32, 0).addBox(-4, -8, -4, 8, 8, 8, LOOSE), PartPose.offset(0, 2, -4));
        root.addOrReplaceChild("body", cube(16, 16).addBox(-4, 0, -2, 8, 12, 4).texOffs(0, 32).addBox(-5, -0.5f, -3, 10, 16, 6), PartPose.offsetAndRotation(0, 2, -3, 0.35f, 0, 0));
        root.addOrReplaceChild("right_arm", cube(40, 16).addBox(-2.5f, -1, -1.5f, 3, 16, 3), PartPose.offset(-5, 4, -2.5f));
        root.addOrReplaceChild("left_arm", cube(52, 16).addBox(-0.5f, -1, -1.5f, 3, 16, 3), PartPose.offset(5, 4, -2.5f));
        root.addOrReplaceChild("right_leg", cube(0, 16).addBox(-1.5f, 0, -1.5f, 3, 12, 3), PartPose.offset(-2.2f, 12, 1));
        root.addOrReplaceChild("left_leg", cube(0, 16).mirror().addBox(-1.5f, 0, -1.5f, 3, 12, 3), PartPose.offset(2.2f, 12, 1));
        return LayerDefinition.create(mesh, 64, 64);
    }

    public static LayerDefinition colossus() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("head", cube(0, 0).addBox(-4, -7, -6, 8, 8, 8), PartPose.offset(0, -8, -3));
        root.addOrReplaceChild("body", cube(0, 16).addBox(-9, 0, -5, 18, 14, 10).texOffs(0, 42).addBox(-5, 13, -3.5f, 10, 5, 7), PartPose.offset(0, -8, 0));
        root.addOrReplaceChild("right_arm", cube(56, 0).addBox(-6, -2, -3, 6, 22, 6).texOffs(0, 54).addBox(-8, -6, -4.5f, 9, 8, 9), PartPose.offset(-9, -5, 0));
        root.addOrReplaceChild("left_arm", cube(80, 0).addBox(0, -2, -3, 6, 22, 6).texOffs(0, 54).mirror().addBox(-1, -6, -4.5f, 9, 8, 9), PartPose.offset(9, -5, 0));
        root.addOrReplaceChild("right_leg", cube(36, 54).addBox(-3, 0, -3.5f, 6, 14, 7), PartPose.offset(-4.5f, 10, 0));
        root.addOrReplaceChild("left_leg", cube(62, 54).addBox(-3, 0, -3.5f, 6, 14, 7), PartPose.offset(4.5f, 10, 0));
        root.addOrReplaceChild("ward", cube(0, 76).addBox(-13, -13, 0, 26, 26, 1), PartPose.offset(0, 10, -13));
        return LayerDefinition.create(mesh, 128, 128);
    }

    public static LayerDefinition lich() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("head", cube(0, 0).addBox(-4, -8, -4, 8, 8, 8).texOffs(32, 0).addBox(-4.5f, -11, -4.5f, 9, 4, 9), PartPose.offset(0, -5, 0));
        root.addOrReplaceChild("body", cube(0, 16).addBox(-4, 0, -2.5f, 8, 13, 5).texOffs(28, 16).addBox(-7, -1, -3.5f, 14, 4, 7).texOffs(0, 34).addBox(-6, 12, -4, 12, 15, 8), PartPose.offset(0, -5, 0));
        PartDefinition arm = root.addOrReplaceChild("right_arm", cube(72, 16).addBox(-2, -1, -1.5f, 3, 14, 3).texOffs(84, 16).addBox(-3, 0, -2.5f, 5, 9, 5), PartPose.offset(-6.5f, -3, 0));
        arm.addOrReplaceChild("staff", cube(120, 0).addBox(-1, -23, -1, 2, 40, 2).texOffs(72, 34).addBox(-3, -29, -3, 6, 6, 6), PartPose.offsetAndRotation(-0.5f, 11.5f, 0, HELD, 0, 0));
        root.addOrReplaceChild("left_arm", cube(72, 16).mirror().addBox(-1, -1, -1.5f, 3, 14, 3).texOffs(84, 16).mirror().addBox(-2, 0, -2.5f, 5, 9, 5), PartPose.offset(6.5f, -3, 0));
        root.addOrReplaceChild("right_leg", cube(104, 16).addBox(-1, 0, -1, 2, 12, 2), PartPose.offset(-2, 11.5f, 0));
        root.addOrReplaceChild("left_leg", cube(104, 16).addBox(-1, 0, -1, 2, 12, 2), PartPose.offset(2, 11.5f, 0));
        root.addOrReplaceChild("ward", cube(0, 60).addBox(-11, -13, -11, 22, 26, 22), PartPose.offset(0, 8, 0));
        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override public ModelPart root() { return root; }

    @Override
    public void setupAnim(T entity, float walk, float walkSpeed, float age, float headYaw, float headPitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        DarkCreature dark = entity instanceof DarkCreature creature ? creature : null;
        float raised = dark == null ? 0 : dark.raisedArms(age - entity.tickCount);
        head.yRot = headYaw * Mth.DEG_TO_RAD;
        head.xRot = headPitch * Mth.DEG_TO_RAD;
        float swing = Mth.cos(walk * 0.6f) * Math.min(1, walkSpeed), breath = Mth.sin(age * 0.06f) * 0.04f;
        if (tail != null) {
            tail.xRot = 0.35f + Mth.sin(age * 0.1f) * 0.2f;
            rightArm.xRot = leftArm.xRot = -0.9f + Mth.sin(age * 0.08f) * 0.12f;
            root.y = Mth.sin(age * 0.08f) * 1.5f - 1.5f;
        } else {
            rightArm.xRot = -swing * 0.6f - raised * 2.4f - Mth.sin(attackTime * Mth.PI) * 1.9f;
            leftArm.xRot = swing * 0.6f - raised * 1.1f;
        }
        if (rightLeg != null && leftLeg != null) {
            rightLeg.xRot = swing;
            leftLeg.xRot = -swing;
        }
        // Upright at rest, and swung with the arm.
        if (staff != null) rightArm.xRot -= HELD * (1 - raised * 0.5f);
        rightArm.zRot = 0.08f + breath;
        leftArm.zRot = -0.08f - breath;
        if (ward == null) return;
        ward.visible = dark != null && dark.isGuarding();
        // The one of the lich surrounds it and turns.
        if (entity instanceof AncientLich) ward.yRot = age * 0.05f;
    }
}
