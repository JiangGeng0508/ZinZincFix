// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.chorefix.config;

import com.electronwill.nightconfig.core.Config;
import com.electronwill.nightconfig.core.io.ParsingException;
import com.electronwill.nightconfig.toml.TomlParser;
import java.io.IOException;
import java.io.StringReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;

public enum Patch {
    WORLD_PLAY_TIME("gameplay.worldPlayTime", "跨存档累计游玩时间"),
    CLEAR_CHAT("gameplay.clearChat", "清空聊天记录指令"),
    CREATE_FOOD_PLACEMENT("gameplay.createFoodPlacement", "Create: Food 建材放置修复"),
    HOSE_PULLEY_REVERSAL("gameplay.hosePulleyReversal", "修复 Pipes'n Physics 双软管滑轮反向泵送"),
    FLOWING_FLUIDS_NO_ENCLOSURE("gameplay.flowingFluidsNoEnclosure", "禁用 Flowing Fluids 水体封边"),
    DYNAMIC_WATERS_SOURCES("gameplay.dynamicWatersSources", "标记 Dynamic Waters 生成的水源"),
    CARRY_ON_PARKOUR("gameplay.carryOnParkour", "搬运实体或方块时禁用 ParCool 动作"),
    MULTI_MINE("gameplay.multiMine", "Multi Mine 方块续挖进度修复"),
    CC_MODERN_PICKAXE("gameplay.ccModernPickaxe", "CC: Modern 镐子挖掘等级修复"),
    SHARED_KITS("gameplay.sharedKits", "FTB Essentials 跨存档工具包"),
    TREE_LEAF_GROUPS("gameplay.treeLeafGroups", "Tree Physics 混合树冠物理分组"),
    FACTORY_PANEL_PICK("gameplay.factoryPanelPick", "Deployer 与 Fluid Logistics 仪表取物"),
    XAERO_MAP_DRAG("gameplay.xaeroMapDrag", "XaeroPlus 地图拖拽"),
    HYDRAULIC_PRESS("compatibility.hydraulicPress", "液压机加热配方 JEI / EMI 渲染修复"),
    VEIL_SODIUM("compatibility.veilSodium", "Veil 与 Sodium 水流渲染修复"),
    VOXY_REQUEST_BATCHES("compatibility.voxyRequestBatches", "Voxy 异常节点请求批次恢复"),
    OFFGRID_DELIGHT("compatibility.offgridDelight", "Offgrid 与 Hands-On Delight 交互及界面定位"),
    OFFGRID_TOUCH("compatibility.offgridTouch", "Offgrid 与 Touch'n Motion 附加层接触"),
    OFFGRID_FWA("compatibility.offgridFwa", "Offgrid 与 Fancy World Animations 附加层动画"),
    KUBEJS_CREATE("compatibility.kubejsCreate", "KubeJS Create 配方解析兼容"),
    POWERFUL_FLUIDS("compatibility.powerfulFluids", "PowerfulJS 注液器配方兼容"),
    POWERFUL_STOVE("compatibility.powerfulStove", "PowerfulJS 农夫乐事炉灶兼容"),
    FLOWING_HOSE_PULLEY("compatibility.flowingHosePulley", "Flowing Fluids 管口与软管滑轮兼容"),
    NORTHSTAR_ICE("compatibility.northstarIce", "Northstar 与 Spelunkery 冰块兼容"),
    PONDER_SCALE("compatibility.ponderScale", "Ponderer 思索场景缩放"),
    SIMULATED_PICKING("compatibility.simulatedPicking", "Create Simulated 思索坐标反算"),
    SODIUM_DYNAMIC_LIGHTS("compatibility.sodiumDynamicLights", "SodiumDynamicLights 资源重载注册"),
    GRAPPLING_MODELS("compatibility.grapplingModels", "Create Grappling Hooks 发射器模型"),
    CARTOGRAPHY_ICONS("compatibility.cartographyIcons", "Moonlight 制图台槽位图标"),
    REPLAY_RECOVERY("visuals.replayRecovery", "Replay 录制恢复提示"),
    REPLAY_PAUSE_BUTTONS("visuals.replayPauseButtons", "Replay 暂停菜单录制按钮"),
    REPLAY_GUI_LAYERS("visuals.replayGuiLayers", "Replay 回放菜单弹窗层级"),
    AFK_REPLAY("visuals.afkReplay", "Ji AFK Cinematic 回放输入保护"),
    REPLAY_WIND("visuals.replayWind", "EnhancedVisuals 回放风弹归属"),
    RAIN_SHELTER("visuals.rainShelter", "EnhancedVisuals 物理屋顶遮雨"),
    SEAMLESS_EXIT("visuals.seamlessExit", "Seamless 退出时的全景截图兼容"),
    PANORAMA_TARGET("visuals.panoramaTarget", "Last World Panorama 全景截图渲染目标"),
    IRIS_RAGDOLL("visuals.irisRagdoll", "Iris 光影下的遗体渲染"),
    GARNISHED_FACES("visuals.garnishedFaces", "Garnished 相邻树叶面剔除"),
    RAGDOLL_EMF("visuals.ragdollEmf", "Sable 遗体的 EMF 模型与 Fresh Animations 面部捕获"),
    RAGDOLL_PLACEHOLDER("visuals.ragdollPlaceholder", "隐藏遗体玻璃占位方块"),
    TIME_SCALE_EMF("visuals.timeScaleEmf", "TimeScaleLib 与 EMF 死亡闪退修复"),
    LEAD_BLOCK_ANIMATION("visuals.leadBlockAnimation", "FWA 铅制方块平滑动画"),
    LEAD_PUSH_HANDS("visuals.leadPushHands", "Oreganized 重复推门手部修复"),
    PUNCHY_PUSH("visuals.punchyPush", "Punchy 推门时隐藏手臂与物品"),
    PUNCHY_FISHING_LINE("visuals.punchyFishingLine", "Punchy 钓鱼时保持鱼线与鱼竿连接"),
    PUNCHY_FAST_RUN_HANDS("visuals.punchyFastRunHands", "ParCool 快跑时保留 Punchy 手部动画"),
    PARCOOL_GROUNDED_FAST_RUN("visuals.parCoolGroundedFastRun", "ParCool 快跑动画只在地面播放"),
    PARCOOL_FIRST_PERSON_HANDS("visuals.parCoolFirstPersonHands", "禁用 ParCool 第一人称手部动画"),
    PARCOOL_SIDE_ROLL_CAMERA("visuals.parCoolSideRollCamera", "ParCool 侧滚镜头跟随身体旋转"),
    PARCOOL_GROUND_POSES("visuals.parCoolGroundPoses", "修复 ParCool 滑铲与匍匐的肢体错位"),
    PIPE_FLUID_RENDERING("visuals.pipeFluidRendering", "修复玻璃管道内液体不可见"),
    LEAD_TOUCH_MOTION("visuals.leadTouchMotion", "Touch'n Motion 铅门与拉杆双手交互及姿态"),
    COASTER_SCAN("performance.coasterScan", "Simulated Coasters 船体扫描优化"),
    PIPE_GRAPH_CACHE("performance.pipeGraphCache", "Pipes'n Physics 活跃管网图缓存优化"),
    ALIVE_COMBAT("performance.aliveCombat", "AliveCombat 方法查询缓存"),
    FIREFLIES("performance.fireflies", "Subtle Effects 萤火虫检测优化"),
    BIOME_EFFECTS("performance.biomeEffects", "Subtle Effects 群系粒子检测优化"),
    LOADING_EVENTS("startup.loadingEvents", "加载失败时的游戏事件保护"),
    RESOURCE_RECOVERY("startup.resourceRecovery", "资源恢复失败时显示加载错误"),
    WAKES("startup.wakes", "Wakes 配置提前读取保护"),
    TACZ("startup.tacz", "TaCZ 配置提前读取保护"),
    APPLESKIN("startup.appleskin", "AppleSkin 配置提前读取保护"),
    COROUTIL("startup.coroutil", "CoroUtil 配置提前读取保护"),
    CURIOS("startup.curios", "Curios 配置提前读取保护"),
    FORGEENDERTECH("startup.forgeendertech", "ForgeEndertech 配置提前读取保护"),
    CARDBOARD("startup.cardboard", "CreateCardboardThings 配置提前读取保护"),
    PARTICULAR("startup.particular", "Particular 配置提前读取保护"),
    XAERO_DEPENDENCY("prelaunch.xaeroDependency", "同步 Xaero 小地图依赖覆盖"),
    SKIN_LOADER_GUARD("prelaunch.skinLoaderGuard", "CustomSkinLoader 启动错误保护");

    public static final String FILE = "zinzincfix-patches.toml";
    public final String path;
    public final String comment;

    Patch(String path, String comment) {
        this.path = path;
        this.comment = comment;
    }

    // Used before NeoForge constructs mods, and by the standalone launcher helper.
    public static EnumSet<Patch> readDisabled(Path config, Path defaults) {
        Path file = Files.notExists(config.resolve(FILE)) ? defaults.resolve(FILE) : config.resolve(FILE);
        var disabled = EnumSet.noneOf(Patch.class);
        if (Files.notExists(file)) return disabled;
        Config document;
        try {
            String text = Files.readString(file);
            document = new TomlParser().parse(new StringReader(text.startsWith("\ufeff") ? text.substring(1) : text));
        } catch (IOException | ParsingException failure) {
            System.err.println("ZinZincFix: using default patches, could not read " + file + ": " + failure);
            return disabled;
        }
        for (Patch patch : values()) {
            if (Boolean.FALSE.equals(document.get(patch.path))) disabled.add(patch);
        }
        return disabled;
    }
}
