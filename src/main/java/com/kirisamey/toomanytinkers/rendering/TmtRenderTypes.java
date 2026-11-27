package com.kirisamey.toomanytinkers.rendering;

import com.kirisamey.toomanytinkers.rendering.materialmap.MaterialMapTextureManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraftforge.client.RenderTypeGroup;

import java.util.LinkedHashMap;
import java.util.Map;

public class TmtRenderTypes extends RenderType {

    public TmtRenderTypes(String name, VertexFormat format, VertexFormat.Mode mode, int bufferSize,
                          boolean affectsCrumbling, boolean sortOnUpload, Runnable setupState, Runnable clearState) {
        super(name, format, mode, bufferSize, affectsCrumbling, sortOnUpload, setupState, clearState);
    }

    private static RenderType TinkerMapping;
    private static RenderTypeGroup TinkerMappingGroup;

    // Entity tint can vary each frame. Bound this cache instead of retaining every tint forever.
    private static final Map<ArmorKey, RenderType> ARMOR_MAPPING = new LinkedHashMap<>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<ArmorKey, RenderType> eldest) {
            return size() > 512;
        }
    };

    private record ArmorKey(ResourceLocation texture, float red, float green, float blue, float alpha) {
    }

    public static RenderType getArmorMapping(ResourceLocation texture) {
        return getArmorMapping(texture, 1, 1, 1, 1);
    }

    public static RenderType getArmorMapping(ResourceLocation texture, float red, float green, float blue, float alpha) {
        return ARMOR_MAPPING.computeIfAbsent(new ArmorKey(texture, red, green, blue, alpha), key -> create(
                "tinker_armor_map",
                DefaultVertexFormat.NEW_ENTITY,
                VertexFormat.Mode.QUADS,
                256,
                true,
                true,
                CompositeState.builder()
                        .setShaderState(new ShaderStateShard(() -> TmtShaders.setUpArmorMappingShader(
                                key.red(), key.green(), key.blue(), key.alpha())))
                        .setTextureState(new TextureStateShard(key.texture(), false, false) {
                            @Override
                            public void setupRenderState() {
                                super.setupRenderState();
                                RenderSystem.setShaderTexture(3, MaterialMapTextureManager.MAT_TEX_ID);
                            }

                            @Override
                            public void clearRenderState() {
                                super.clearRenderState();
                                RenderSystem.setShaderTexture(3, 0);
                            }
                        })
                        .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                        .setCullState(NO_CULL)
                        .setLightmapState(LIGHTMAP)
                        .setOverlayState(OVERLAY)
                        .setLayeringState(VIEW_OFFSET_Z_LAYERING)
                        .createCompositeState(true)
        ));
    }

    public static RenderType getTinkerMapping() {
        if (TinkerMapping == null) TinkerMapping = create(
                "tinker_map",
                DefaultVertexFormat.NEW_ENTITY,
                VertexFormat.Mode.QUADS,
                256,
                true,
                false,
                RenderType.CompositeState.builder()
                        //.setShaderState(RenderType.RENDERTYPE_ENTITY_TRANSLUCENT_SHADER)
                        .setShaderState(new RenderStateShard.ShaderStateShard(TmtShaders::setUpTinkerMappingShader))
                        // binding sampler
                        .setTextureState(new RenderStateShard.EmptyTextureStateShard(() -> {
                            // Setup logic
                            RenderSystem.setShaderTexture(0, InventoryMenu.BLOCK_ATLAS);
                            RenderSystem.bindTexture(RenderSystem.getShaderTexture(0));

                            RenderSystem.activeTexture(org.lwjgl.opengl.GL13.GL_TEXTURE3);
                            ResourceLocation mapTexId = MaterialMapTextureManager.MAT_TEX_ID;
                            RenderSystem.setShaderTexture(3, mapTexId);
                            RenderSystem.bindTexture(RenderSystem.getShaderTexture(3));

                            RenderSystem.activeTexture(org.lwjgl.opengl.GL13.GL_TEXTURE0);

                        }, () -> {
                            // Clear logic
                            RenderSystem.activeTexture(org.lwjgl.opengl.GL13.GL_TEXTURE3);
                            RenderSystem.bindTexture(0);

                            RenderSystem.activeTexture(org.lwjgl.opengl.GL13.GL_TEXTURE0);
                        }))
                        .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                        .setCullState(NO_CULL)
                        .setLightmapState(LIGHTMAP)
                        .setOverlayState(OVERLAY)
                        .createCompositeState(true)
        );
        return TinkerMapping;
    }

    public static RenderTypeGroup getTinkerMappingGroup() {
        if (TinkerMappingGroup == null)
            TinkerMappingGroup = new RenderTypeGroup(RenderType.translucent(), getTinkerMapping());
        return TinkerMappingGroup;
    }
}
