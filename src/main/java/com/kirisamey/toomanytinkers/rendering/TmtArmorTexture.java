package com.kirisamey.toomanytinkers.rendering;

import com.kirisamey.toomanytinkers.configs.TmtConfig;
import com.kirisamey.toomanytinkers.configs.TmtExcludes;
import com.kirisamey.toomanytinkers.rendering.materialmap.MaterialAnimMapManager;
import com.kirisamey.toomanytinkers.rendering.materialmap.MaterialMapsManager;
import com.kirisamey.toomanytinkers.utils.TmtLookupUtils;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import slimeknights.tconstruct.library.client.armor.texture.ArmorTextureSupplier;
import slimeknights.tconstruct.library.client.armor.texture.ArmorTextureSupplier.ArmorTexture;
import slimeknights.tconstruct.library.client.armor.texture.TintedArmorTexture;

import java.util.List;

/** A material armor layer whose palette and animation frame are resolved at render time. */
public record TmtArmorTexture(ResourceLocation base, ResourceLocation material, ArmorTexture fallback)
        implements ArmorTexture {

    @Override
    public void renderTexture(Model model, PoseStack matrices, MultiBufferSource buffers,
                              int packedLight, int packedOverlay, float red, float green, float blue,
                              float alpha, boolean hasGlint) {
        // Use the same texture-relative IDs as item exclusions, e.g.
        // tconstruct:tinker_armor/plate/plating_armor%tconstruct:iron.
        if (TmtConfig.isVanillaInjectDisabled()
                || TmtExcludes.isExcluded(base.withPrefix("tinker_armor/"), material)) {
            fallback.renderTexture(model, matrices, buffers, packedLight, packedOverlay, red, green, blue, alpha, hasGlint);
            return;
        }

        var info = MaterialMapsManager.getTexInfo(material);
        int color;
        int luminosity;
        List<String> fallbacks;
        if (info instanceof MaterialMapsManager.MatType.Mat1D mat) {
            color = TmtLookupUtils.getVertexColor(mat.getId(), false, false, false);
            luminosity = mat.getEmissivity();
            fallbacks = mat.getFallbacks();
        } else if (info instanceof MaterialMapsManager.MatType.Mat3D mat) {
            color = TmtLookupUtils.getVertexColor(mat.getId(), true, false, mat.is32x());
            luminosity = mat.getEmissivity();
            fallbacks = mat.getFallbacks();
        } else if (info instanceof MaterialMapsManager.MatType.Mat4D mat) {
            color = MaterialAnimMapManager.getCurrentVertexColor(mat.getAnim(), false);
            luminosity = mat.getEmissivity();
            fallbacks = mat.getFallbacks();
        } else {
            fallback.renderTexture(model, matrices, buffers, packedLight, packedOverlay, red, green, blue, alpha, hasGlint);
            return;
        }

        if (color == -1) {
            fallback.renderTexture(model, matrices, buffers, packedLight, packedOverlay, red, green, blue, alpha, hasGlint);
            return;
        }

        var texture = base;
        for (var suffix : fallbacks) {
            var candidate = base.withSuffix("_" + suffix);
            if (ArmorTextureSupplier.TEXTURE_VALIDATOR.test(candidate)) {
                texture = candidate;
                break;
            }
        }

        var renderType = TmtRenderTypes.getArmorMapping(ArmorTextureSupplier.getTexturePath(texture), red, green, blue, alpha);
        var buffer = ItemRenderer.getArmorFoilBuffer(buffers, renderType, false, hasGlint);
        if (luminosity > 0) {
            packedLight = TintedArmorTexture.applyLuminosity(packedLight, luminosity);
        }
        // Color carries palette coordinates, not a tint. Entity RGBA is a separate shader uniform.
        model.renderToBuffer(matrices, buffer, packedLight, packedOverlay,
                FastColor.ARGB32.red(color) / 255.0F,
                FastColor.ARGB32.green(color) / 255.0F,
                FastColor.ARGB32.blue(color) / 255.0F,
                FastColor.ARGB32.alpha(color) / 255.0F);
    }
}
