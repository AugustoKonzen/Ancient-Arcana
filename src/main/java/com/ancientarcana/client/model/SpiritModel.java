package com.ancientarcana.client.model;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.entity.RadiantSpirit;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;

/** White flame inside a veil of light, with two small wings. */
public final class SpiritModel extends HierarchicalModel<RadiantSpirit> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(AncientArcana.id("radiant_spirit"), "main");
    private final ModelPart root, core, rightWing, leftWing, veil;

    public SpiritModel(ModelPart root) {
        super(RenderType::entityTranslucent);
        this.root = root;
        core = root.getChild("core");
        rightWing = core.getChild("right_wing");
        leftWing = core.getChild("left_wing");
        veil = root.getChild("veil");
    }

    public static LayerDefinition create() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition core = root.addOrReplaceChild("core", CubeListBuilder.create().texOffs(0, 0).addBox(-3, -4, -3, 6, 8, 6), PartPose.offset(0, 17, 0));
        core.addOrReplaceChild("right_wing", CubeListBuilder.create().texOffs(0, 18).addBox(-9, -5, 0, 9, 8, 1), PartPose.offset(-2, -1, 2.5f));
        core.addOrReplaceChild("left_wing", CubeListBuilder.create().texOffs(0, 18).mirror().addBox(0, -5, 0, 9, 8, 1), PartPose.offset(2, -1, 2.5f));
        root.addOrReplaceChild("veil", CubeListBuilder.create().texOffs(24, 0).addBox(-4, -5, -4, 8, 10, 8), PartPose.offset(0, 17, 0));
        return LayerDefinition.create(mesh, 64, 32);
    }

    @Override public ModelPart root() { return root; }

    @Override
    public void setupAnim(RadiantSpirit entity, float walk, float walkSpeed, float age, float headYaw, float headPitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        core.y = veil.y = 17 + Mth.sin(age * 0.12f);
        core.yRot = headYaw * Mth.DEG_TO_RAD;
        veil.yRot = age * 0.04f;
        float beat = Mth.sin(age * 0.5f) * 0.5f;
        rightWing.yRot = 0.4f + beat;
        leftWing.yRot = -0.4f - beat;
    }
}
