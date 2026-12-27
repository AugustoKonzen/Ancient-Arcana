package com.ancientarcana.client.model;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.entity.ArcaneCreature;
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

/** Creatures of the convergence. As in the other dungeons they share their movements, and only have the parts that each one needs. */
public final class CitadelModel<T extends Mob> extends HierarchicalModel<T> {
    public static final ModelLayerLocation WRAITH = layer("rift_wraith"), SENTINEL = layer("astral_sentinel"), MAGE = layer("convergence_mage"), COLOSSUS = layer("arcane_colossus");
    private static final CubeDeformation LOOSE = new CubeDeformation(0.5f);
    private final ModelPart root, head, rightArm, leftArm;
    /** Only some have legs, a tail instead of them, or something that turns around them. */
    @Nullable private final ModelPart rightLeg, leftLeg, tail, orbit, shield;

    public CitadelModel(ModelPart root) {
        this.root = root;
        head = root.getChild("head");
        rightArm = root.getChild("right_arm");
        leftArm = root.getChild("left_arm");
        rightLeg = child(root, "right_leg");
        leftLeg = child(root, "left_leg");
        tail = child(root, "tail");
        orbit = child(root, "orbit");
        shield = child(leftArm, "shield");
    }

    @Nullable private static ModelPart child(ModelPart parent, String name) { return parent.hasChild(name) ? parent.getChild(name) : null; }
    private static ModelLayerLocation layer(String name) { return new ModelLayerLocation(AncientArcana.id(name), "main"); }
    private static CubeListBuilder cube(int u, int v) { return CubeListBuilder.create().texOffs(u, v); }

    public static LayerDefinition wraith() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("head", cube(0, 0).addBox(-4, -8, -4, 8, 8, 8).texOffs(32, 0).addBox(-4, -8, -4, 8, 8, 8, LOOSE), PartPose.offset(0, 1, 0));
        root.addOrReplaceChild("body", cube(0, 16).addBox(-4, 0, -2, 8, 12, 4).texOffs(0, 32).addBox(-5, -0.5f, -3, 10, 13, 6), PartPose.offset(0, 1, 0));
        PartDefinition tail = root.addOrReplaceChild("tail", cube(32, 32).addBox(-4, 0, -2, 8, 7, 4), PartPose.offset(0, 13, 0));
        tail.addOrReplaceChild("end", cube(32, 45).addBox(-2.5f, 0, -1.5f, 5, 6, 3), PartPose.offsetAndRotation(0, 6.5f, 0, 0.3f, 0, 0));
        root.addOrReplaceChild("right_arm", cube(24, 16).addBox(-2.5f, -1, -1.5f, 3, 14, 3), PartPose.offset(-5, 3, 0));
        root.addOrReplaceChild("left_arm", cube(24, 16).mirror().addBox(-0.5f, -1, -1.5f, 3, 14, 3), PartPose.offset(5, 3, 0));
        PartDefinition orbit = root.addOrReplaceChild("orbit", CubeListBuilder.create(), PartPose.offset(0, 8, 0));
        for (int i = 0; i < 4; i++) orbit.addOrReplaceChild("shard" + i, cube(56, 16).addBox(-1, -3, -1, 2, 6, 2), around(i, 4, 10, i * 3 - 5, 0.4f));
        return LayerDefinition.create(mesh, 64, 64);
    }

    public static LayerDefinition sentinel() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("head", cube(0, 0).addBox(-4, -9, -4, 8, 9, 8).texOffs(32, 0).addBox(-1, -13, -5, 2, 12, 10), PartPose.offset(0, -9, 0));
        root.addOrReplaceChild("body", cube(0, 24).addBox(-7, 0, -3.5f, 14, 12, 7).texOffs(0, 44).addBox(-4.5f, 11.5f, -2.5f, 9, 7, 5).texOffs(44, 24).addBox(-2, 3, -4.5f, 4, 5, 1), PartPose.offset(0, -9, 0));
        PartDefinition arm = root.addOrReplaceChild("right_arm", cube(56, 0).addBox(-4, -2, -2.5f, 5, 20, 5).texOffs(76, 0).addBox(-6, -5, -4, 8, 7, 8), PartPose.offset(-8, -7, 0));
        arm.addOrReplaceChild("blade", cube(108, 0).addBox(-0.5f, -3, -2.5f, 1, 26, 5), PartPose.offsetAndRotation(-1.5f, 17, 0, -1.25f, 0, 0));
        PartDefinition left = root.addOrReplaceChild("left_arm", cube(56, 0).mirror().addBox(-1, -2, -2.5f, 5, 20, 5).texOffs(76, 0).mirror().addBox(-2, -5, -4, 8, 7, 8), PartPose.offset(8, -7, 0));
        left.addOrReplaceChild("shield", cube(0, 60).addBox(0, -10, -7, 2, 22, 14), PartPose.offset(4, 13, 0));
        for (int side = -1; side <= 1; side += 2) root.addOrReplaceChild(side < 0 ? "right_leg" : "left_leg", cube(76, 32).mirror(side > 0).addBox(-2.5f, 0, -2.5f, 5, 15, 5).texOffs(96, 32).mirror(side > 0).addBox(-3, 9, -3.5f, 6, 6, 7), PartPose.offset(side * 3.5f, 9, 0));
        return LayerDefinition.create(mesh, 128, 128);
    }

    public static LayerDefinition mage() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("head", cube(0, 0).addBox(-4, -8, -4, 8, 8, 8).texOffs(32, 0).addBox(-4, -8, -4, 8, 8, 8, LOOSE), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("body", cube(0, 16).addBox(-4, 0, -2, 8, 12, 4).texOffs(0, 32).addBox(-5, 11, -3.5f, 10, 13, 7).texOffs(64, 0).addBox(-6, -5, 2.5f, 12, 6, 1), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("right_arm", cube(24, 16).addBox(-3, -2, -2, 4, 12, 4).texOffs(40, 16).addBox(-3.5f, 3, -3, 5, 7, 6), PartPose.offset(-5, 2, 0));
        root.addOrReplaceChild("left_arm", cube(24, 16).mirror().addBox(-1, -2, -2, 4, 12, 4).texOffs(40, 16).mirror().addBox(-1.5f, 3, -3, 5, 7, 6), PartPose.offset(5, 2, 0));
        PartDefinition orbit = root.addOrReplaceChild("orbit", CubeListBuilder.create(), PartPose.offset(0, -3, 0));
        for (int i = 0; i < 3; i++) orbit.addOrReplaceChild("orb" + i, cube(64, 10 + i * 6).addBox(-1.5f, -1.5f, -1.5f, 3, 3, 3), around(i, 3, 10, 0, 0));
        return LayerDefinition.create(mesh, 128, 64);
    }

    public static LayerDefinition colossus() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("head", cube(0, 0).addBox(-4.5f, -8, -6, 9, 8, 9), PartPose.offset(0, -13, -4));
        PartDefinition body = root.addOrReplaceChild("body", cube(0, 18).addBox(-11, 0, -6, 22, 17, 12).texOffs(0, 48).addBox(-7, 16.5f, -4.5f, 14, 8, 9).texOffs(46, 48).addBox(-4, 4, -7, 8, 8, 2), PartPose.offset(0, -16, 0));
        float[][] crystals = {{-6, 2, 4, -0.7f, -0.35f}, {0, 0, 5, -0.6f, 0}, {6, 2, 4, -0.7f, 0.4f}, {-2, 7, 6, -1.0f, -0.2f}, {4, 8, 6, -1.1f, 0.3f}};
        for (int i = 0; i < crystals.length; i++) {
            float[] c = crystals[i];
            body.addOrReplaceChild("crystal" + i, i < 3 ? cube(0, 88).addBox(-2, -15, -2, 4, 16, 4) : cube(16, 88).addBox(-1.5f, -9, -1.5f, 3, 10, 3), PartPose.offsetAndRotation(c[0], c[1], c[2], c[3], 0, c[4]));
        }
        root.addOrReplaceChild("right_arm", cube(70, 0).addBox(-8, -3, -4, 8, 26, 8).texOffs(70, 36).addBox(-10, -8, -5.5f, 11, 9, 11).texOffs(0, 68).addBox(-9, 19, -5, 10, 9, 10), PartPose.offset(-11, -11, 0));
        root.addOrReplaceChild("left_arm", cube(70, 0).mirror().addBox(0, -3, -4, 8, 26, 8).texOffs(70, 36).mirror().addBox(-1, -8, -5.5f, 11, 9, 11).texOffs(0, 68).mirror().addBox(-1, 19, -5, 10, 9, 10), PartPose.offset(11, -11, 0));
        root.addOrReplaceChild("right_leg", cube(42, 66).addBox(-4, 0, -4.5f, 8, 15, 9), PartPose.offset(-5.5f, 9, 0));
        root.addOrReplaceChild("left_leg", cube(42, 66).mirror().addBox(-4, 0, -4.5f, 8, 15, 9), PartPose.offset(5.5f, 9, 0));
        return LayerDefinition.create(mesh, 128, 128);
    }

    /** One of several things evenly spread around the center. */
    private static PartPose around(int i, int of, float radius, float y, float tilt) {
        float angle = i * Mth.TWO_PI / of;
        return PartPose.offsetAndRotation(Mth.cos(angle) * radius, y, Mth.sin(angle) * radius, tilt, angle, tilt);
    }

    @Override public ModelPart root() { return root; }

    @Override
    public void setupAnim(T entity, float walk, float walkSpeed, float age, float headYaw, float headPitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        ArcaneCreature arcane = entity instanceof ArcaneCreature creature ? creature : null;
        float raised = arcane == null ? 0 : arcane.raisedArms(age - entity.tickCount);
        head.yRot = headYaw * Mth.DEG_TO_RAD;
        head.xRot = headPitch * Mth.DEG_TO_RAD;
        float swing = Mth.cos(walk * 0.6f) * Math.min(1, walkSpeed), breath = Mth.sin(age * 0.06f) * 0.04f, blow = Mth.sin(attackTime * Mth.PI) * 1.8f;
        if (rightLeg == null || leftLeg == null) {
            rightArm.xRot = -0.35f + Mth.sin(age * 0.08f) * 0.1f - raised * 1.9f - blow;
            leftArm.xRot = -0.35f + Mth.cos(age * 0.08f) * 0.1f - raised * 1.9f;
        } else {
            rightArm.xRot = -swing * 0.6f - raised * 2.3f - blow;
            leftArm.xRot = swing * 0.6f - (shield == null ? raised * 2.3f : 0);
            rightLeg.xRot = swing;
            leftLeg.xRot = -swing;
        }
        rightArm.zRot = 0.08f + breath;
        leftArm.zRot = -0.08f - breath;
        if (tail != null) {
            tail.xRot = 0.15f + Mth.sin(age * 0.1f) * 0.15f + Math.min(1, walkSpeed) * 0.5f;
            root.y = Mth.sin(age * 0.08f) * 1.5f - 3;
        }
        if (orbit != null) {
            orbit.yRot = age * (0.04f + raised * 0.12f);
            orbit.y += Mth.sin(age * 0.07f) * 1.2f;
        }
        if (shield != null && arcane != null && arcane.isGuarding()) {
            // Across the chest, with the shield towards whoever it is looking at.
            leftArm.xRot = -1.15f;
            leftArm.yRot = 1.25f;
            leftArm.zRot = 0;
        }
    }
}
