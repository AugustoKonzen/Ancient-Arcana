package com.ancientarcana.client.model;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.entity.ElementalWisp;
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

/** A solid core inside a translucent shell, with shards in orbit. */
public final class WispModel extends HierarchicalModel<ElementalWisp> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(AncientArcana.id("elemental_wisp"), "main");
    private static final int SHARDS = 4;
    private final ModelPart root, core, shell;
    private final ModelPart[] shards = new ModelPart[SHARDS];

    public WispModel(ModelPart root) {
        super(RenderType::entityTranslucent);
        this.root = root;
        core = root.getChild("core");
        shell = root.getChild("shell");
        for (int i = 0; i < SHARDS; i++) shards[i] = root.getChild("shard" + i);
    }

    public static LayerDefinition create() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("core", CubeListBuilder.create().texOffs(0, 0).addBox(-3, -3, -3, 6, 6, 6), PartPose.offset(0, 18, 0));
        for (int i = 0; i < SHARDS; i++) root.addOrReplaceChild("shard" + i, CubeListBuilder.create().texOffs(24, 0).addBox(-1, -2, -1, 2, 4, 2), PartPose.offset(0, 18, 0));
        root.addOrReplaceChild("shell", CubeListBuilder.create().texOffs(0, 12).addBox(-4, -4, -4, 8, 8, 8), PartPose.offset(0, 18, 0));
        return LayerDefinition.create(mesh, 64, 32);
    }

    @Override public ModelPart root() { return root; }

    @Override
    public void setupAnim(ElementalWisp entity, float walk, float walkSpeed, float age, float headYaw, float headPitch) {
        float bob = Mth.sin(age * 0.12f);
        core.y = shell.y = 18 + bob;
        core.yRot = headYaw * Mth.DEG_TO_RAD;
        core.xRot = headPitch * Mth.DEG_TO_RAD;
        shell.yRot = -age * 0.05f;
        shell.zRot = 0.6f + bob * 0.1f;
        for (int i = 0; i < SHARDS; i++) {
            float angle = age * 0.12f + Mth.TWO_PI * i / SHARDS;
            shards[i].x = Mth.cos(angle) * 8;
            shards[i].z = Mth.sin(angle) * 8;
            shards[i].y = 18 + Mth.sin(age * 0.1f + i * 1.7f) * 3;
            shards[i].yRot = angle;
        }
    }
}
