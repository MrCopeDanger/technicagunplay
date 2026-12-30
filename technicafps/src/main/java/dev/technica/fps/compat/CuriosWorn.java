package dev.technica.fps.compat;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.technica.fps.item.FpsItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HeadedModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.client.CuriosRendererRegistry;
import top.theillusivec4.curios.api.client.ICurioRenderer;

/** Client only, and only with Curios installed. Draws the goggles on the face the way the game draws a block worn as a hat. */
public final class CuriosWorn implements ICurioRenderer {
    public static void register() {
        CuriosRendererRegistry.register(FpsItems.HUD_GOGGLES.get(), CuriosWorn::new);
    }

    @Override
    public <T extends LivingEntity, M extends EntityModel<T>> void render(ItemStack stack, SlotContext slot, PoseStack pose,
            RenderLayerParent<T, M> parent, MultiBufferSource buffers, int light, float limbSwing, float limbSwingAmount,
            float partialTick, float age, float headYaw, float headPitch) {
        if (!(parent.getModel() instanceof HeadedModel model)) return;
        LivingEntity wearer = slot.entity();
        pose.pushPose();
        model.getHead().translateAndRotate(pose);
        CustomHeadLayer.translateToHead(pose, false);
        Minecraft.getInstance().getItemRenderer().renderStatic(wearer, stack, ItemDisplayContext.HEAD, false, pose, buffers,
                wearer.level(), light, OverlayTexture.NO_OVERLAY, wearer.getId());
        pose.popPose();
    }
}
