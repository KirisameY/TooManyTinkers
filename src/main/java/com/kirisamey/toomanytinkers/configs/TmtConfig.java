package com.kirisamey.toomanytinkers.configs;

import com.ibm.icu.impl.Pair;
import com.kirisamey.toomanytinkers.TooManyTinkers;
import com.mojang.logging.LogUtils;
import lombok.Getter;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.config.ModConfigEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

@Mod.EventBusSubscriber(modid = TooManyTinkers.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public class TmtConfig {

    // <editor-fold desc="Define">
    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();

    private static final ForgeConfigSpec.ConfigValue<Boolean> OCULUS_WARNING_DISABLED = BUILDER
            .comment("If true, TmT will not display the Oculus compatibility warning pop-up when game launches.")
            .comment("禁用 Oculus 警告窗口，若为 true，在遊戲啓動時將不會因加載了 Oculus 彈出兼容性警告彈窗")
            .define("disable_oculus_warning", false);

    private static final ForgeConfigSpec.ConfigValue<Boolean> VANILLA_INJECT_DISABLED = BUILDER
            .comment("If true, TmT will not replace render mode of vanilla TiC tools, parts and worn armor")
            .comment("禁用原版注入，若为 true，TmT 将不会替换原版匠魂工具、部件和穿戴盔甲的渲染方式")
            .define("disable_vanilla_inject", false);

    private static final ForgeConfigSpec.ConfigValue<List<? extends String>> EXCLUDE_PAIRS = BUILDER
            .comment("List of <Part, Material> Pair to for exclusion, split by a '%'")
            .comment("'*' & 'modid:*' & 'modid:any/path/*' are supported as wildcards")
            .comment("But '*%*' is not supported, please consider set disable_vanilla_inject to true")
            .comment("在这里列出要排除的 <工具部件，工具材料> 对，用一个 '%' 隔开两者")
            .comment("支持 '*' & 'modid:*' & 'modid:any/path/*' 格式作为通配符")
            .comment("Worn armor uses texture-relative IDs, e.g. tconstruct:tinker_armor/plate/plating_armor%tconstruct:iron")
            .comment("穿戴盔甲使用相对 textures/ 的纹理 ID，例如 tconstruct:tinker_armor/plate/plating_armor%tconstruct:iron")
            .comment("注意不支持 '*%*'，但可以考虑将 disable_vanilla_inject 设为 true")
            .defineListAllowEmpty("exclude_pairs", List.of(
                    "tconstruct:item/tool/armor/slime/helmet_skull%*",
                    "tconstruct:item/tool/parts/large_plate%tconstruct:pig_iron",
                    "tconstruct:item/tool/broad_axe/binding%tconstruct:pig_iron",
                    "tconstruct:item/tool/broad_axe/large/binding%tconstruct:pig_iron",
                    "tconstruct:item/tool/cleaver/guard%tconstruct:pig_iron",
                    "tconstruct:item/tool/cleaver/large/guard%tconstruct:pig_iron",
                    "tconstruct:item/tool/dagger/crossguard%tconstruct:pig_iron",
                    "tconstruct:item/tool/excavator/binding%tconstruct:pig_iron",
                    "tconstruct:item/tool/excavator/large/binding%tconstruct:pig_iron",
                    "tconstruct:item/tool/hand_axe/binding%tconstruct:pig_iron",
                    "tconstruct:item/tool/kama/binding%tconstruct:pig_iron",
                    "tconstruct:item/tool/pickaxe/binding%tconstruct:pig_iron",
                    "tconstruct:item/tool/scythe/binding%tconstruct:pig_iron",
                    "tconstruct:item/tool/scythe/large/binding%tconstruct:pig_iron",
                    "tconstruct:item/tool/sledge_hammer/head%tconstruct:pig_iron",
                    "tconstruct:item/tool/sledge_hammer/large/head%tconstruct:pig_iron",
                    "tconstruct:item/tool/sword/guard%tconstruct:pig_iron"
            ), TmtConfig::validateExclude);

    static public final ForgeConfigSpec SPEC = BUILDER.build();


    private static boolean validateExclude(final Object obj) {
        return obj instanceof String;
    }

    // </editor-fold>


    // <editor-fold desc="Props">

    @Getter private static boolean vanillaInjectDisabled = false;
    @Getter private static boolean oculusWarningDisabled = false;

    private static void parseVanillaInject() {
        vanillaInjectDisabled = VANILLA_INJECT_DISABLED.get();
        oculusWarningDisabled = OCULUS_WARNING_DISABLED.get();
    }

    private static void parseExcludes() {
        var logger = LogUtils.getLogger();

        var parts = new TmtExcludes.LocationRule(new ArrayList<>(), new ArrayList<>());
        var materials = new TmtExcludes.LocationRule(new ArrayList<>(), new ArrayList<>());
        var byPartPrefixes = new HashMap<ResourceLocation, TmtExcludes.LocationRule>();
        var byPartExacts = new HashMap<ResourceLocation, TmtExcludes.LocationRule>();

        for (var pair : EXCLUDE_PAIRS.get()) {
            // Now I'm really missing pattern matching of C#, FUCK JVAV
            var pairSpl = pair.split("%");

            if (pairSpl.length != 2
                    || (pairSpl[0].split(":").length != 2 && !pairSpl[0].equals("*"))
                    || (pairSpl[1].split(":").length != 2 && !pairSpl[1].equals("*"))) {
                logger.error("exclude entry in incorrect format: {}!", pair);
                continue;
            }

            var part = pairSpl[0].trim();
            var mat = pairSpl[1].trim();
            if (part.equals("*") && mat.equals("*")) {
                logger.warn("zh_cn: 我说不支持'*%*'你二龙马？");
                logger.warn("en_us: I DO said that '*%*' is not supported.");
            } else if (part.equals("*")) {
                var rlp = checkResourceLocation(mat);
                if (rlp.first) materials.prefixes().add(rlp.second);
                else materials.exacts().add(rlp.second);
                logger.info("Add excluded material: '{}'{}", mat, rlp.first ? " as prefix" : "");
            } else if (mat.equals("*")) {
                var rlp = checkResourceLocation(part);
                if (rlp.first) parts.prefixes().add(rlp.second);
                else parts.exacts().add(rlp.second);
                logger.info("Add excluded part: '{}'{}", part, rlp.first ? " as prefix" : "");
            } else {
                var rlpPart = checkResourceLocation(part);
                var rlpMat = checkResourceLocation(mat);
                var map = rlpPart.first ? byPartPrefixes : byPartExacts;
                var rule = map.computeIfAbsent(rlpPart.second,
                        l -> new TmtExcludes.LocationRule(new ArrayList<>(), new ArrayList<>()));
                if (rlpMat.first) rule.prefixes().add(rlpMat.second);
                else rule.exacts().add(rlpMat.second);
                logger.info("Add excluded pair: <'{}'{}, '{}'{}>",
                        part, rlpPart.first ? " as prefix" : "",
                        mat, rlpMat.first ? " as prefix" : "");
            }
        }

        TmtExcludes.setExcludes(parts, materials, byPartPrefixes, byPartExacts);
    }

    private static Pair<Boolean, ResourceLocation> checkResourceLocation(String str) {
        var parts = str.split(":");
        var namespace = parts[0];
        var path = parts[1];

        var isPrefix = false;
        if (path.endsWith("*")) {
            isPrefix = true;
            path = path.substring(0, path.length() - 1);
        }
        return Pair.of(isPrefix, ResourceLocation.fromNamespaceAndPath(namespace, path));
    }

    // </editor-fold>


    @SubscribeEvent
    static void onLoad(final ModConfigEvent event) {
        parseExcludes();
        parseVanillaInject();
    }
}
