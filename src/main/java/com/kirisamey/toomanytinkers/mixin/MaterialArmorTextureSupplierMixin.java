package com.kirisamey.toomanytinkers.mixin;

import com.kirisamey.toomanytinkers.configs.TmtConfig;
import com.kirisamey.toomanytinkers.rendering.TmtArmorTexture;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.Util;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import slimeknights.tconstruct.library.client.armor.texture.ArmorTextureSupplier.ArmorTexture;
import slimeknights.tconstruct.library.client.armor.texture.MaterialArmorTextureSupplier;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;

import java.util.function.Function;

@Mixin(MaterialArmorTextureSupplier.class)
public class MaterialArmorTextureSupplierMixin {
    @ModifyReturnValue(method = "materialGetter", at = @At("RETURN"), remap = false)
    private static Function<String, ArmorTexture> wrapMaterialGetter(Function<String, ArmorTexture> original,
                                                                   ResourceLocation base) {
        if (TmtConfig.isVanillaInjectDisabled()) {
            return original;
        }
        return Util.memoize(materialString -> {
            var fallback = original.apply(materialString);
            // Keep EMPTY identity: first_present layers and first-layer glint depend on it.
            if (fallback == ArmorTexture.EMPTY) {
                return fallback;
            }
            var material = MaterialVariantId.tryParse(materialString);
            if (material == null) {
                return fallback;
            }
            return new TmtArmorTexture(base, material.getLocation('_'), fallback);
        });
    }
}
