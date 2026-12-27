package com.ancientarcana.client.render;

import com.ancientarcana.AncientArcana;
import com.mojang.datafixers.util.Pair;
import net.minecraft.client.model.BoatModel;
import net.minecraft.client.model.ChestBoatModel;
import net.minecraft.client.model.ListModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.BoatRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.vehicle.Boat;

/** The boat of the game, with our wood. */
public final class AstralBoatRenderer extends BoatRenderer {
    private final Pair<ResourceLocation, ListModel<Boat>> look;

    public AstralBoatRenderer(EntityRendererProvider.Context context, boolean chest) {
        super(context, chest);
        look = Pair.of(AncientArcana.id("textures/entity/" + (chest ? "chest_boat" : "boat") + "/astral.png"),
                chest ? new ChestBoatModel(context.bakeLayer(ModelLayers.createChestBoatModelName(Boat.Type.OAK))) : new BoatModel(context.bakeLayer(ModelLayers.createBoatModelName(Boat.Type.OAK))));
    }

    @Override public Pair<ResourceLocation, ListModel<Boat>> getModelWithLocation(Boat boat) { return look; }
}
