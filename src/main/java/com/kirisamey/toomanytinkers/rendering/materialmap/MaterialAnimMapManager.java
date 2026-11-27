package com.kirisamey.toomanytinkers.rendering.materialmap;

import com.kirisamey.toomanytinkers.TooManyTinkers;
import com.kirisamey.toomanytinkers.lib.ListMap;
import com.kirisamey.toomanytinkers.rendering.materialmap.events.MaterialAnimFrameUpdatedEvent;
import com.kirisamey.toomanytinkers.utils.TmtColorUtils;
import com.kirisamey.toomanytinkers.utils.TmtLookupUtils;
import com.mojang.logging.LogUtils;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.metadata.animation.AnimationMetadataSection;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class MaterialAnimMapManager {

    private static final ListMap<ResourceLocation> ANIM_MAP = new ListMap<>();
    private static final List<AnimInfo> ANIM_INFOS = new ArrayList<>();


    // <editor-fold desc="Map">

    static void clear() {
        ANIM_MAP.clear();
        ANIM_INFOS.clear();
    }

    static Optional<AnimMatWriter> startAddMat(ResourceLocation materialId, ResourceLocation meta) {
        var metaData = getAnimMatInfo(meta);
        if (metaData.isEmpty()) return Optional.empty();
        var animId = ANIM_MAP.tryAdd(materialId);
        if (animId < 0) return Optional.empty();
        var animInfo = new AnimInfo(animId, metaData.get());
        ANIM_INFOS.add(animInfo);
        return metaData.map(section -> new AnimMatWriter(animInfo.frames));
    }

    private static Optional<AnimationMetadataSection> getAnimMatInfo(ResourceLocation meta) {
        var resourceManager = Minecraft.getInstance().getResourceManager();
        var res = resourceManager.getResource(meta);
        if (res.isEmpty()) {
            LogUtils.getLogger().error("Failed to get meta {}: did not found", meta);
            return Optional.empty();
        }
        try {
            return res.get().metadata().getSection(AnimationMetadataSection.SERIALIZER);
        } catch (IOException | ClassCastException e) {
            throw new RuntimeException(e);
        }
    }

    static int tryGetAnimIndex(ResourceLocation material) {
        return ANIM_MAP.getIndex(material);

    }

    /** Returns the current frame's mapping data in ARGB order, including the initial frame. */
    public static int getCurrentVertexColor(int animationId, boolean isLarge) {
        if (animationId < 0 || animationId >= ANIM_INFOS.size()) return -1;
        return ANIM_INFOS.get(animationId).getVertexColor(isLarge);
    }

    // </editor-fold>


    // <editor-fold desc="Update">

    private static void update() {
        ANIM_INFOS.forEach(AnimInfo::update);
    }

    // </editor-fold>


    // <editor-fold desc="Event">

    @Mod.EventBusSubscriber(modid = TooManyTinkers.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
    public static class EventSubscriber {
        @SubscribeEvent
        public static void OnClientTick(TickEvent.ClientTickEvent e) {
            if (e.phase == TickEvent.Phase.END) update();
        }
    }

    // </editor-fold>


    // <editor-fold desc="SubClass">

    @RequiredArgsConstructor(access = AccessLevel.PRIVATE)
    public static class AnimMatWriter {
        private final List<FrameInfo> list;

        public void addFrame(boolean is3D, int index, boolean is32x) {
            list.add(new FrameInfo(index, is3D, is32x));
        }
    }

    @SuppressWarnings("ClassCanBeRecord")
    @RequiredArgsConstructor
    static class FrameInfo {
        @Getter private final int id;
        @Getter private final boolean is3D;
        @Getter private final boolean is32x;
    }

    @RequiredArgsConstructor
    private static class AnimInfo {
        private final int id;
        private final List<FrameInfo> frames = new ArrayList<>();
        private final AnimationMetadataSection meta;

        private int currentFrame = 0;
        private int currentFrameTime = 0;

        private int getVertexColor(boolean isLarge) {
            if (frames.isEmpty()) return -1;
            var frameIndex = meta.frames.isEmpty() ? currentFrame : meta.frames.get(currentFrame).getIndex();
            if (frameIndex < 0 || frameIndex >= frames.size()) return -1;

            var frame = frames.get(frameIndex);
            var index = frame.is3D() ? frame.getId() + MaterialMapsManager.getUnitsFor1D() : frame.getId();
            return TmtLookupUtils.getVertexColor(index, frame.is3D(), isLarge, frame.is32x());
        }

        void update() {
            if (frames.isEmpty()) return;

            currentFrameTime++;

            var defaultFrameTime = meta.getDefaultFrameTime();

            if (meta.frames.isEmpty()) {
                if (currentFrameTime < defaultFrameTime) return;
                currentFrameTime = 0;
                currentFrame = (currentFrame + 1) % frames.size();
            } else {
                var frame = meta.frames.get(currentFrame);
                int frameTime = frame.getTime(defaultFrameTime);
                if (currentFrameTime < frameTime) return;
                currentFrameTime = 0;
                currentFrame = (currentFrame + 1) % meta.frames.size();

                var newFrame = meta.frames.get(currentFrame);
                var newFrameIndex = newFrame.getIndex();
                if (newFrameIndex < 0 || newFrameIndex >= frames.size()) {
                    LogUtils.getLogger().error("Anim Material {} have only {} frames, but frame {} required by meta",
                            ANIM_MAP.getValue(id), frames.size(), newFrameIndex);
                    MinecraftForge.EVENT_BUS.post(new MaterialAnimFrameUpdatedEvent(id, currentFrame, 0xffffffff, 0xffffffff));
                    return;
                }
            }

            var color = TmtColorUtils.Argb2Abgr(getVertexColor(false));
            var largeColor = TmtColorUtils.Argb2Abgr(getVertexColor(true));
            MinecraftForge.EVENT_BUS.post(new MaterialAnimFrameUpdatedEvent(id, currentFrame, color, largeColor));
        }
    }

    // </editor-fold>
}
