package com.ancientarcana.client.render;

import com.ancientarcana.AncientArcana;
import com.ancientarcana.client.model.CitadelModel;
import com.ancientarcana.entity.ArcaneCreature;
import com.ancientarcana.entity.ArcaneEcho;
import com.ancientarcana.entity.RiftWraith;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;

import java.util.EnumMap;
import java.util.Map;
import javax.annotation.Nullable;

/** Stone, cloth and what shines in them. Echoes borrow the shape of the others, are seen through, and shine whole. */
public final class CitadelMobRenderer<T extends Mob> extends MobRenderer<T, CitadelModel<T>> {
    private final ResourceLocation texture;
    private final float scale;

    public CitadelMobRenderer(EntityRendererProvider.Context context, ModelLayerLocation layer, float scale, float shadow) {
        super(context, new CitadelModel<>(context.bakeLayer(layer)), shadow);
        String name = "textures/entity/" + layer.getModel().getPath();
        texture = AncientArcana.id(name + ".png");
        this.scale = scale;
        RenderType glow = RenderType.eyes(AncientArcana.id(name + "_glow.png"));
        addLayer(new EyesLayer<>(this) {
            @Override public RenderType renderType() { return glow; }
        });
    }

    private static boolean isGhost(Mob entity) { return entity instanceof RiftWraith || entity instanceof ArcaneCreature arcane && arcane.isEcho(); }

    @Override public ResourceLocation getTextureLocation(T entity) { return texture; }
    @Override protected void scale(T entity, PoseStack pose, float partialTick) { pose.scale(scale, scale, scale); }
    @Override protected int getBlockLightLevel(T entity, BlockPos pos) { return isGhost(entity) ? 13 : super.getBlockLightLevel(entity, pos); }

    @Nullable
    @Override
    protected RenderType getRenderType(T entity, boolean visible, boolean translucent, boolean outlined) {
        // What the game draws for allies that cannot be seen is just as faint as an echo should be.
        if (visible && entity instanceof ArcaneCreature arcane && arcane.isEcho()) return RenderType.entityTranslucentEmissive(texture);
        return visible && isGhost(entity) ? RenderType.entityTranslucent(texture) : super.getRenderType(entity, visible, translucent, outlined);
    }

    /** Chooses among the renderers of the forms an echo can take. */
    public static final class Echo extends EntityRenderer<ArcaneEcho> {
        private final Map<ArcaneEcho.Form, CitadelMobRenderer<ArcaneEcho>> forms = new EnumMap<>(ArcaneEcho.Form.class);

        public Echo(EntityRendererProvider.Context context) {
            super(context);
            forms.put(ArcaneEcho.Form.SENTINEL, new CitadelMobRenderer<>(context, CitadelModel.SENTINEL, 0.78f, 0.3f));
            forms.put(ArcaneEcho.Form.MAGE, new CitadelMobRenderer<>(context, CitadelModel.MAGE, 1, 0.3f));
            forms.put(ArcaneEcho.Form.WRAITH, new CitadelMobRenderer<>(context, CitadelModel.WRAITH, 1, 0.3f));
        }

        @Override public void render(ArcaneEcho entity, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) { forms.get(entity.form()).render(entity, yaw, partialTick, pose, buffers, light); }
        @Override public ResourceLocation getTextureLocation(ArcaneEcho entity) { return forms.get(entity.form()).getTextureLocation(entity); }
    }
}
