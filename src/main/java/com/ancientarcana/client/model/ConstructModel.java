package com.ancientarcana.client.model;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.entity.ElementalConstruct;
import com.ancientarcana.entity.ThePrimordial;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/** The three statues share their skeleton and movements; only the stones differ. */
public final class ConstructModel<T extends ElementalConstruct> extends HierarchicalModel<T> {
    public static final ModelLayerLocation GUARDIAN = layer("ancient_elemental_guardian"), GOLEM = layer("elemental_golem"), PRIMORDIAL = layer("the_primordial");
    private final ModelPart root, head, rightArm, leftArm, rightLeg, leftLeg;

    public ConstructModel(ModelPart root) {
        this.root = root;
        head = root.getChild("head");
        rightArm = root.getChild("right_arm");
        leftArm = root.getChild("left_arm");
        rightLeg = root.getChild("right_leg");
        leftLeg = root.getChild("left_leg");
    }

    private static ModelLayerLocation layer(String name) { return new ModelLayerLocation(AncientArcana.id(name), "main"); }

    public static LayerDefinition guardian() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-4, -8, -4, 8, 8, 8), PartPose.offset(0, -2, 0));
        root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 16).addBox(-5, 0, -3, 10, 14, 6), PartPose.offset(0, -2, 0));
        root.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(32, 16).addBox(-4, -2, -2.5f, 4, 16, 5)
                .texOffs(32, 0).addBox(-5, -3.5f, -3.5f, 6, 3, 7), PartPose.offset(-5, 0, 0));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(0, 37).addBox(0, -2, -2.5f, 4, 16, 5)
                .texOffs(32, 0).addBox(-1, -3.5f, -3.5f, 6, 3, 7), PartPose.offset(5, 0, 0));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(18, 37).addBox(-2, 0, -2.5f, 4, 12, 5), PartPose.offset(-2.6f, 12, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(36, 37).addBox(-2, 0, -2.5f, 4, 12, 5), PartPose.offset(2.6f, 12, 0));
        return LayerDefinition.create(mesh, 64, 64);
    }

    public static LayerDefinition golem() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(64, 0).addBox(-4, -6, -8, 8, 8, 8), PartPose.offset(0, -9, -2));
        root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-10, 0, -6, 20, 16, 12)
                .texOffs(0, 28).addBox(-6, 16, -4, 12, 5, 8), PartPose.offset(0, -9, 0));
        root.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(0, 41).addBox(-8, -3, -4, 8, 26, 8), PartPose.offset(-10, -6, 0));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(32, 41).addBox(0, -3, -4, 8, 26, 8), PartPose.offset(10, -6, 0));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(64, 16).addBox(-3.5f, 0, -4, 7, 12, 8), PartPose.offset(-4.5f, 12, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(94, 16).addBox(-3.5f, 0, -4, 7, 12, 8), PartPose.offset(4.5f, 12, 0));
        return LayerDefinition.create(mesh, 128, 128);
    }

    public static LayerDefinition primordial() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(68, 11).addBox(-4, -9, -5, 8, 9, 8), PartPose.offset(0, -6, -3));
        head.addOrReplaceChild("right_horn", CubeListBuilder.create().texOffs(100, 11).addBox(-1, -7, -1, 2, 7, 2), PartPose.offsetAndRotation(-3, -8, -2, 0.2f, 0, -0.5f));
        head.addOrReplaceChild("left_horn", CubeListBuilder.create().texOffs(100, 11).addBox(-1, -7, -1, 2, 7, 2), PartPose.offsetAndRotation(3, -8, -2, 0.2f, 0, 0.5f));
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-11, 0, -6, 22, 18, 12)
                .texOffs(68, 0).addBox(-4, 4, -8, 8, 8, 3), PartPose.offset(0, -6, 0));
        float[][] crystals = {{-6, 2, -0.35f}, {0, 0, 0}, {6, 2, 0.35f}};
        for (int i = 0; i < crystals.length; i++) {
            body.addOrReplaceChild("crystal" + i, CubeListBuilder.create().texOffs(0, 67).addBox(-2, -10, -2, 4, 12, 4),
                    PartPose.offsetAndRotation(crystals[i][0], crystals[i][1], 5, -0.6f, 0, crystals[i][2]));
        }
        root.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(0, 30).addBox(-9, -3, -4.5f, 9, 28, 9)
                .texOffs(20, 72).addBox(-10.5f, -5, -5.5f, 11, 6, 11), PartPose.offset(-11, -3, 0));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(36, 30).addBox(0, -3, -4.5f, 9, 28, 9)
                .texOffs(20, 72).addBox(-0.5f, -5, -5.5f, 11, 6, 11), PartPose.offset(11, -3, 0));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(72, 30).addBox(-4, 0, -4.5f, 8, 12, 9), PartPose.offset(-5.5f, 12, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(72, 51).addBox(-4, 0, -4.5f, 8, 12, 9), PartPose.offset(5.5f, 12, 0));
        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override public ModelPart root() { return root; }

    @Override
    public void setupAnim(T entity, float walk, float walkSpeed, float age, float headYaw, float headPitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        head.yRot = headYaw * Mth.DEG_TO_RAD;
        head.xRot = headPitch * Mth.DEG_TO_RAD;
        float swing = Mth.cos(walk * 0.5f) * Math.min(1, walkSpeed);
        rightLeg.xRot = swing * 1.1f;
        leftLeg.xRot = -swing * 1.1f;
        float raised = entity.raisedArms(age - entity.tickCount) * 2.7f, blow = Mth.sin(attackTime * Mth.PI) * 1.8f, breath = Mth.sin(age * 0.06f) * 0.04f;
        rightArm.xRot = -swing * 0.7f - raised - blow;
        leftArm.xRot = swing * 0.7f - raised - blow;
        if (entity instanceof ThePrimordial boss && boss.isRising()) {
            // Head down until it stands, then the arms open.
            float open = Mth.clamp(boss.risen(age - entity.tickCount) * 3 - 2, 0, 1);
            head.xRot = 0.8f * (1 - open);
            head.yRot = 0;
            rightArm.xRot = leftArm.xRot = -0.5f * (1 - open) - 2.6f * open;
        }
        rightArm.zRot = 0.06f + breath;
        leftArm.zRot = -0.06f - breath;
    }
}
