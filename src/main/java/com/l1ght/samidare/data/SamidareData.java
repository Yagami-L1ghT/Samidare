package com.l1ght.samidare.data;

import com.l1ght.samidare.tabletop.Tabletop;

import com.l1ght.samidare.block.AeroAquariumBlock;
import com.l1ght.samidare.block.AeroBarBlock;
import com.l1ght.samidare.block.AeroChairBlock;
import com.l1ght.samidare.block.AeroJellyGlassBlock;
import com.l1ght.samidare.Samidare;
import com.l1ght.samidare.block.FanBlock;
import com.l1ght.samidare.block.DownpipeBlock;
import com.l1ght.samidare.block.ConnectedPanelBlock;
import com.l1ght.samidare.block.RoadSignBlock;
import com.l1ght.samidare.block.GuardrailBlock;
import com.l1ght.samidare.block.HousingGateBlock;
import com.l1ght.samidare.block.LiddedBinBlock;
import com.l1ght.samidare.block.MultiBlock;
import com.l1ght.samidare.block.Motorcycle;
import com.l1ght.samidare.block.NoticeBoardBlock;
import com.l1ght.samidare.block.OpenBinBlock;
import com.l1ght.samidare.block.ParasolBlock;
import com.l1ght.samidare.block.TramCarBlock;
import com.l1ght.samidare.block.BathtubBlock;
import com.l1ght.samidare.block.BusShelterBlock;
import com.l1ght.samidare.block.ResizedSignBlock;
import com.l1ght.samidare.block.LargeTelevisionBlock;
import com.google.gson.JsonObject;
import com.l1ght.samidare.block.DiningTableBlock;
import com.l1ght.samidare.block.UsableFurnitureBlock;
import com.l1ght.samidare.block.ManholeBlock;
import com.l1ght.samidare.block.PlanarMultiBlock;
import com.l1ght.samidare.block.Props;
import com.l1ght.samidare.block.RampRailBlock;
import com.l1ght.samidare.block.OffsetRailBlock;
import com.l1ght.samidare.block.RedRailBlock;
import com.l1ght.samidare.block.SeawallFenceBlock;
import com.l1ght.samidare.block.konbini.CounterBlock;
import com.l1ght.samidare.block.konbini.AutoDoorBlock;
import com.l1ght.samidare.block.konbini.FasciaBlock;
import com.l1ght.samidare.block.konbini.WindowBlock;
import com.l1ght.samidare.board.BoardBlock;
import com.l1ght.samidare.board.ClassroomBoardBlock;
import com.l1ght.samidare.block.Shape;
import com.l1ght.samidare.block.GardenPlantBlock;
import com.l1ght.samidare.block.GardenPlanterBlock;
import com.l1ght.samidare.block.GroundLitterBlock;
import com.l1ght.samidare.block.ParkAssemblyBlock;
import com.l1ght.samidare.registry.FloorMaterials;
import com.l1ght.samidare.registry.ExportedBlocks;
import com.l1ght.samidare.registry.GardenPlants;
import com.l1ght.samidare.registry.JoineryContent;
import com.l1ght.samidare.registry.ParkAssets;
import com.l1ght.samidare.registry.SamidareContent;
import com.l1ght.samidare.registry.ShrineContent;
import com.l1ght.samidare.registry.TramKit;
import com.l1ght.samidare.shrine.ShrineBoundaryBlock;
import com.l1ght.samidare.shrine.ShrineRitualBlock;
import com.l1ght.samidare.shrine.ShrineRoofBlock;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.IntFunction;
import net.minecraft.core.Direction;
import net.minecraft.data.PackOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.CachedOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.item.ItemDisplayContext;
import net.neoforged.neoforge.client.model.generators.BlockStateProvider;
import net.neoforged.neoforge.client.model.generators.ConfiguredModel;
import net.neoforged.neoforge.client.model.generators.ModelFile;
import net.neoforged.neoforge.client.model.generators.VariantBlockStateBuilder.PartialBlockstate;
import net.neoforged.neoforge.common.data.BlockTagsProvider;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import net.neoforged.neoforge.common.data.LanguageProvider;
import net.neoforged.neoforge.data.event.GatherDataEvent;

public final class SamidareData {
    private static void vendingLabels(int language, java.util.function.BiConsumer<String, String> add) {
        String[][] labels = {
            {"item.samidare.drink_mineral_water", "矿泉水", "ミネラルウォーター", "Mineral Water", "礦泉水"},
            {"item.samidare.drink_green_tea", "绿茶", "緑茶", "Green Tea", "綠茶"},
            {"item.samidare.drink_oolong_tea", "乌龙茶", "烏龍茶", "Oolong Tea", "烏龍茶"},
            {"item.samidare.drink_canned_coffee", "罐装咖啡", "缶コーヒー", "Canned Coffee", "罐裝咖啡"},
            {"item.samidare.drink_soda", "汽水", "ソーダ", "Soda", "汽水"},
            {"item.samidare.drink_sports_drink", "运动饮料", "スポーツドリンク", "Sports Drink", "運動飲料"},
            {"message.samidare.vending.price", "%s  ·  %s × 1", "%s  ·  %s × 1", "%s  ·  1 × %s", "%s  ·  %s × 1"},
            {"message.samidare.vending.blocked", "取货口被挡住了，没扣铜币。", "取り出し口がふさがっています。銅貨は使っていません。", "The dispenser is blocked. You kept your coin.", "取貨口被擋住了，沒扣銅幣。"},
            {"message.samidare.vending.unavailable", "这台贩卖机暂时不能用，没扣铜币。", "ただいま販売できません。銅貨は使っていません。", "This machine is unavailable. You kept your coin.", "這台販賣機暫時不能用，沒扣銅幣。"},
            {"tooltip.samidare.vending_buy", "手持赛钱铜币右键选货按钮，一枚换一份。请从下方取货。", "お賽銭の銅貨を持って商品ボタンを右クリック。1枚で1本。取り出し口は下です。", "Right-click a selection button with a Copper Offering Coin. Pick up your drink below.", "手持賽錢銅幣右鍵點選商品按鈕，一枚換一份。請從下方取貨。"},
        };
        for (var row : labels) add.accept(row[0], row[language + 1]);
    }

    private static void courtLabels(int language, java.util.function.BiConsumer<String, String> add) {
        String[][] labels = {
                {"line", "直线", "直線", "Line", "直線"},
                {"arc", "三点弧", "三点円弧", "3-point arc", "三點弧"},
                {"circle", "中圈", "円", "Circle", "中圈"},
                {"parallel", "平行复制", "平行複製", "Parallel", "平行複製"},
                {"erase", "擦除一笔", "一本消す", "Erase stroke", "擦除一筆"},
                {"preset", "逐格铺设", "ブロック配置", "Tile by tile", "逐格鋪設"},
                {"help.line", "右键点起点和终点。可斜着画，也可以走到远处再点下一处。", "右クリックで始点と終点を指定。斜めも可能です。", "Right-click the start and end. Walk between points for longer lines.", "右鍵點起點和終點。可斜著畫，也可以走到遠處再點下一處。"},
                {"help.arc", "依次点起点、弧线经过的位置和终点。三点共线时画成直线。", "始点、通過点、終点の順に指定。一直線に並ぶと直線になります。", "Pick start, a point on the arc, then end. Collinear points draw a line.", "依次點起點、弧線經過的位置和終點。三點共線時畫成直線。"},
                {"help.circle", "先点圆心，走到圆边再点一次。线宽不改变半径。", "中心を指定し、円周をもう一度クリック。", "Pick the centre, then a point on the rim to set the radius.", "先點圓心，走到圓邊再點一次。線寬不改變半徑。"},
                {"help.parallel", "右键原线，按原线宽度等距复制。圆弧和中圈半径随间距改变。", "元の線を右クリック。線幅を保ち等間隔に複製します。", "Right-click a stroke to offset it. Copies preserve its width and can be erased individually.", "右鍵原線，按原線寬度等距複製。圓弧和中圈半徑隨間距改變。"},
                {"help.erase", "瞄准橙色高亮的一笔，右键擦除。交叉处可以从旁边选线。", "オレンジ色の線を右クリックで消去。交点を避けて選択してください。", "Right-click the highlighted stroke. Aim away from intersections to select one line.", "瞄準橙色亮起的一筆，右鍵擦除。交叉處可以從旁邊選線。"},
                {"help.preset", "使用原来的白线方块。放下后空手右键切换直线和十字。", "従来の白線ブロック。設置後、素手で右クリックして直線と十字を切り替えます。", "Place the original tile. Right-click it with an empty hand to swap straight and cross.", "使用原來的白線方塊。放下後空手右鍵切換直線和十字。"},
                {"width", "线宽 %s/32", "線幅 %s/32", "Width %s/32", "線寬 %s/32"},
                {"tiles", "%s 格", "%s マス", "%s blocks", "%s 格"},
                {"snap", "吸附 %s 格", "スナップ %s", "Grid %s", "吸附 %s 格"},
                {"gap", "间距 %s 格", "間隔 %s", "Gap %s", "間距 %s 格"},
                {"copies", "复制 %s 条", "%s 本", "Copies %s", "複製 %s 條"},
                {"out", "方向  ＋  右侧 / 外圈", "方向 ＋ 右 / 外側", "Direction  +  Right / Outward", "方向  ＋  右側 / 外圈"},
                {"in", "方向  −  左侧 / 内圈", "方向 − 左 / 内側", "Direction  −  Left / Inward", "方向  −  左側 / 內圈"},
                {"undo", "撤回  Ctrl+Z", "元に戻す  Ctrl+Z", "Undo  Ctrl+Z", "復原  Ctrl+Z"},
                {"controls", "左键退回上一个点。Ctrl+Z 撤回。生存模式每笔消耗一份白线。", "左クリックで一点戻る。Ctrl+Z で取り消し。サバイバルでは一本につき白線を一つ消費。", "Left-click to go back a point. Ctrl+Z to undo. Survival uses one item per stroke.", "左鍵退回上一個點。Ctrl+Z 復原。生存模式每筆消耗一份白線。"},
                {"hint", "%s 划线手册   Shift+滚轮 换模式   Ctrl+Z 撤回", "%s 白線手帳   Shift+ホイール 切替   Ctrl+Z 戻す", "%s Field book   Shift+wheel Mode   Ctrl+Z Undo", "%s 劃線手冊   Shift+滾輪 換模式   Ctrl+Z 復原"},
                {"floors", "适用枫木运动地板、弹性地板、跑道与缓冲地垫", "体育館の床、陸上トラック、ゴムマットに対応", "For sports floors, running tracks and rubber mats", "適用楓木運動地板、彈性地板、跑道與緩衝地墊"},
                {"old", "放下后空手右键切换直线或十字", "設置後、素手で直線と十字を切替", "Empty hand to switch straight / cross", "放下後空手右鍵切換直線或十字"},
                {"repeat", "复制 %s 条  ·  间距 %s 格", "%s 本複製  ·  間隔 %s", "%s copies  ·  Offset %s", "複製 %s 條  ·  間距 %s 格"},
                {"point", "右键定点  %s / %s   吸附 %s 格", "右クリック %s / %s   スナップ %s", "Right-click %s / %s   Grid %s", "右鍵定點  %s / %s   吸附 %s 格"},
                {"floor", "请对准连续、等高的运动地面", "同じ高さの運動用床を指定してください", "Use a continuous, level sports surface", "請對準連續、等高的運動地面"},
                {"select", "瞄准已有的自由场线", "描いた線を選択してください", "Aim at an existing drawn stroke", "瞄準已有的自由場線"},
                {"size", "请调整点位、跨度或半径", "位置、長さ、半径を調整してください", "Adjust the points, span or radius", "請調整點位、跨度或半徑"},
                {"unloaded", "有区块尚未加载，整笔保留原状", "未読込のチャンクがあります。変更なし", "A chunk is not loaded. No changes made.", "有區塊尚未載入，整筆保留原狀"},
                {"denied", "当前无法在这里划线或擦除", "ここでは編集できません", "Cannot edit this area", "目前無法在這裡劃線或擦除"},
                {"limit", "这里的线条太密了", "この場所の線が多すぎます", "Too many markings in this area", "這裡的線條太密了"},
                {"expired", "请重新选择起点", "始点を選び直してください", "Pick the starting point again", "請重新選擇起點"},
                {"empty", "没有可撤回的笔画", "戻せる線がありません", "No strokes to undo", "沒有可復原的筆畫"},
                {"gone", "这条线已经移除了", "この線は既に消えています", "Stroke already removed", "這條線已經移除了"},
                {"cost", "白线不足，每笔消耗一份", "白線が足りません。一本につき一つ必要です", "One item required per stroke", "白線不足，每筆消耗一份"},
                {"duplicate", "这里已经有同一条线了", "同じ線があります", "This stroke already exists", "這裡已經有同一條線了"},
                {"painted", "已划线", "白線を引きました", "Stroke added", "已劃線"},
                {"erased", "已擦除一笔", "一本消しました", "Stroke erased", "已擦除一筆"},
                {"undone", "已撤回一笔", "一本戻しました", "Stroke undone", "已復原一筆"}
        };
        for (var row : labels) add.accept("court.samidare." + row[0], row[language + 1]);
    }

    private static void boardLabels(int language, java.util.function.BiConsumer<String, String> add) {
        String[][] labels = {
                {"draw", "画画", "手描き", "Draw", "畫畫"},
                {"write", "写字", "文字入力", "Write", "寫字"},
                {"undo", "撤回", "元に戻す", "Undo", "復原"},
                {"redo", "重做", "やり直す", "Redo", "重做"},
                {"clear", "清空画迹", "絵を消す", "Clear ink", "清空畫跡"},
                {"brush", "笔粗 %s", "太さ %s", "Brush %s", "筆粗 %s"},
                {"changed", "板面已改变，请重新打开后再编辑。", "板面が変更されました。開き直してください。", "Board changed. Reopen it to edit.", "板面已改變，請重新開啟後再編輯。"},
                {"menu", "菜单暖帘", "お品書きのれん", "Menu noren", "菜單暖簾"},
                {"nameL", "左幅 · 菜名或店招", "左・品名や屋号", "Left · Dish or sign", "左幅 · 菜名或店招"},
                {"nameR", "右幅 · 菜名或店招", "右・品名や屋号", "Right · Dish or sign", "右幅 · 菜名或店招"},
                {"priceL", "左幅 · 价格（可空）", "左・価格（任意）", "Left · Price (optional)", "左幅 · 價格（可空）"},
                {"priceR", "右幅 · 价格（可空）", "右・価格（任意）", "Right · Price (optional)", "右幅 · 價格（可空）"},
                {"left", "靠左", "左揃え", "Left", "靠左"},
                {"center", "居中", "中央", "Center", "置中"},
                {"right", "靠右", "右揃え", "Right", "靠右"},
                {"size", "字号 %s%%", "文字 %s%%", "Size %s%%", "字級 %s%%"},
                {"tracking", "字间距 %s", "字間 %s", "Tracking %s", "字距 %s"},
                {"leading", "行间距 %s", "行間 %s", "Leading %s", "行距 %s"},
                {"bold", "粗体", "太字", "Bold", "粗體"},
                {"italic", "斜体", "斜体", "Italic", "斜體"},
                {"underline", "下划线", "下線", "Underline", "底線"},
                {"font.game", "字体 · 跟随游戏", "書体・ゲーム標準", "Font · Game", "字體 · 跟隨遊戲"},
                {"font.sans", "字体 · 现代黑体", "書体・ゴシック", "Font · Gothic", "字體 · 現代黑體"},
                {"font.mincho", "字体 · 日式明朝", "書体・明朝", "Font · Mincho", "字體 · 日式明朝"},
                {"font.hand", "字体 · 手写", "書体・手書き", "Font · Handwritten", "字體 · 手寫"},
                {"font.dot", "字体 · 日式点阵", "書体・ドット", "Font · JPN Pixel", "字體 · 日式點陣"},
                {"font.tip", "点击切换展示字体，按住 Shift 反向切换。输入框始终跟随游戏。", "クリックで表示書体を変更。Shift＋クリックで逆順。入力欄は常にゲーム標準です。", "Click to change the display font. Shift-click goes back. The input field always uses your game font.", "點擊切換展示字體，按住 Shift 反向切換。輸入框始終跟隨遊戲。"},
                {"reset", "重置排版", "書式リセット", "Reset", "重設排版"},
                {"preview", "版面预览", "プレビュー", "Preview", "版面預覽"},
                {"rows", "%s 行", "%s 行", "Rows: %s", "%s 行"},
                {"vertical", "竖排 · %s 字高", "縦書き · %s 文字", "Vertical: %s", "直排 · %s 字高"},
                {"fit", "已缩放适配", "自動縮小", "Fitted", "已縮放適配"}
        };
        for (var row : labels) add.accept("screen.samidare.layout." + row[0], row[language + 1]);
    }

    private static void settings(int language, java.util.function.BiConsumer<String, String> add) {
        try (var reader = new java.io.InputStreamReader(java.util.Objects.requireNonNull(
                SamidareData.class.getResourceAsStream("/assets/samidare/settings.json")), java.nio.charset.StandardCharsets.UTF_8)) {
            var entries = com.google.gson.JsonParser.parseReader(reader).getAsJsonObject();
            entries.entrySet().forEach(e -> add.accept("settings.samidare." + e.getKey(), e.getValue().getAsJsonArray().get(language).getAsString()));
        } catch (java.io.IOException failure) {
            throw new IllegalStateException("Cannot read Samidare settings translations", failure);
        }
    }

    private static final String MOD_DESCRIPTION = "fml.menu.mods.info.description." + Samidare.MOD_ID;
    private static final String TRADITIONAL_DESCRIPTION = "五月雨是為創造模式打造的日本現代建築模組。"
            + "使用道路、軌道與靜態列車、便利商店、住宅、家具及城市設施搭建街區，還可編輯站名牌、招牌與電子看板。";
    private static final String[] WASTE_BINS = {
            "dumpster_green", "wastebasket_plastic_mesh", "trash_can_galvanized", "trash_can_stainless", "recycling_bin_bottles",
            "konbini_cup_recycler", "station_recycling_cabinet", "park_litter_bin", "school_paper_recycling_bin",
            "clinic_pedal_bin", "shop_wheelie_bin", "restroom_wall_bin"
    };
    private static final String[] WINDOW_CORNER_PARTS = {"glass", "mullion", "sill", "head"};
    private static final String[] RED_RAIL_FLAT = {"rail_red_straight", "rail_red_end_left", "rail_red_end_right"};
    private static final String[] RED_RAIL_OFFSET_MODELS = {
            "rail_red_straight", "rail_red_end_left", "rail_red_end_right",
            "rail_red_post", "rail_red_straight_join_e", "rail_red_straight_join_w",
            "rail_red_ramp", "rail_red_ramp_bottom", "rail_red_ramp_top",
            "rail_red_ramp_mirror", "rail_red_ramp_bottom_mirror", "rail_red_ramp_top_mirror",
            "rail_red_corner_outer", "rail_red_corner_inner"
    };

    public static void gather(GatherDataEvent event) {
        PackOutput output = event.getGenerator().getPackOutput();
        ExistingFileHelper existing = event.getExistingFileHelper();
        if (event.includeClient()) {
            event.addProvider(new Models(output, existing));
            event.addProvider(new DataProvider() {
                @Override
                public java.util.concurrent.CompletableFuture<?> run(CachedOutput cache) {
                    var reader = new ModelAdaptations(existing);
                    var models = output.createPathProvider(PackOutput.Target.RESOURCE_PACK, "models");
                    var tasks = new java.util.ArrayList<java.util.concurrent.CompletableFuture<?>>();
                    generateExportedModels(reader, models, cache, tasks);
                    for (String part : WINDOW_CORNER_PARTS) {
                        var source = ModelAdaptations.model("block/konbini/konbini_window_" + part);
                        var corner = ModelAdaptations.windowCorner(reader.load(source), part);
                        tasks.add(DataProvider.saveStable(cache, corner, models.json(source.withSuffix("_corner"))));
                    }
                    var door = ResourceLocation.fromNamespaceAndPath(Samidare.MOD_ID, "block/konbini/konbini_sliding_door_open");
                    var mirrored = ModelAdaptations.mirroredDoor(reader.load(door));
                    tasks.add(DataProvider.saveStable(cache, mirrored, models.json(door.withSuffix("_left"))));
                    var lamp = ResourceLocation.fromNamespaceAndPath(Samidare.MOD_ID, "block/street/street_light_head");
                    tasks.add(DataProvider.saveStable(cache, ModelAdaptations.streetLamp(reader.load(lamp)), models.json(lamp.withSuffix("_lit"))));
                    for (String name : RED_RAIL_OFFSET_MODELS) {
                        var source = ModelAdaptations.model("block/rail_red/" + name);
                        boolean join = name.startsWith("rail_red_straight_join_");
                        boolean corner = name.startsWith("rail_red_corner_");
                        for (Props.Offset offset : Props.Offset.values()) {
                            if (!join && offset == Props.Offset.LEFT || corner && offset == Props.Offset.RIGHT) continue;
                            var target = ModelAdaptations.model("block/rail_red/" + OffsetRailBlock.offsetModel(name, offset));
                            var model = join ? ModelAdaptations.redRailJoin(reader.load(
                                    ModelAdaptations.model("block/rail_red/rail_red_straight")), name.endsWith("_e")) : reader.load(source);
                            var shifted = ModelAdaptations.redRailOffset(model, (float) OffsetRailBlock.offset(offset), corner);
                            tasks.add(DataProvider.saveStable(cache, shifted, models.json(target)));
                        }
                    }
                    for (Props.Offset offset : Props.Offset.values()) {
                        var suffix = offset.getSerializedName();
                        var source = ModelAdaptations.model("block/structure/seawall_pipe_fence_straight_" + suffix);
                        var target = ModelAdaptations.model("block/structure/seawall_pipe_fence_single_" + suffix + "_post_only");
                        tasks.add(DataProvider.saveStable(cache, ModelAdaptations.withoutElements(reader.load(source),
                                name -> name.equals("pipe")), models.json(target)));
                    }
                    for (Props.Goods goods : Props.Goods.values()) {
                        var model = shelfItem(goods);
                        tasks.add(DataProvider.saveStable(cache, display(reader, reader.shelf(goods.getSerializedName()), .29f), models.json(model)));
                    }
                    var coolerItem = ResourceLocation.fromNamespaceAndPath(Samidare.MOD_ID, "item/konbini_cooler");
                    tasks.add(DataProvider.saveStable(cache, display(reader, reader.coolerItem(), .19f), models.json(coolerItem)));
                    for (String source : new String[]{"konbini_sliding_door", "konbini_sliding_door_open",
                            "konbini_swing_door_l_closed", "konbini_swing_door_l_open_in", "konbini_swing_door_l_open_out",
                            "konbini_swing_door_r_closed", "konbini_swing_door_r_open_in", "konbini_swing_door_r_open_out",
                            "konbini_cooler_single", "konbini_cooler_left", "konbini_cooler_middle", "konbini_cooler_right"}) {
                        var id = ModelAdaptations.model("block/konbini/" + source);
                        var model = reader.load(id);
                        if (source.startsWith("konbini_cooler_")) ModelAdaptations.coolerClosed(model);
                        addCells(tasks, cache, models, id, model, 1);
                        if (source.startsWith("konbini_cooler_")) {
                            addCells(tasks, cache, models, id.withSuffix("_open"), ModelAdaptations.coolerOpen(model), 1);
                        }
                    }
                    addCells(tasks, cache, models, door.withSuffix("_left"), mirrored, 1);
                    var autoDoor = ModelAdaptations.model("block/konbini/konbini_auto_door");
                    var autoSource = reader.load(autoDoor);
                    addCells(tasks, cache, models, autoDoor, autoSource, 1);
                    for (AutoDoorBlock.Pair pair : AutoDoorBlock.Pair.values()) {
                        var id = autoDoor.withSuffix(pair.suffix());
                        addCells(tasks, cache, models, id.withSuffix("_frame"),
                                ModelAdaptations.autoDoorPart(autoSource, pair.slide, true), 1);
                        addCells(tasks, cache, models, id.withSuffix("_leaf"),
                                ModelAdaptations.autoDoorPart(autoSource, pair.slide, false), 1);
                        if (pair != AutoDoorBlock.Pair.NEGATIVE)
                            addCells(tasks, cache, models, id.withSuffix("_open_left"),
                                    ModelAdaptations.autoDoorOpen(autoSource, 16, pair.slide), 1);
                        if (pair != AutoDoorBlock.Pair.POSITIVE)
                            addCells(tasks, cache, models, id.withSuffix("_open_right"),
                                    ModelAdaptations.autoDoorOpen(autoSource, -16, pair.slide), 1);
                    }
                    var postbox = ModelAdaptations.model("block/postbox/postbox_red_pillar");
                    addCells(tasks, cache, models, postbox, reader.load(postbox), 1);
                    for (String name : new String[]{"air_conditioner_outdoor", "air_conditioner_outdoor_active"}) {
                        var source = ModelAdaptations.model("block/appliance/" + name);
                        tasks.add(DataProvider.saveStable(cache, ModelAdaptations.moveVertically(reader.load(source), FanBlock.Outdoor.PLINTH_MODEL_Y),
                                models.json(source.withSuffix(FanBlock.Outdoor.PLINTH_MODEL_SUFFIX))));
                    }
                    for (String name : new String[]{"konbini_fascia", "konbini_fascia_logo"}) {
                        var source = ModelAdaptations.model("block/konbini/" + name);
                        JsonObject fascia = reader.load(source);
                        for (boolean up : new boolean[]{false, true}) {
                            for (boolean down : new boolean[]{false, true}) {
                                tasks.add(DataProvider.saveStable(cache, ModelAdaptations.fascia(fascia.deepCopy(), up, down),
                                        models.json(source.withSuffix(FasciaBlock.modelSuffix(up, down)))));
                            }
                        }
                    }
                    for (var asset : ExportedBlocks.ALL) {
                        String id = asset.id(), family = asset.family();
                        if (!RoadSignBlock.handles(id, family)) continue;
                        var source = ModelAdaptations.model("block/" + family + "/" + id);
                        JsonObject sign = reader.load(source);
                        for (var mount : RoadSignBlock.Mount.values()) {
                            String variant = RoadSignBlock.modelName(id, mount);
                            if (variant.equals(id)) continue;
                            String shaft = switch (mount) {
                                case SIGNAL_POLE -> "samidare:block/road/road_signal_pole";
                                case STREET_POLE -> "samidare:block/street/street_light_pole";
                                default -> null;
                            };
                            var model = ModelAdaptations.roadSign(sign.deepCopy(), RoadSignBlock.translation(id, mount),
                                    id.equals("road_sign_no_parking_mount"), shaft);
                            tasks.add(DataProvider.saveStable(cache, model, models.json(source.withPath("block/" + family + "/" + variant))));
                        }
                    }
                    for (String name : WASTE_BINS) {
                        var bin = (MultiBlock) block(name);
                        if (bin.w == 1 && bin.h == 1) continue;
                        var source = ModelAdaptations.model("block/street/" + name);
                        if (name.equals("station_recycling_cabinet")) {
                            var item = ModelAdaptations.modelItem(java.util.List.of(reader.load(source)),
                                    java.util.List.of(new float[]{16, 0, 0}), 1f / 3);
                            tasks.add(DataProvider.saveStable(cache, display(reader, item, .15f),
                                    models.json(ModelAdaptations.model("item/" + name))));
                        }
                        var suffixes = bin instanceof LiddedBinBlock
                                ? java.util.Arrays.stream(LiddedBinBlock.Lid.values()).map(LiddedBinBlock.Lid::modelSuffix).toList()
                                : java.util.List.of("", "_filled");
                        for (String suffix : suffixes) {
                            var id = source.withSuffix(suffix);
                            var model = reader.load(id);
                            if (name.equals("station_recycling_cabinet")) ModelAdaptations.stationCabinetCells(model);
                            addCells(tasks, cache, models, id, model, bin.w, bin.h);
                        }
                    }
                    var refuse = reader.load(ModelAdaptations.model("block/street/garbage_station_contents"));
                    for (String name : new String[]{"garbage_station", "garbage_station_open"}) {
                        var station = ModelAdaptations.model("block/home/" + name);
                        var shell = ModelAdaptations.withoutElements(reader.load(station), element ->
                                element.startsWith("refuse_sack") || element.startsWith("sloped_sack_gather") || element.startsWith("tied_neck"));
                        if (name.endsWith("_open")) {
                            tasks.add(DataProvider.saveStable(cache, shell.deepCopy(), models.json(station.withSuffix("_empty"))));
                        }
                        shell.getAsJsonObject("children").add("refuse", refuse.deepCopy());
                        tasks.add(DataProvider.saveStable(cache, shell, models.json(station.withSuffix("_filled"))));
                    }
                    var guardrail = ModelAdaptations.model("block/street/street_guardrail");
                    for (int index = 0; index < 3; index++) {
                        for (int depth = 0; depth < 3; depth++) {
                            var side = guardrail.withSuffix("_side_" + index + depth);
                            tasks.add(DataProvider.saveStable(cache, ModelAdaptations.guardrailSide(reader.load(side)),
                                    models.json(side.withSuffix("_closed"))));
                        }
                    }
                    for (String name : new String[]{"vending_drink_1x2", "vending_coffee_1x2", "vending_drink_2x2", "vending_snack_2x2"}) {
                        for (Props.Paint paint : Props.Paint.values()) {
                            String source = name + "_" + paint.getSerializedName();
                            var id = ModelAdaptations.model("block/vending/" + source);
                            addCells(tasks, cache, models, id, reader.vending(source), name.endsWith("_2x2") ? 2 : 1);
                        }
                    }
                    return java.util.concurrent.CompletableFuture.allOf(tasks.toArray(java.util.concurrent.CompletableFuture[]::new));
                }

                @Override
                public String getName() { return "Samidare runtime model adaptations"; }
            });
            String[] locales = {"zh_cn", "ja_jp", "en_us"};
            for (int index = 0; index < locales.length; index++) {
                int language = index;
                event.addProvider(new LanguageProvider(output, Samidare.MOD_ID, locales[index]) {
                    @Override
                    protected void addTranslations() {
                        for (String[] material : FloorMaterials.ALL) {
                            for (int shape = 0; shape < FloorMaterials.SHAPES.length; shape++) {
                                add(block(material[0] + FloorMaterials.SHAPES[shape]),
                                        material[language + 1] + FloorMaterials.SHAPE_NAMES[language][shape]);
                            }
                        }
                        for (String[] entry : NAMES) {
                            if (entry[0].startsWith("tab/")) add("itemGroup.samidare." + entry[0].substring(4), entry[language + 1]);
                            else if (entry[0].contains(".")) add(entry[0], entry[language + 1]);
                            else add(block(entry[0]), entry[language + 1]);
                        }
                        for (String[] door : TramKit.DOOR_NAMES) add(block(door[0]), door[language + 1]);
                        for (String[] door : com.l1ght.samidare.registry.ShinkansenKit.DOOR_NAMES) add(block(door[0]), door[language + 1]);
                        for (String[] console : com.l1ght.samidare.registry.ShinkansenKit.CONSOLE_NAMES) add(block(console[0]), console[language + 1]);
                        for (var asset : ExportedBlocks.ALL) {
                            String name = switch (language) {
                                case 0 -> asset.zh();
                                case 1 -> asset.ja();
                                default -> asset.en();
                            };
                            add(block(asset.id()), withBackingName(asset.id(), name, language));
                        }
                        for (var tree : com.l1ght.samidare.registry.GardenTrees.ALL) {
                            add(block(tree.id()), switch (language) {
                                case 0 -> tree.zh();
                                case 1 -> tree.ja();
                                default -> tree.en();
                            });
                        }
                        for (var plant : GardenPlants.ALL) {
                            add(block(plant.id()), switch (language) {
                                case 0 -> plant.zh();
                                case 1 -> plant.ja();
                                default -> plant.en();
                            });
                        }
                        for (var fitting : ParkAssets.FITTINGS) add(block(fitting.id()), fitting.name().localized(language));
                        for (var assembly : ParkAssets.ASSEMBLIES) add(block(assembly.id()), assembly.name().localized(language));
                        com.l1ght.samidare.registry.ParkEntrance.translations(language, this::add);
                        com.l1ght.samidare.terminal.Terminals.translations(language, this::add);
                        com.l1ght.samidare.music.MusicPlayers.translations(language, this::add);
                        Tabletop.translations(language, this::add);
                        com.l1ght.samidare.school.SchoolCatalog.translations(language, this::add);
                        com.l1ght.samidare.home.HomeCatalog.translations(language, this::add);
                        com.l1ght.samidare.home.DistrictCatalog.translations(language, this::add);
                        settings(language, this::add);
                        boardLabels(language, this::add);
                        courtLabels(language, this::add);
                        vendingLabels(language, this::add);
                        for (var fixture : ShrineContent.FIXTURES) {
                            add(block(fixture.id()), withBackingName(fixture.id(), fixture.name().localized(language), language));
                        }
                        ShrineContent.TEXT.forEach((key, text) -> add(key, text.localized(language)));
                        JoineryContent.translations(language, this::add);
                        com.l1ght.samidare.city.CityFixtureText.addTranslations(language, this::add);
                        com.l1ght.samidare.urban.UrbanParts.translations(language, this::add);
                        com.l1ght.samidare.urban.StreetKit.translations(language, this::add);
                        com.l1ght.samidare.urban.StreetTooltips.addTranslations(language, this::add);
                        for (var material : GroundLitterBlock.Material.values()) {
                            add(block(material.id()), switch (language) {
                                case 0 -> material.zh;
                                case 1 -> material.ja;
                                default -> material.en;
                            });
                        }
                    }
                });
            }
            for (String locale : new String[]{"zh_tw", "zh_hk"}) {
                event.addProvider(new LanguageProvider(output, Samidare.MOD_ID, locale) {
                    @Override
                    protected void addTranslations() {
                        add(MOD_DESCRIPTION, TRADITIONAL_DESCRIPTION);
                        add("block.samidare.ae86_trueno", "AE86");
                        add("block.samidare.mamachari", "日式家用自行車");
                        add("block.samidare.school_city_cycle", "通學自行車");
                        add("block.samidare.assist_city_cycle", "電動輔助自行車");
                        add("block.samidare.family_assist_cycle", "親子電動自行車");
                        add("block.samidare.retro_scooter", locale.equals("zh_hk") ? "復古綿羊仔" : "復古速克達");
                        add("block.samidare.electric_scooter", locale.equals("zh_hk") ? "電動小綿羊" : "小型電動速克達");
                        add("block.samidare.underbone_motorcycle", locale.equals("zh_hk") ? "彎樑電單車" : "彎樑機車");
                        add("block.samidare.postal_motorcycle", locale.equals("zh_hk") ? "郵政配送電單車" : "郵政配送機車");
                        add("block.samidare.fujiwara_tofu_fascia", "商鋪燈箱");
                        add("block.samidare.sign_road_no_entry", "道路標誌·立入禁止");
                        add("block.samidare.sign_road_stop", "道路標誌·止まれ");
                        com.l1ght.samidare.music.MusicPlayers.translations(3, this::add);
                        Tabletop.translations(3, this::add);
                        com.l1ght.samidare.school.SchoolCatalog.translations(3, this::add);
                        com.l1ght.samidare.home.HomeCatalog.translations(3, this::add);
                        com.l1ght.samidare.home.DistrictCatalog.translations(3, this::add);
                        settings(3, this::add);
                        boardLabels(3, this::add);
                        courtLabels(3, this::add);
                        vendingLabels(3, this::add);
                        add("block.samidare.restaurant_noren_menu_indigo", "靛藍菜單暖簾");
                        add("block.samidare.restaurant_noren_menu_white", "米白菜單暖簾");
                        JoineryContent.translations(3, this::add);
                        add("block.samidare.station_platform_wall", "半高月台固定柵");
                        add("tooltip.samidare.platform_wall_join", "可橫向連接同款牆段及半高月台門的外端。固定牆段不會開門。");
                        add("tooltip.samidare.city.gate_fit", "點擊固定牆或月台門的端面，可沿原邊線向外續放兩格。");
                        add("tooltip.samidare.curtain_wall_stack", "並排或疊高會自動接合。疊高後只在最下方留裙板，最上方留頂框。");
                        add("tooltip.samidare.corridor_rail_join", "從兩側向外續放會沿原邊線接合，只在整排兩端收邊。");
                        add("tooltip.samidare.park_access_handrail", "點擊坡道左右緣或平台邊緣放置。坡頂扶手可接直段或轉角；潛行空手右鍵取下坡道上的扶手。");
                        add("tooltip.samidare.city.hoop", "對準立柱落腳處擺放，籃圈下方的地面可放其他方塊。");
                        add("tooltip.samidare.shrine.perimeter_stack", "用同款向上疊高，石腳留在底層，瓦留在頂層。");
                        add("tooltip.samidare.shrine.perimeter_post_join", "在圍牆端頭旁放置，收頭柱會自動接上牆。");
                    }
                });
            }
        }
        if (event.includeServer()) event.addProvider(new BlockTagsProvider(output, event.getLookupProvider(), Samidare.MOD_ID, existing) {
            @Override
            protected void addTags(net.minecraft.core.HolderLookup.Provider lookup) {
                SamidareContent.BLOCKS_BY_ID.forEach((id, holder) -> {
                    if (Tabletop.TABLES.contains(id) || Tabletop.MOUNTS.contains(id)) tag(Tabletop.SUPPORTS).add(holder.getKey());
                    if (Tabletop.PROPS.contains(id)) tag(Tabletop.PLACEABLES).add(holder.getKey());
                    var tool = mineTag(id);
                    if (tool != null) tag(tool).add(holder.getKey());
                    if (holder.get() instanceof WallBlock) tag(BlockTags.WALLS).add(holder.getKey());
                    if (holder.get() instanceof net.minecraft.world.level.block.DoorBlock) tag(BlockTags.DOORS).add(holder.getKey());
                });
            }
        });
        if (event.includeServer()) event.addProvider(new net.minecraft.data.loot.LootTableProvider(output, java.util.Set.of(),
                java.util.List.of(new net.minecraft.data.loot.LootTableProvider.SubProviderEntry(BlockLoot::new,
                        net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.BLOCK)), event.getLookupProvider()));
    }

    private static final java.util.Set<String> AXE = java.util.Set.of("konbini_shelf", "konbini_counter",
            "park_bench_straight", "park_bench_end_left", "park_bench_end_right", "park_table", "dining_chair", "dining_table",
            "sofa", "sofa_leather", "genkan_step", "genkan_shoe_cabinet", "kitchen_base_cabinet", "restaurant_bar_counter",
            "restaurant_booth", "restaurant_menu_board", "restaurant_menu_board_stand", "storage_cabinet", "bed", "bed_double",
            "school_student_desk", "school_student_desk_storage", "school_student_chair", "school_student_desk_stack",
            "school_student_desk_storage_stack", "school_student_chair_stack", "koban_reception_counter", "koban_notice_board");

    private static net.minecraft.tags.TagKey<Block> mineTag(String id) {
        var home = com.l1ght.samidare.home.HomeCatalog.ALL.get(id);
        if (home == null && id.startsWith("district_")) {
            var entry = com.l1ght.samidare.home.DistrictCatalog.ALL.get(id);
            if (entry != null) home = entry.spec();
        }
        if (home != null) return switch (home.material()) {
            case "wood" -> BlockTags.MINEABLE_WITH_AXE;
            case "cloth" -> null;
            default -> BlockTags.MINEABLE_WITH_PICKAXE;
        };
        var school = com.l1ght.samidare.school.SchoolCatalog.ALL.get(id);
        if (school != null) return switch (school.material()) {
            case WOOD -> BlockTags.MINEABLE_WITH_AXE;
            case CLOTH, GLASS -> null;
            default -> BlockTags.MINEABLE_WITH_PICKAXE;
        };
        if (JoineryContent.ALL.stream().anyMatch(spec -> spec.id().equals(id))) return BlockTags.MINEABLE_WITH_AXE;
        String base = id.replaceFirst("_(slab|stairs|wall|plate|column|coping|skirting|end)$", "");
        if (id.startsWith("shrine_")) {
            for (var fixture : ShrineContent.FIXTURES) {
                if (fixture.id().equals(id)) return fixture.material().usesAxe() ? BlockTags.MINEABLE_WITH_AXE : BlockTags.MINEABLE_WITH_PICKAXE;
            }
        }
        if (Tabletop.FAMILIES.containsKey(id) && !Tabletop.FAMILIES.get(id).kind().equals("mount_only")) return Tabletop.TABLES.contains(id) ? BlockTags.MINEABLE_WITH_AXE : null;
        if (id.startsWith("ground_litter_")) return null;
        if (id.startsWith("garden_tree_") && !id.equals("garden_tree_pit_open") || id.startsWith("garden_edging_sleeper_")
                || id.startsWith("torii_") && !id.contains("_stone_")) return BlockTags.MINEABLE_WITH_AXE;
        if (FloorMaterials.wood(base) || AXE.contains(id) || id.endsWith("_wood") || id.startsWith("blackboard_") || id.startsWith("classroom_blackboard"))
            return BlockTags.MINEABLE_WITH_AXE;
        if (base.startsWith("gravel_") || base.startsWith("pebble_")) return BlockTags.MINEABLE_WITH_SHOVEL;
        if (id.startsWith("tatami_floor")) return BlockTags.MINEABLE_WITH_HOE;
        if (id.startsWith("restaurant_noren") || id.startsWith("residential_noren")) return null;
        return BlockTags.MINEABLE_WITH_PICKAXE;
    }

    private static final class BlockLoot extends net.minecraft.data.loot.BlockLootSubProvider {
        BlockLoot(net.minecraft.core.HolderLookup.Provider lookup) {
            super(java.util.Set.of(), net.minecraft.world.flag.FeatureFlags.REGISTRY.allFlags(), lookup);
        }

        @Override
        protected void generate() {
            for (var holder : SamidareContent.BLOCKS_BY_ID.values()) {
                Block block = holder.get();
                if (streetLoot(block)) continue;
                if (block instanceof SlabBlock) add(block, createSlabItemTable(block));
                else if (block instanceof net.minecraft.world.level.block.DoorBlock) add(block, createDoorTable(block));
                else if (block instanceof com.l1ght.samidare.block.RailBogeyBlock
                        && holder.getId().getPath().endsWith("_static")) {
                    String id = holder.getId().getPath().replace("_static", "");
                    dropOther(block, SamidareContent.ITEMS_BY_ID.get(id).get());
                } else dropSelf(block);
            }
        }

        @Override
        protected Iterable<Block> getKnownBlocks() {
            return SamidareContent.BLOCKS_BY_ID.values().stream().<Block>map(holder -> holder.get())
                    .filter(block -> !streetLoot(block)).toList();
        }

        private static boolean streetLoot(Block block) {
            return block instanceof com.l1ght.samidare.urban.UrbanBlock
                    || block instanceof com.l1ght.samidare.block.ParkRampBlock
                    || block instanceof com.l1ght.samidare.block.ParkAccessRailBlock
                    || block instanceof com.l1ght.samidare.block.ParkShrubPlanterBlock
                    || com.l1ght.samidare.registry.ParkEntrance.STEPS.equals(
                            net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block).getPath())
                    || com.l1ght.samidare.urban.StreetKit.blocks().containsKey(
                            net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block).getPath());
        }
    }

    private static Block block(String id) {
        return SamidareContent.BLOCKS_BY_ID.get(id).get();
    }

    private static ResourceLocation shelfItem(Props.Goods goods) {
        return ModelAdaptations.model("item/konbini_shelf_" + goods.getSerializedName());
    }

    private static void addCells(java.util.List<java.util.concurrent.CompletableFuture<?>> tasks, CachedOutput cache,
            PackOutput.PathProvider models, ResourceLocation id, com.google.gson.JsonObject model, int width) {
        addCells(tasks, cache, models, id, model, width, 2);
    }

    private static void addCells(java.util.List<java.util.concurrent.CompletableFuture<?>> tasks, CachedOutput cache,
            PackOutput.PathProvider models, ResourceLocation id, com.google.gson.JsonObject model, int width, int height) {
        for (int col = 0; col < width; col++) {
            for (int row = 0; row < height; row++) {
                tasks.add(DataProvider.saveStable(cache, ModelAdaptations.cell(model, col, row, width),
                        models.json(id.withSuffix(cellSuffix(col, row)))));
            }
        }
    }

    private static String cellSuffix(int col, int row) {
        return "_cell_" + col + "_" + row;
    }

    private static void generateExportedModels(ModelAdaptations art, PackOutput.PathProvider models, CachedOutput cache,
            java.util.List<java.util.concurrent.CompletableFuture<?>> tasks) {
        var coping = ModelAdaptations.model("block/fence/retaining_wall_coping");
        tasks.add(DataProvider.saveStable(cache, ModelAdaptations.lowSlopeCoping(art.load(coping)), models.json(coping.withSuffix("_supported"))));
        var inner = ModelAdaptations.model("block/home/genkan_step_inner");
        tasks.add(DataProvider.saveStable(cache, ModelAdaptations.visibleElements(art.load(inner)), models.json(inner.withSuffix("_supported"))));
        var gate = ModelAdaptations.model("block/fence/green_mesh_gate");
        tasks.add(DataProvider.saveStable(cache, ModelAdaptations.mesh(art.load(gate.withSuffix("_swing"))),
                models.json(gate.withSuffix("_open"))));
        for (int mask = 1; mask < 16; mask++) {
            var table = ModelAdaptations.model("block/furniture/dining_table_single");
            tasks.add(DataProvider.saveStable(cache, ModelAdaptations.diningTable(art.load(table), mask),
                    models.json(ModelAdaptations.model("block/furniture/dining_table_join_" + mask))));
        }
        for (String id : new String[]{"green_mesh_fence", "green_mesh_side", "green_mesh_gate", "green_mesh_tall_item",
                "green_mesh_tall_gate_item", "green_mesh_double_gate_item", "ball_net_item", "ball_net_single_side", "ball_net_single_item", "ball_net_gate_item", "ball_net_double_gate_item"}) {
            var source = ModelAdaptations.model("block/fence/" + id);
            tasks.add(DataProvider.saveStable(cache, ModelAdaptations.mesh(art.load(source)), models.json(source.withSuffix("_cutout"))));
        }
        for (var asset : ExportedBlocks.ALL) {
            if (!ApplianceModels.includes(asset.id())) generateAssetFixes(art, models, cache, tasks, asset);
        }
        for (String phase : java.util.List.of("", "_open")) {
            for (int row = 0; row < 2; row++) {
                var source = ModelAdaptations.model("block/home/elevator_door" + phase + "_r" + row);
                var model = art.load(source);
                tasks.add(DataProvider.saveStable(cache, model, models.json(source.withPath("block/home/elevator_cabin" + phase + "_r" + row))));
                var portal = ModelAdaptations.withoutElements(model.deepCopy(), name -> name.startsWith("car_")
                        || name.equals("back_cabin") || name.startsWith("rear_grab_") || name.equals("cabin_grab_rail")
                        || name.startsWith("control_panel") || name.startsWith("cabin_control")
                        || name.startsWith("ceiling_light") || name.equals("return_duct"));
                tasks.add(DataProvider.saveStable(cache, portal, models.json(source.withSuffix("_portal"))));
            }
        }
        for (var asset : ExportedBlocks.ALL) {
            if (ApplianceModels.includes(asset.id())) {
                if (builtItem(asset)) {
                    var item = display(art, ApplianceModels.item(art, asset), .24f);
                    tasks.add(DataProvider.saveStable(cache, item, models.json(ModelAdaptations.model("item/" + asset.id()))));
                }
                continue;
            }
            if (asset.style() == ExportedBlocks.Style.POWERED) {
                var source = ModelAdaptations.model("block/" + asset.family() + "/" + asset.model() + "_lit");
                if (asset.model().endsWith("_backlit")) {
                    var base = ModelAdaptations.model("block/" + asset.family() + "/" + asset.model());
                    tasks.add(DataProvider.saveStable(cache, ModelAdaptations.backlit(art.load(base),
                            art.load(base.withSuffix("_glow"))), models.json(source.withSuffix("_emissive"))));
                    continue;
                }
                var lit = art.load(source);
                if (asset.id().startsWith("lightbox_")) {
                    var base = art.load(ModelAdaptations.model("block/" + asset.family() + "/" + asset.model()));
                    tasks.add(DataProvider.saveStable(cache, ModelAdaptations.lightbox(base, lit),
                            models.json(source.withSuffix("_emissive"))));
                    continue;
                }
                if (asset.id().equals("air_conditioner_wall")) {
                    ModelAdaptations.exposedFaces(lit, asset.model());
                    var off = ModelAdaptations.model("block/" + asset.family() + "/" + asset.model());
                    tasks.add(DataProvider.saveStable(cache, ModelAdaptations.exposedFaces(art.load(off), asset.model()),
                            models.json(off.withSuffix("_faces"))));
                }
                tasks.add(DataProvider.saveStable(cache, ModelAdaptations.streetLamp(lit),
                        models.json(source.withSuffix("_emissive"))));
            }
            if (!builtItem(asset) || art.hasModel(ModelAdaptations.model("item/" + asset.id()))) continue;
            var pieces = new java.util.ArrayList<com.google.gson.JsonObject>();
            var offsets = new java.util.ArrayList<float[]>();
            String base = "block/" + asset.family() + "/";
            if (asset.style() == ExportedBlocks.Style.PARASOL) {
                for (String part : java.util.List.of("base", "pole", "canopy_closed")) {
                    offsets.add(new float[]{0, 16 * pieces.size(), 0});
                    pieces.add(art.load(ModelAdaptations.model(base + asset.model() + "_" + part)));
                }
            } else if (BusShelterBlock.moduleColumn(asset.id()) >= 0) {
                int column = BusShelterBlock.moduleColumn(asset.id());
                for (int row = 0; row < 3; row++) {
                    var source = art.load(ModelAdaptations.model(base + "bus_stop_shelter_c" + column + "_r" + (row == 2 ? 1 : 0)));
                    var piece = ModelAdaptations.shelterBay(source, column, row);
                    tasks.add(DataProvider.saveStable(cache, piece, models.json(ModelAdaptations.model(base + asset.id() + "_r" + row))));
                    pieces.add(piece);
                    offsets.add(new float[]{0, 16 * row, 0});
                }
            } else if (asset.id().equals("bus_stop_shelter")) {
                for (int row = 0; row < 3; row++) {
                    for (int col = 0; col < 3; col++) {
                        var source = art.load(ModelAdaptations.model(base + "bus_stop_shelter_c" + col + "_r" + (row == 2 ? 1 : 0)));
                        pieces.add(ModelAdaptations.shelter(source, col, row));
                        offsets.add(new float[]{16 * col, 16 * row, 0});
                    }
                }
            } else if (asset.id().equals("street_notice_board") || asset.id().equals("bus_stop_sign")
                    || asset.id().equals("tram_station_name_sign_hanging") || largeTelevision(asset.id())) {
                var scaled = enlargedModel(art, asset, false);
                for (int row = 0; row < asset.height(); row++) {
                    for (int col = 0; col < asset.width(); col++) {
                        var piece = switch (asset.id()) {
                            case "bus_stop_sign" -> {
                                var source = art.load(ModelAdaptations.model(base + asset.id() + "_r" + (row == 2 ? 1 : 0)));
                                yield row == 1 ? ModelAdaptations.busStopPole(source) : source;
                            }
                            case "tram_station_name_sign_hanging" -> ModelAdaptations.hangingStationSign(
                                    art.load(ModelAdaptations.model(base + "tram_station_name_sign_c" + col + "_r" + row)), col, row);
                            default -> ModelAdaptations.positiveCell(scaled, col, row);
                        };
                        String name = ExportedBlocks.columnModel(asset, col, row);
                        if (asset.id().equals("street_notice_board") || asset.id().equals("bus_stop_sign")) name += "_large";
                        tasks.add(DataProvider.saveStable(cache, piece, models.json(ModelAdaptations.model(base + name))));
                        pieces.add(piece);
                        offsets.add(new float[]{16 * col, 16 * row, 0});
                    }
                }
                if (largeTelevision(asset.id())) {
                    var lit = enlargedModel(art, asset, true);
                    for (int row = 0; row < asset.height(); row++) {
                        for (int col = 0; col < asset.width(); col++) {
                            String name = ExportedBlocks.columnModel(asset, col, row) + "_lit_emissive";
                            tasks.add(DataProvider.saveStable(cache, ModelAdaptations.positiveCell(lit, col, row),
                                    models.json(ModelAdaptations.model(base + name))));
                        }
                    }
                }
            } else if (asset.style() == ExportedBlocks.Style.TRAM) {
                for (int s = 0; s < TramCarBlock.LENGTH; s++)
                    for (int row = 0; row < TramCarBlock.HEIGHT; row++)
                        for (int col = 0; col < TramCarBlock.WIDTH; col++) {
                            pieces.add(art.load(ModelAdaptations.model(base + asset.id() + "_c" + col + "_r" + row + "_z" + s)));
                            offsets.add(new float[]{16 * col, 16 * row, 16 * s});
                        }
            } else if (asset.style() == ExportedBlocks.Style.REVOLVE) {
                for (int z = 0; z < 3; z++)
                    for (int row = 0; row < 3; row++)
                        for (int col = 0; col < 3; col++) {
                            pieces.add(art.load(ModelAdaptations.model(base + asset.id() + "_c" + col + "_z" + z + (col == 1 && z == 1 ? "_s0" : "") + "_r" + row)));
                            offsets.add(new float[]{16 * col, 16 * row, 16 * z});
                        }
            } else if (asset.style() == ExportedBlocks.Style.PLANAR) {
                for (var cell : ExportedBlocks.footprint(asset)) {
                    String name = ExportedBlocks.planarModel(asset, cell.x(), cell.z());
                    var source = art.load(ModelAdaptations.model(base + name));
                    pieces.add(asset.id().equals("bathtub") ? ModelAdaptations.bathtub(source, name, true) : source);
                    offsets.add(new float[]{16 * cell.x(), 0, 16 * cell.z()});
                }
            } else {
                for (int row = 0; row < asset.height(); row++) {
                    for (int col = 0; col < asset.width(); col++) {
                        String name = ExportedBlocks.columnModel(asset, col, row);
                        String itemPart = asset.id().equals("elevator_cabin") ? "elevator_door_r" + row : name;
                        var source = art.load(ModelAdaptations.model(base + itemPart));
                        pieces.add(deskWithGroove(name) ? ModelAdaptations.deskNoFlicker(source)
                                : patchedFaces(name) ? ModelAdaptations.exposedFaces(source, name) : source);
                        offsets.add(new float[]{16 * col, 16 * row, 0});
                    }
                }
            }
            float scale = asset.style() == ExportedBlocks.Style.TRAM ? 1f / TramCarBlock.LENGTH
                    : 1f / Math.max(asset.width(), asset.height());
            var item = display(art, ModelAdaptations.modelItem(pieces, offsets, scale), .26f);
            tasks.add(DataProvider.saveStable(cache, item, models.json(ModelAdaptations.model("item/" + asset.id()))));
        }
    }

    private static boolean largeTelevision(String id) {
        return id.equals("television_3x2") || id.equals("television_wall_3x2");
    }

    private static JsonObject enlargedModel(ModelAdaptations art, ExportedBlocks.Asset asset, boolean lit) {
        String base = "block/" + asset.family() + "/";
        if (largeTelevision(asset.id())) {
            String original = asset.id().substring(0, asset.id().length() - "_3x2".length());
            // This master is drawn in half-scale XY. Isotropic expansion keeps the
            // panel, mount and native 84 by 32 picture registered across all six cells.
            var source = art.load(ModelAdaptations.model(base + original + "_wide" + (lit ? "_lit" : "")));
            return ModelAdaptations.scaledModel(lit ? ModelAdaptations.streetLamp(source) : source, 0, 0, 2, 2, 1);
        }
        if (!asset.id().equals("street_notice_board")) return null;
        var combined = art.load(ModelAdaptations.model(base + "street_notice_board_c0_r0"));
        var elements = new com.google.gson.JsonArray();
        for (int row = 0; row < 2; row++) {
            for (int col = 0; col < 2; col++) {
                var piece = art.load(ModelAdaptations.model(base + "street_notice_board_c" + col + "_r" + row));
                if (row == 0) ModelAdaptations.joinNoticeBar(piece, col);
                elements.addAll(ModelAdaptations.scaledModel(piece, col, row, 1.5f, 1.5f, 1.5f).getAsJsonArray("elements"));
            }
        }
        combined.add("elements", elements);
        return combined;
    }

    private static boolean deskWithGroove(String model) {
        return switch (model) {
            case "school_student_desk", "school_student_desk_storage",
                    "school_student_desk_stack_r0", "school_student_desk_storage_stack_r0" -> true;
            default -> false;
        };
    }

    private static boolean patchedFaces(String name) {
        return name.startsWith("kitchen_base_cabinet") || name.equals("kitchen_sink") || name.equals("kitchen_stove")
                || name.startsWith("bathroom_vanity") || name.startsWith("genkan_shoe_cabinet") || name.equals("washing_machine")
                || name.startsWith("sofa_") || name.startsWith("restaurant_bar_counter_") || name.startsWith("restaurant_booth_");
    }

    private static void generateAssetFixes(ModelAdaptations art, PackOutput.PathProvider models, CachedOutput cache,
            java.util.List<java.util.concurrent.CompletableFuture<?>> tasks, ExportedBlocks.Asset asset) {
        String id = asset.id(), base = "block/" + asset.family() + "/";
        var accessory = com.l1ght.samidare.block.MountedFittingBlock.Kind.forId(id);
        if (accessory != null) {
            var source = ModelAdaptations.model(base + id);
            var mounted = ModelAdaptations.mountedFitting(art.load(source), accessory.height, accessory.depth);
            tasks.add(DataProvider.saveStable(cache, mounted, models.json(source.withSuffix("_mounted"))));
        }
        if (id.equals("street_notice_board")) {
            for (int col = 0; col < 2; col++) {
                var source = ModelAdaptations.model(base + ExportedBlocks.columnModel(asset, col, 0));
                tasks.add(DataProvider.saveStable(cache, ModelAdaptations.joinNoticeBar(art.load(source), col),
                        models.json(source.withSuffix("_joined_bar"))));
            }
        }
        if (id.contains("_noren")) {
            var source = ModelAdaptations.model(base + asset.model());
            for (Props.Hang hang : new Props.Hang[]{Props.Hang.OUTER, Props.Hang.WALL}) {
                tasks.add(DataProvider.saveStable(cache, ModelAdaptations.guardrailSingle(art.load(source),
                        (float) com.l1ght.samidare.block.NorenBlock.dz(asset.boxes()[0], hang)),
                        models.json(source.withSuffix("_hang_" + hang.getSerializedName()))));
            }
        }
        if (id.startsWith("school_student_desk")) {
            String name = asset.height() == 1 ? id : ExportedBlocks.columnModel(asset, 0, 0);
            var source = ModelAdaptations.model(base + name);
            tasks.add(DataProvider.saveStable(cache, ModelAdaptations.deskNoFlicker(art.load(source)),
                    models.json(source.withSuffix("_smooth_top"))));
        }
        if (id.equals("bus_stop_shelter")) {
            for (int col = 0; col < 3; col++) {
                for (int row = 0; row < 3; row++) {
                    var source = ModelAdaptations.model(base + id + "_c" + col + "_r" + (row == 2 ? 1 : 0));
                    var output = ModelAdaptations.model(base + id + "_c" + col + "_r" + row + "_tall");
                    tasks.add(DataProvider.saveStable(cache, ModelAdaptations.shelter(art.load(source), col, row), models.json(output)));
                }
            }
        }
        if (id.equals("bathtub")) {
            for (int col = 0; col < 2; col++) {
                String name = id + "_c" + col;
                var source = ModelAdaptations.model(base + name);
                var model = art.load(source);
                tasks.add(DataProvider.saveStable(cache, ModelAdaptations.bathtub(model, name, true), models.json(source.withSuffix("_faces"))));
                tasks.add(DataProvider.saveStable(cache, ModelAdaptations.bathtub(model, name, false),
                        models.json(source.withSuffix("_empty"))));
            }
        }
        if (asset.style() == ExportedBlocks.Style.LINE && asset.family().startsWith("rail/")) {
            for (String form : java.util.List.of("end", "end_e", "end_w", "straight")) {
                var source = ModelAdaptations.model(base + asset.model() + "_" + form);
                for (Props.Offset offset : java.util.List.of(Props.Offset.LEFT, Props.Offset.RIGHT)) {
                    tasks.add(DataProvider.saveStable(cache, ModelAdaptations.panelPost(art.load(source), 0,
                            com.l1ght.samidare.block.RailLineBlock.shift(offset)), models.json(source.withSuffix("_" + offset.getSerializedName()))));
                }
            }
            if (com.l1ght.samidare.block.RailLineBlock.hasSinglePost(id)) {
                var source = ModelAdaptations.model(base + asset.model() + "_end");
                for (Props.Offset offset : Props.Offset.values()) {
                    var post = ModelAdaptations.withoutElements(art.load(source), name -> !name.startsWith("post_"));
                    var shifted = ModelAdaptations.panelPost(post, 0, com.l1ght.samidare.block.RailLineBlock.shift(offset));
                    tasks.add(DataProvider.saveStable(cache, shifted,
                            models.json(ModelAdaptations.model(base + asset.model() + "_post_only_" + offset.getSerializedName()))));
                }
            }
        }
        if (asset.style() == ExportedBlocks.Style.PANE && com.l1ght.samidare.block.ConnectedPanelBlock.shiftable(id, asset.family())) {
            for (int row = 0; row < asset.height(); row++) {
                String suffix = asset.height() == 1 ? "" : "_r" + row;
                var side = ModelAdaptations.model(base + id + "_side" + suffix);
                var post = ModelAdaptations.model(base + id + "_post" + suffix);
                for (int a = 0; a < 3; a++) {
                    for (int b = 0; b < 3; b++) {
                        float da = (float) ((a - 1) * GuardrailBlock.STEP), db = (float) ((b - 1) * GuardrailBlock.STEP);
                        tasks.add(DataProvider.saveStable(cache, ModelAdaptations.panelSide(art.load(side), da, db),
                                models.json(side.withSuffix("_s" + a + b))));
                        tasks.add(DataProvider.saveStable(cache, ModelAdaptations.panelPost(art.load(post), da, db),
                                models.json(post.withSuffix("_p" + a + b))));
                    }
                }
            }
        }
        if (id.equals("green_mesh_tall") || id.equals("ball_net")) {
            for (int row = 0; row < asset.height(); row++) {
                var source = ModelAdaptations.model(base + id + "_side_r" + row);
                tasks.add(DataProvider.saveStable(cache, ModelAdaptations.mesh(art.load(source)), models.json(source.withSuffix("_cutout"))));
            }
        }
        if (id.equals("green_mesh_tall_gate") || id.equals("green_mesh_double_gate") || id.equals("ball_net_gate") || id.equals("ball_net_double_gate")) {
            for (int row = 0; row < 2; row++) {
                for (int col = 0; col < asset.width(); col++) {
                    for (String phase : java.util.List.of("", "_open")) {
                        var source = ModelAdaptations.model(base + id + phase + (asset.width() == 2 ? "_c" + col : "") + "_r" + row);
                        tasks.add(DataProvider.saveStable(cache, ModelAdaptations.mesh(art.load(source)), models.json(source.withSuffix("_cutout"))));
                    }
                }
            }
        }
        if (patchedFaces(id + "_single") && (asset.style() == ExportedBlocks.Style.LINE || asset.style() == ExportedBlocks.Style.CORNER)) {
            for (String state : asset.style() == ExportedBlocks.Style.CORNER
                    ? java.util.List.of("single", "left", "right", "middle", "inner", "outer")
                    : java.util.List.of("single", "left", "right", "middle")) {
                String name = id + "_" + state;
                var source = ModelAdaptations.model(base + name);
                tasks.add(DataProvider.saveStable(cache, ModelAdaptations.exposedFaces(art.load(source), name),
                        models.json(source.withSuffix("_faces"))));
            }
        }
        String control = UsableFurnitureBlock.control(id);
        if (control != null) {
            for (int row = 0; row < asset.height(); row++) {
                String name = asset.height() == 1 ? id : ExportedBlocks.columnModel(asset, 0, row);
                var source = ModelAdaptations.model(base + name);
                var off = art.load(source);
                if (patchedFaces(name)) {
                    ModelAdaptations.exposedFaces(off, name);
                    tasks.add(DataProvider.saveStable(cache, off, models.json(source.withSuffix("_faces"))));
                }
                boolean rotor = id.equals("fan_desk") || id.equals("air_conditioner_outdoor");
                var on = rotor ? ModelAdaptations.withoutElements(off.deepCopy(), "blade"::equals)
                        : ModelAdaptations.applianceOn(off.deepCopy(), control, id);
                tasks.add(DataProvider.saveStable(cache, on, models.json(source.withSuffix("_active"))));
                if (rotor) tasks.add(DataProvider.saveStable(cache,
                        ModelAdaptations.withoutElements(off.deepCopy(), part -> !part.equals("blade")),
                        models.json(source.withSuffix("_rotor"))));
                if (id.equals("washing_machine") || id.equals("toilet")) {
                    var open = ModelAdaptations.applianceOpen(off.deepCopy(), id);
                    tasks.add(DataProvider.saveStable(cache, open, models.json(source.withSuffix("_open"))));
                }
            }
        }
    }

    private static boolean builtItem(ExportedBlocks.Asset asset) {
        return asset.style() == ExportedBlocks.Style.PLANAR || asset.style() == ExportedBlocks.Style.ROWS
                || asset.style() == ExportedBlocks.Style.GRID || asset.style() == ExportedBlocks.Style.PARASOL
                || asset.style() == ExportedBlocks.Style.TRAM || asset.style() == ExportedBlocks.Style.REVOLVE || hingedDoor(asset.id())
                || asset.style() == ExportedBlocks.Style.GATE && (asset.family().equals("door") || asset.family().equals("home")
                || asset.family().startsWith("rail/"));
    }

    private static final java.util.Set<String> UNHINGED = java.util.Set.of("door_sliding", "door_roller_shutter",
            "door_senbon_koshi", "door_double", "door_double_glass", "door_sliding_automatic");

    private static boolean hingedDoor(String id) {
        return id.equals("restaurant_service_door") || id.equals("residential_entry_door")
                || id.startsWith("door_") && !UNHINGED.contains(id);
    }

    private static com.google.gson.JsonObject display(ModelAdaptations art, com.google.gson.JsonObject model, float handScale) {
        var gui = art.fit(model, 12, 159);
        var display = new com.google.gson.JsonObject();
        display.add("gui", transform(12, 159, gui.x(), gui.y(), gui.scale()));
        for (var context : HANDS) display.add(context.getSerializedName(), transform(0, 159, 0, 1, handScale));
        model.add("display", display);
        if (!model.has("parent")) model.addProperty("parent", "minecraft:block/block");
        return model;
    }

    private static com.google.gson.JsonObject transform(float pitch, float yaw, float x, float y, float scale) {
        var transform = new com.google.gson.JsonObject();
        transform.add("rotation", vector(pitch, yaw, 0));
        transform.add("translation", vector(x, y, 0));
        transform.add("scale", vector(scale, scale, scale));
        return transform;
    }

    private static com.google.gson.JsonArray vector(float x, float y, float z) {
        var result = new com.google.gson.JsonArray();
        result.add(x);
        result.add(y);
        result.add(z);
        return result;
    }

    private static final ItemDisplayContext[] HANDS = {ItemDisplayContext.FIRST_PERSON_RIGHT_HAND,
            ItemDisplayContext.FIRST_PERSON_LEFT_HAND, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND,
            ItemDisplayContext.THIRD_PERSON_LEFT_HAND};

    private static final class Models extends BlockStateProvider {
        private final ModelAdaptations art;

        private Models(PackOutput output, ExistingFileHelper existing) {
            super(output, Samidare.MOD_ID, existing);
            art = new ModelAdaptations(existing);
        }

        @Override
        protected void registerStatesAndModels() {
            for (String[] mat : FloorMaterials.ALL) floor(mat[0]);
            for (var asset : ExportedBlocks.ALL) exported(asset);
            for (var tree : com.l1ght.samidare.registry.GardenTrees.ALL) {
                var block = (com.l1ght.samidare.block.GardenTreeBlock) block(tree.id());
                getVariantBuilder(block).forAllStates(state ->
                        configured(existing("landscape", block.model(state)), 0, Shape.rotY(state.getValue(HorizontalDirectionalBlock.FACING))));
                frontItem(tree.id(), existing("landscape", tree.id() + "_item"));
            }
            for (var plant : GardenPlants.ALL) gardenPlant(plant);
            parkFittings();
            shrine();
            joinery();
            heiseiFuturism();
            for (var door : SamidareContent.TRAM_DOORS) {
                String id = door.getId().getPath(), key = id.substring(id.startsWith("tram_kit_") ? 9 : 11, id.length() - 5);
                doorBlockWithRenderType((net.minecraft.world.level.block.DoorBlock) door.get(), "tram/" + id,
                        modLoc("block/tram/kit/" + key + "_door_bottom"), modLoc("block/tram/kit/" + key + "_door_top"), "cutout");
                itemModels().getBuilder(id).parent(new ModelFile.UncheckedModelFile("item/generated")).texture("layer0", modLoc("block/tram/kit/" + key + "_door_item"));
            }
            var shelfItem = itemModels().getBuilder("konbini_shelf")
                    .parent(new ModelFile.UncheckedModelFile(shelfItem(Props.Goods.DRINKS)));
            for (Props.Goods goods : Props.Goods.values()) {
                if (goods == Props.Goods.DRINKS) continue;
                shelfItem.override().predicate(SamidareContent.SHELF_GOODS, goods.ordinal())
                        .model(new ModelFile.UncheckedModelFile(shelfItem(goods))).end();
            }
            var shelf = getMultipartBuilder(block("konbini_shelf"));
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                for (Props.Conn shape : Props.CONN4.getPossibleValues()) {
                    shelf.part().modelFile(existing("konbini", "konbini_shelf_" + shape.getSerializedName()))
                            .rotationY(Shape.rotY(facing)).addModel().condition(HorizontalDirectionalBlock.FACING, facing)
                            .condition(Props.CONN4, shape).end();
                }
                for (Props.Goods goods : Props.Goods.values()) {
                    shelf.part().modelFile(existing("konbini", "konbini_shelf_goods_" + goods.getSerializedName()))
                            .rotationY(Shape.rotY(facing)).addModel().condition(HorizontalDirectionalBlock.FACING, facing)
                            .condition(Props.GOODS, goods).end();
                }
            }
            var screen = getMultipartBuilder(block("shibuya_screen"));
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                int rotation = Shape.rotY(facing);
                screen.part().modelFile(existing("sign/screen", "shibuya_screen_panel_core")).rotationY(rotation).addModel()
                        .condition(HorizontalDirectionalBlock.FACING, facing).end();
                Object[][] edges = {{"up", com.l1ght.samidare.screen.ScreenBlock.UP}, {"down", com.l1ght.samidare.screen.ScreenBlock.DOWN},
                        {"cw", com.l1ght.samidare.screen.ScreenBlock.CW}, {"ccw", com.l1ght.samidare.screen.ScreenBlock.CCW}};
                for (Object[] edge : edges) {
                    screen.part().modelFile(existing("sign/screen", "shibuya_screen_panel_edge_" + edge[0])).rotationY(rotation).addModel()
                            .condition(HorizontalDirectionalBlock.FACING, facing).condition((net.minecraft.world.level.block.state.properties.BooleanProperty) edge[1], false).end();
                }
                for (int vertical = 0; vertical < 2; vertical++) {
                    for (int side = 2; side < 4; side++) {
                        String model = "shibuya_screen_panel_corner_" + edges[vertical][0] + "_" + edges[side][0];
                        for (boolean[] open : new boolean[][]{{false, false}, {false, true}, {true, false}}) {
                            screen.part().modelFile(existing("sign/screen", model)).rotationY(rotation).addModel()
                                    .condition(HorizontalDirectionalBlock.FACING, facing)
                                    .condition((net.minecraft.world.level.block.state.properties.BooleanProperty) edges[vertical][1], open[0])
                                    .condition((net.minecraft.world.level.block.state.properties.BooleanProperty) edges[side][1], open[1]).end();
                        }
                    }
                }
            }
            frontItem("shibuya_screen", existing("sign/screen", "shibuya_screen_panel_core"));
            appliance("konbini_cooler", "konbini", null,
                    state -> cellModel(state, "konbini_cooler_" + state.getValue(Props.CONN4).getSerializedName()
                            + (state.getValue(BlockStateProperties.OPEN) ? "_open" : ""), 1));
            getVariantBuilder(block("konbini_counter")).forAllStates(state -> {
                Props.Conn shape = state.getValue(Props.CONN6);
                if (shape.flip()) {
                    shape = shape.outer() ? Props.Conn.OUTER : Props.Conn.INNER;
                }
                return configured(existing("konbini", "konbini_counter_" + shape.getSerializedName()),
                        0, Shape.rotY(CounterBlock.modelFacing(state)));
            });
            frontItem("konbini_counter", existing("konbini", "konbini_counter_single"));
            for (String id : new String[]{"konbini_auto_door", "konbini_sliding_door", "konbini_swing_door"}) {
                String item = id.endsWith("swing_door") ? id + "_l_closed" : id;
                appliance(id, "konbini", item, state -> {
                    String source = id;
                    if (id.equals("konbini_auto_door")) {
                        String pair = state.getValue(AutoDoorBlock.PAIR).suffix();
                        if (state.getValue(AutoDoorBlock.MOVING)) source += pair + "_frame";
                        else if (state.getValue(BlockStateProperties.OPEN)) {
                            source += pair + (AutoDoorBlock.slideDirection(state) > 0 ? "_open_left" : "_open_right");
                        }
                    }
                    if (id.endsWith("swing_door")) source = id + "_" + (state.getValue(BlockStateProperties.DOOR_HINGE)
                            == net.minecraft.world.level.block.state.properties.DoorHingeSide.LEFT ? "l_" : "r_")
                            + state.getValue(Props.SWING).getSerializedName();
                    if (id.endsWith("sliding_door") && state.getValue(BlockStateProperties.OPEN))
                        source = id + "_open" + (state.getValue(BlockStateProperties.DOOR_HINGE) == DoorHingeSide.LEFT ? "_left" : "");
                    return cellModel(state, source, 1);
                });
            }
            var window = getMultipartBuilder(block("konbini_window"));
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                for (String part : new String[]{"glass", "mullion", "mullion_right", "sill", "head"}) {
                    var builder = window.part().modelFile(existing("konbini", "konbini_window_" + part))
                            .rotationY(Shape.rotY(facing)).addModel().condition(HorizontalDirectionalBlock.FACING, facing)
                            .condition(WindowBlock.CORNER, WindowBlock.Corner.STRAIGHT);
                    if (part.equals("sill")) builder.condition(Props.SILL, true);
                    if (part.equals("head")) builder.condition(Props.HEAD, true);
                    if (part.equals("mullion_right")) builder.condition(Props.RIGHT, true);
                    builder.end();
                }
                for (WindowBlock.Corner corner : WindowBlock.Corner.values()) {
                    if (corner == WindowBlock.Corner.STRAIGHT) continue;
                    for (String part : WINDOW_CORNER_PARTS) {
                        var model = new ModelFile.UncheckedModelFile(modLoc("block/konbini/konbini_window_" + part + "_corner"));
                        var builder = window.part().modelFile(model).rotationY(corner.rotation(facing)).addModel()
                                .condition(HorizontalDirectionalBlock.FACING, facing).condition(WindowBlock.CORNER, corner);
                        if (part.equals("sill")) builder.condition(Props.SILL, true);
                        if (part.equals("head")) builder.condition(Props.HEAD, true);
                        builder.end();
                    }
                }
            }
            frontItem("konbini_window", existing("konbini", "konbini_window_glass"));
            for (String id : new String[]{"konbini_fascia", "konbini_fascia_logo"})
                appliance(id, "konbini", id, state -> id + FasciaBlock.modelSuffix(state.getValue(Props.UP), state.getValue(Props.DOWN)));
            for (String id : new String[]{"konbini_register", "konbini_hot_case", "konbini_oden"})
                appliance(id, "konbini", id, state -> id);
            for (String id : new String[]{"vending_drink_1x2", "vending_coffee_1x2", "vending_drink_2x2", "vending_snack_2x2"})
                appliance(id, "vending", id + "_red", state -> cellModel(state, id + "_" + state.getValue(Props.COLOR).getSerializedName(),
                        id.endsWith("_2x2") ? 2 : 1));
            for (String id : RED_RAIL_FLAT) {
                RedRailBlock railBlock = (RedRailBlock) block(id);
                getVariantBuilder(railBlock).forAllStates(state -> configured(redRailModel(railBlock.modelName(state)),
                        0, railBlock.modelRotation(state)));
                frontItem(id, existing("rail_red", id));
            }
            String ramp = "rail_red_ramp";
            getVariantBuilder(block(ramp)).forAllStates(state -> configured(redRailModel(
                    OffsetRailBlock.offsetModel(RampRailBlock.modelName(state), state.getValue(Props.OFFSET))),
                    0, Shape.rotY(state.getValue(HorizontalDirectionalBlock.FACING))));
            frontItem(ramp, existing("rail_red", ramp));
            var rail = getMultipartBuilder(block("street_guardrail"));
            for (int nx = 0; nx < 3; nx++) {
                for (int nz = 0; nz < 3; nz++) {
                    var post = existing("street", "street_guardrail_post_" + nx + nz);
                    rail.part().modelFile(post).addModel()
                            .condition(GuardrailBlock.NX, nx).condition(GuardrailBlock.NZ, nz).condition(GuardrailBlock.POST, true).end();
                    applyMask(rail.part().modelFile(post).addModel(), 0)
                            .condition(GuardrailBlock.NX, nx).condition(GuardrailBlock.NZ, nz).condition(GuardrailBlock.POST, false).end();
                    int[][] arms = {{nx, nz, 0}, {nz, 2 - nx, 90}, {2 - nx, 2 - nz, 180}, {2 - nz, nx, 270}};
                    Direction[] sides = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
                    for (int a = 0; a < 4; a++) {
                        var side = modLoc("block/street/street_guardrail_side_" + arms[a][0] + arms[a][1] + "_closed");
                        rail.part().modelFile(new ModelFile.UncheckedModelFile(side))
                                .rotationY(arms[a][2]).addModel().condition(GuardrailBlock.NX, nx).condition(GuardrailBlock.NZ, nz)
                                .condition(GuardrailBlock.ARMS.get(sides[a]), true).end();
                    }
                }
            }
            frontItem("street_guardrail", existing("street", "street_guardrail"));
            for (String id : new String[]{"street_light_base", "street_light_pole"})
                appliance(id, "street", id, state -> id);
            wasteBins();
            appliance("street_light_head", "street", "street_light_head", state -> "street_light_head_lit");
            simpleBlock(SamidareContent.STREET_LAMP_LIGHT.get(), models().getExistingFile(modLoc("block/empty")));
            appliance("postbox_red_pillar", "postbox", "postbox_red_pillar", state -> cellModel(state, "postbox_red_pillar", 1));
            appliance("postbox_red_small", "postbox", "postbox_red_small", state -> "postbox_red_small");
            for (String id : new String[]{"paving_asphalt", "paving_tactile_warning"}) {
                ModelFile paving = existing("paving", id);
                simpleBlock(block(id), paving);
                frontItem(id, paving);
            }
            for (String id : new String[]{"paving_kerb", "paving_tactile_guide", "paving_kerb_ramp"}) appliance(id, "paving", id, state -> id);
            drains();
            appliance("shop_signboard", "board", "shop_signboard", state -> state.getValue(BoardBlock.BACKGROUND) ? "shop_signboard" : null);
            for (String id : new String[]{"blackboard_wall_panel", "whiteboard_wall_panel"}) appliance(id, "board", id, state -> id);
            for (String id : new String[]{"blackboard_standing", "whiteboard_standing"})
                appliance(id, "board", id + "_item", state -> id + "_c" + ((MultiBlock) state.getBlock()).colOf(state) + "_r" + MultiBlock.rowOf(state));
        }

        private void drains() {
            String folder = "paving";
            var storm = getMultipartBuilder(block("storm_drain_inlet"));
            var core = existing(folder, "storm_drain_core");
            storm.part().modelFile(core).addModel().condition(BlockStateProperties.NORTH, true).end();
            storm.part().modelFile(core).addModel().condition(BlockStateProperties.NORTH, false).condition(BlockStateProperties.SOUTH, true).end();
            storm.part().modelFile(core).rotationY(90).addModel().condition(BlockStateProperties.NORTH, false)
                    .condition(BlockStateProperties.SOUTH, false).condition(BlockStateProperties.EAST, true).end();
            storm.part().modelFile(core).rotationY(90).addModel().condition(BlockStateProperties.NORTH, false)
                    .condition(BlockStateProperties.SOUTH, false).condition(BlockStateProperties.EAST, false).condition(BlockStateProperties.WEST, true).end();
            storm.part().modelFile(core).addModel().condition(BlockStateProperties.NORTH, false).condition(BlockStateProperties.SOUTH, false)
                    .condition(BlockStateProperties.EAST, false).condition(BlockStateProperties.WEST, false).end();
            var manhole = getMultipartBuilder(block("manhole_cover"));
            manhole.part().modelFile(existing(folder, "manhole_corners_top")).addModel().condition(ManholeBlock.TOP, true).end();
            manhole.part().modelFile(existing(folder, "manhole_corners")).addModel().condition(ManholeBlock.TOP, false).end();
            manhole.part().modelFile(existing(folder, "manhole_collar")).addModel().condition(ManholeBlock.TOP, true).end();
            manhole.part().modelFile(existing(folder, "manhole_ladder_top")).addModel().condition(ManholeBlock.TOP, true).end();
            manhole.part().modelFile(existing(folder, "manhole_ladder")).addModel().condition(ManholeBlock.TOP, false).end();
            manhole.part().modelFile(existing(folder, "manhole_floor")).addModel().condition(ManholeBlock.BOTTOM, true).end();
            for (boolean open : new boolean[]{false, true}) {
                manhole.part().modelFile(existing(folder, open ? "manhole_lid_open" : "manhole_lid")).addModel()
                        .condition(ManholeBlock.TOP, true).condition(ManholeBlock.OPEN, open).end();
            }
            for (Direction direction : Direction.Plane.HORIZONTAL) {
                var side = ManholeBlock.SIDES.get(direction);
                int rotation = Shape.rotY(direction);
                storm.part().modelFile(existing(folder, "storm_drain_wall")).rotationY(rotation).addModel().condition(side, false).end();
                storm.part().modelFile(existing(folder, "storm_drain_open")).rotationY(rotation).addModel().condition(side, true).end();
                for (boolean top : new boolean[]{false, true}) {
                    for (boolean pipe : new boolean[]{false, true}) {
                        String name = "manhole_wall" + (top ? "_top" : "") + (pipe ? "_pipe" : "");
                        manhole.part().modelFile(existing(folder, name)).rotationY(rotation).addModel()
                                .condition(ManholeBlock.TOP, top).condition(side, pipe).end();
                    }
                }
            }
            frontItem("storm_drain_inlet", existing(folder, "storm_drain_inlet"));
            frontItem("manhole_cover", existing(folder, "manhole_cover"));
        }

        private static final int[] GROWTH_WEIGHTS = GardenPlants.GROWTH_WEIGHTS.stream().mapToInt(Integer::intValue).toArray();

        private <T> ConfiguredModel.Builder<T> growthModels(ConfiguredModel.Builder<T> builder,
                IntFunction<String> model, int rotation, int... weights) {
            for (int i = 0; i < weights.length; i++) {
                if (i > 0) builder = builder.nextModel();
                builder.modelFile(existing("landscape", model.apply(i))).rotationY(rotation).weight(weights[i]);
            }
            return builder;
        }

        private void gardenPlant(GardenPlants.Spec spec) {
            String id = spec.id();
            Block plant = block(id);
            String item = id;
            IntFunction<String> growth = i -> i == 0 ? id : id + "_v" + i;
            switch (spec.kind()) {
                case CLUMP -> getVariantBuilder(plant).partialState().addModels(
                        growthModels(ConfiguredModel.builder(), growth, 0, GROWTH_WEIGHTS).build());
                case GROUNDCOVER -> {
                    var parts = getMultipartBuilder(plant);
                    growthModels(parts.part(), growth, 0, GROWTH_WEIGHTS).addModel().end();
                    growthModels(parts.part(), i -> id + "_edge_" + i, 0, 5, 4, 3)
                            .addModel().condition(GardenPlantBlock.Groundcover.EAST, true).end();
                    growthModels(parts.part(), i -> id + "_edge_" + (i + 1) % 3, 90, 4, 3, 5)
                            .addModel().condition(GardenPlantBlock.Groundcover.SOUTH, true).end();
                }
                case WALL_VINE -> getVariantBuilder(plant).forAllStates(state -> {
                    int yaw = Shape.rotY(state.getValue(HorizontalDirectionalBlock.FACING));
                    int selected = state.getValue(GardenPlantBlock.WallVine.GROWTH);
                    return selected == 0
                            ? growthModels(ConfiguredModel.builder(), growth, yaw, GROWTH_WEIGHTS).build()
                            : configured(existing("landscape", growth.apply(selected - 1)), 0, yaw);
                });
                case TRELLIS -> getVariantBuilder(plant).forAllStates(state ->
                        growthModels(ConfiguredModel.builder(), growth, Shape.rotY(state.getValue(HorizontalDirectionalBlock.FACING)),
                                GROWTH_WEIGHTS).build());
                case HEDGE -> {
                    item += "_single";
                    getVariantBuilder(plant).forAllStates(state -> {
                        Props.Conn form = state.getValue(Props.CONN4);
                        String suffix = switch (form) {
                            case LEFT, RIGHT -> "_end";
                            case MIDDLE -> "_middle";
                            default -> "_single";
                        };
                        int yaw = Shape.rotY(state.getValue(HorizontalDirectionalBlock.FACING));
                        if (form == Props.Conn.RIGHT) yaw = (yaw + 180) % 360;
                        return configured(existing("landscape", id + suffix), 0, yaw);
                    });
                }
                case STONE -> simpleBlock(plant, existing("landscape", id));
            }
            frontItem(id, existing("landscape", item));
        }

        private void parkFittings() {
            for (var fitting : ParkAssets.FITTINGS) {
                String id = fitting.id();
                facingArt("landscape", id, state -> state.getBlock() instanceof GardenPlanterBlock planter
                        ? id + planter.modelSuffix(state) : id);
            }
            for (var assembly : ParkAssets.ASSEMBLIES) {
                var assemblyBlock = (ParkAssemblyBlock) block(assembly.id());
                getVariantBuilder(assemblyBlock).forAllStates(state -> configured(existing(assembly.folder(), assemblyBlock.model(state)),
                        0, Shape.rotY(state.getValue(HorizontalDirectionalBlock.FACING))));
                frontItem(assembly.id(), existing(assembly.folder(), assembly.inventoryModel()));
            }
            for (var material : GroundLitterBlock.Material.values()) {
                var model = existing("ground_litter", material.model + "_layer_1");
                simpleBlock(block(material.id()), model);
                guiItem(material.id(), model, 50, 225, art.fit(model.getLocation(), 50, 225));
            }
        }

        private void shrine() {
            for (var fixture : ShrineContent.FIXTURES) {
                String id = fixture.id();
                Block target = block(id);
                switch (fixture.kind()) {
                    case WALL -> {
                        var wall = (MultiBlock) target;
                        getVariantBuilder(wall).forAllStates(state -> configured(existing("shrine",
                                id + "_c" + wall.colOf(state) + "_r" + MultiBlock.rowOf(state)),
                                0, Shape.rotY(state.getValue(HorizontalDirectionalBlock.FACING))));
                        frontItem(id, existing("shrine", id + "_item"));
                    }
                    case SOLID -> {
                        var model = existing("shrine", id);
                        simpleBlock(target, model);
                        frontItem(id, model);
                    }
                    case INCENSE, LANTERN -> facingArt("shrine", id,
                            state -> state.getValue(ShrineRitualBlock.Lit.LIT) ? id + "_lit" : id);
                    case RACK -> facingArt("shrine", id, state -> {
                        var join = state.getValue(Props.CONN4);
                        String side = switch (join) {
                            case LEFT -> "_west";
                            case RIGHT -> "_east";
                            case MIDDLE -> "_both";
                            default -> "";
                        };
                        return id + "_" + state.getValue(ShrineRitualBlock.FortuneRack.TIES) + side;
                    });
                    case ROOF -> facingArt("shrine", id, state -> state.getValue(ShrineRoofBlock.FULL_WALL) ? id + "_wall" : id);
                    case PERIMETER_WALL, PERIMETER_CORNER ->
                            facingArt("shrine", id, state -> id + ShrineBoundaryBlock.courseSuffix(state));
                    case PERIMETER_POST -> shrineBoundaryPost(id, target);
                    case BOULDER -> {
                        var boulder = (ParkAssemblyBlock) target;
                        getVariantBuilder(boulder).forAllStates(state -> configured(existing("shrine", boulder.model(state)),
                                0, Shape.rotY(state.getValue(HorizontalDirectionalBlock.FACING))));
                        frontItem(id, existing("shrine", id + "_item"));
                    }
                    case ROPE -> shrineRope(id, target);
                    default -> facingArt("shrine", id, state -> id);
                }
            }
            frontItem(ShrineContent.EMA.getId().getPath(), existing("shrine", "ema_hanging_maple"));
            for (String key : ShrineContent.TEXT.keySet()) {
                if (!key.startsWith("item.samidare.shrine_")) continue;
                String id = key.substring("item.samidare.".length());
                if (id.equals(ShrineContent.EMA.getId().getPath())) continue;
                itemModels().getBuilder(id).parent(new ModelFile.UncheckedModelFile("minecraft:item/generated"))
                        .texture("layer0", modLoc("item/shrine/" + id));
            }
        }

        private void shrineBoundaryPost(String id, Block target) {
            var post = getMultipartBuilder(target);
            for (boolean up : new boolean[]{false, true}) {
                for (boolean down : new boolean[]{false, true}) {
                    String course = ShrineBoundaryBlock.courseSuffix(up, down);
                    post.part().modelFile(existing("shrine", id + course)).addModel()
                            .condition(ShrineBoundaryBlock.UP, up).condition(ShrineBoundaryBlock.DOWN, down).end();
                    for (Direction side : Direction.Plane.HORIZONTAL) {
                        post.part().modelFile(existing("shrine", id + "_arm" + course))
                                .rotationY(Shape.rotY(side.getClockWise())).addModel()
                                .condition(ShrineBoundaryBlock.UP, up).condition(ShrineBoundaryBlock.DOWN, down)
                                .condition(GuardrailBlock.ARMS.get(side), true).end();
                    }
                }
            }
            frontItem(id, existing("shrine", id));
        }

        private void joinery() {
            for (var spec : JoineryContent.ALL) {
                String id = spec.id();
                var door = (com.l1ght.samidare.block.JoineryDoorBlock) block(id);
                getVariantBuilder(door).forAllStates(state -> configured(existing(JoineryContent.FOLDER, door.model(state)),
                        0, Shape.rotY(state.getValue(HorizontalDirectionalBlock.FACING))));
                frontItem(id, existing(JoineryContent.FOLDER, id + "_item"));
            }
        }

        private void shrineRope(String id, Block block) {
            var parts = getMultipartBuilder(block);
            var facingProperty = HorizontalDirectionalBlock.FACING;
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                int rotation = Shape.rotY(facing);
                parts.part().modelFile(existing("shrine", id + "_span")).rotationY(rotation).addModel()
                        .condition(facingProperty, facing).end();
                parts.part().modelFile(existing("shrine", id + "_end_west")).rotationY(rotation).addModel()
                        .condition(facingProperty, facing).condition(Props.CONN4, Props.Conn.SINGLE, Props.Conn.RIGHT).end();
                parts.part().modelFile(existing("shrine", id + "_end_east")).rotationY(rotation).addModel()
                        .condition(facingProperty, facing).condition(Props.CONN4, Props.Conn.SINGLE, Props.Conn.LEFT).end();
            }
            frontItem(id, existing("shrine", id));
        }

        private void kerbGutter() {
            String family = "paving";
            var parts = getMultipartBuilder(block("kerb_gutter"));
            var debris = List.of(Map.entry("clean", 54), Map.entry("leaf_near", 12), Map.entry("leaf_far", 11),
                    Map.entry("leaves", 10), Map.entry("small_debris", 8), Map.entry("moss", 5));
            var fissures = List.of(Map.entry("", 88), Map.entry("_crack", 8), Map.entry("_crack_short", 4));
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                int rotation = Shape.rotY(facing);
                for (Props.Conn shape : Props.CONN4.getPossibleValues()) {
                    parts.part().modelFile(existing(family, "kerb_gutter_" + shape.getSerializedName()))
                            .rotationY(rotation).addModel().condition(HorizontalDirectionalBlock.FACING, facing)
                            .condition(Props.CONN4, shape).end();
                }
                // A single weighted choice keeps fissures and litter independent at the same position.
                var detail = parts.part();
                boolean first = true;
                for (var item : debris) {
                    for (var fissure : fissures) {
                        if (!first) detail = detail.nextModel();
                        String name = "kerb_gutter_detail_" + item.getKey() + fissure.getKey();
                        detail.modelFile(existing(family, name)).rotationY(rotation).weight(item.getValue() * fissure.getValue());
                        first = false;
                    }
                }
                detail.addModel().condition(HorizontalDirectionalBlock.FACING, facing).end();
            }
            frontItem("kerb_gutter", existing(family, "kerb_gutter_single"));
        }

        private void motorcycle(String id, String family, String model) {
            var parts = getMultipartBuilder(block(id));
            for (Direction f : Direction.Plane.HORIZONTAL) {
                for (int i = 0; i < 6; i++) {
                    String cell = model + "_" + i;
                    int index = i;
                    var part = (java.util.function.Function<String, net.neoforged.neoforge.client.model.generators.MultiPartBlockStateBuilder.PartBuilder>)
                            suffix -> parts.part().modelFile(existing(family, cell + suffix)).rotationY(Shape.rotY(f)).addModel()
                                    .condition(HorizontalDirectionalBlock.FACING, f).condition(Motorcycle.CELL, index);
                    part.apply("").end();
                    boolean front = i == 0 || i == 2;
                    boolean rear = i == 1 || i == 5;
                    if (front || rear) {
                        part.apply("_off").condition(Motorcycle.LIT, false).end();
                        part.apply("_on").condition(Motorcycle.LIT, true).end();
                    }
                    if (!id.equals(Motorcycle.POSTAL)) continue;
                    if (front) part.apply("_mail").condition(Motorcycle.MAIL, true).end();
                    if (rear) {
                        part.apply("_closed").condition(Motorcycle.OPEN, false).end();
                        part.apply("_open").condition(Motorcycle.OPEN, true).end();
                        part.apply("_parcel").condition(Motorcycle.OPEN, true).condition(Motorcycle.MAIL, true).end();
                    }
                }
            }
            guiItem(id, existing(family, model), 16, 122, new ModelAdaptations.Gui(0, 0, .49f));
        }

        private void exported(ExportedBlocks.Asset asset) {
            String id = asset.id(), family = asset.family(), model = asset.model();
            if (block(id) instanceof com.l1ght.samidare.block.BalconyDeckBlock) {
                compactVariants(block(id), state -> {
                    var connection = state.getValue(Props.CONN6);
                    String shape = connection.linear() ? connection.getSerializedName() : connection.outer() ? "outer" : "inner";
                    return variant(model + "_" + shape + (state.getValue(com.l1ght.samidare.block.BalconyDeckBlock.FLUSH) ? "" : "_low"),
                            CounterBlock.modelFacing(state));
                }, name -> existing(family, name));
                frontItem(id, existing(family, model + "_single"));
                return;
            }
            if (block(id) instanceof com.l1ght.samidare.block.BalconyDeckBlock.Drain) {
                appliance(id, family, model, state -> model
                        + (state.getValue(com.l1ght.samidare.block.BalconyDeckBlock.FLUSH) ? "" : "_low"));
                return;
            }
            if (block(id) instanceof com.l1ght.samidare.block.MountedFittingBlock) {
                appliance(id, family, model, state -> state.getValue(com.l1ght.samidare.block.MountedFittingBlock.MOUNTED)
                        ? model + "_mounted" : model);
                return;
            }
            if (block(id) instanceof com.l1ght.samidare.block.ConcreteJoinBlock concrete) {
                var parts = getMultipartBuilder(concrete);
                for (Direction direction : Direction.Plane.HORIZONTAL) {
                    int rotation = Shape.rotY(direction);
                    parts.part().modelFile(existing(family, model)).rotationY(rotation).addModel()
                            .condition(HorizontalDirectionalBlock.FACING, direction).end();
                    parts.part().modelFile(existing(family, model + "_join_left")).rotationY(rotation).addModel()
                            .condition(HorizontalDirectionalBlock.FACING, direction)
                            .condition(Props.CONN4, Props.Conn.LEFT, Props.Conn.MIDDLE).end();
                    parts.part().modelFile(existing(family, model + "_join_right")).rotationY(rotation).addModel()
                            .condition(HorizontalDirectionalBlock.FACING, direction)
                            .condition(Props.CONN4, Props.Conn.RIGHT, Props.Conn.MIDDLE).end();
                    if (concrete.beam()) {
                        parts.part().modelFile(existing(family, model + "_bearing")).rotationY(rotation).addModel()
                                .condition(HorizontalDirectionalBlock.FACING, direction)
                                .condition(com.l1ght.samidare.block.ConcreteJoinBlock.BEARING, true).end();
                    }
                }
                frontItem(id, existing(family, model));
                return;
            }
            if (id.startsWith("kawara_") && block(id) instanceof com.l1ght.samidare.block.RoofBlock roof) {
                var parts = getMultipartBuilder(roof);
                boolean ridge = com.l1ght.samidare.block.RoofBlock.ridge(id);
                var wall = com.l1ght.samidare.block.RoofBlock.FULL_WALL;
                for (Direction facing : Direction.Plane.HORIZONTAL) {
                    for (int hip = 0; hip < (ridge ? 4 : 1); hip++) {
                        String shape = model + switch (hip) { case 1 -> "_hip_e"; case 2 -> "_hip_w"; case 3 -> "_hip_ew"; default -> ""; };
                        for (boolean bare : new boolean[]{false, true}) {
                            var entry = parts.part().modelFile(existing(family, shape + (bare ? "_bare" : "")))
                                    .rotationY(Shape.rotY(facing)).addModel().condition(HorizontalDirectionalBlock.FACING, facing)
                                    .condition(Props.BARE, bare).condition(wall, false);
                            if (ridge) entry.condition(com.l1ght.samidare.block.RoofBlock.HIP, hip);
                            entry.end();
                        }
                        var full = parts.part().modelFile(existing(family, shape + "_bare")).rotationY(Shape.rotY(facing))
                                .addModel().condition(HorizontalDirectionalBlock.FACING, facing).condition(wall, true);
                        if (ridge) full.condition(com.l1ght.samidare.block.RoofBlock.HIP, hip);
                        full.end();
                        String fill = com.l1ght.samidare.block.RoofBlock.backingModel(id, hip);
                        var backing = parts.part().modelFile(existing(family, fill)).rotationY(Shape.rotY(facing))
                                .addModel().condition(HorizontalDirectionalBlock.FACING, facing).condition(wall, true);
                        if (ridge) backing.condition(com.l1ght.samidare.block.RoofBlock.HIP, hip);
                        backing.end();
                    }
                }
                frontItem(id, existing(family, model + "_bare"));
                return;
            }
            if (RoadSignBlock.handles(id, family)) {
                appliance(id, family, id, state -> RoadSignBlock.modelName(id, state.getValue(RoadSignBlock.MOUNT)));
                return;
            }
            if (id.equals("downpipe_elbow")) {
                appliance(id, family, id, DownpipeBlock.Elbow::model);
                return;
            }
            if (id.equals("kerb_gutter")) {
                kerbGutter();
                return;
            }
            if (ApplianceModels.includes(id)) {
                compactVariants(block(id), state -> variant(ApplianceModels.select(id, state), ApplianceModels.modelFacing(id, state)),
                        name -> name.endsWith(FanBlock.Outdoor.PLINTH_MODEL_SUFFIX)
                                ? new ModelFile.UncheckedModelFile(modLoc("block/appliance/" + name)) : existing("appliance", name));
                if (!builtItem(asset)) frontItem(id, existing("appliance", ApplianceModels.select(id, block(id).defaultBlockState())));
                return;
            }
            String control = UsableFurnitureBlock.control(id);
            if (id.equals("seawall_pipe_fence")) {
                appliance(id, family, "seawall_pipe_fence_single_right", SeawallFenceBlock::model);
                return;
            }
            if (control != null) {
                String item = asset.height() == 1 && !patchedFaces(model) ? model : null;
                appliance(id, family, item, state -> {
                    String part = model;
                    if (asset.height() > 1) {
                        part = ExportedBlocks.columnModel(asset, 0, MultiBlock.rowOf(state));
                    }
                    if ((id.equals("washing_machine") || id.equals("refrigerator") || id.equals("toilet")) && state.getValue(BlockStateProperties.OPEN))
                        return part + "_open";
                    return state.getValue(BlockStateProperties.LIT) ? part + "_active" : patchedFaces(part) ? part + "_faces" : part;
                });
                if (asset.height() == 1 && item == null) {
                    guiItem(id, worldModel(family, model + "_faces"), 12, 159, art.fit(existing(family, model).getLocation(), 12, 159));
                }
                return;
            }
            if (block(id) instanceof Motorcycle) {
                motorcycle(id, family, model);
                return;
            }
            if (block(id) instanceof com.l1ght.samidare.block.Bicycle) {
                appliance(id, family, null, s -> model + "_" + s.getValue(com.l1ght.samidare.block.Bicycle.CELL));
                guiItem(id, existing(family,model),16,122,new ModelAdaptations.Gui(0,0,.49f));
                return;
            }
            if (block(id) instanceof com.l1ght.samidare.block.BicycleRack) {
                var parts = getMultipartBuilder(block(id));
                for (Direction f : Direction.Plane.HORIZONTAL) {
                    parts.part().modelFile(existing(family,model)).rotationY(Shape.rotY(f)).addModel()
                            .condition(HorizontalDirectionalBlock.FACING,f).end();
                    for (var side : List.of(com.l1ght.samidare.block.BicycleRack.LEFT,com.l1ght.samidare.block.BicycleRack.RIGHT)) {
                        int n = 0;
                        for (var bike : com.l1ght.samidare.block.Bicycle.IDS) {
                            parts.part().modelFile(existing("road",bike+"_"+side.getName())).rotationY(Shape.rotY(f)).addModel()
                                    .condition(HorizontalDirectionalBlock.FACING,f).condition(side,++n).end();
                        }
                    }
                }
                frontItem(id,existing(family,model));
                return;
            }
            if (id.equals("ae86_trueno")) {
                appliance(id, family, model, state -> model + "_" + state.getValue(com.l1ght.samidare.block.Trueno.CELL));
                return;
            }
            if (id.equals("dining_table")) {
                appliance(id, family, model + "_single", state -> {
                    int mask = DiningTableBlock.mask(state);
                    return mask == 0 ? model + "_single" : model + "_join_" + mask;
                });
                return;
            }
            if (asset.style() == ExportedBlocks.Style.SINGLE && id.startsWith("green_mesh_") && id.endsWith("_post")) {
                var parts = getMultipartBuilder(block(id));
                for (Direction facing : Direction.Plane.HORIZONTAL) {
                    parts.part().modelFile(existing(family, model)).rotationY(Shape.rotY(facing)).addModel()
                            .condition(HorizontalDirectionalBlock.FACING, facing).end();
                }
                meshPostLinks(asset, parts, 0, worldModel(family, "green_mesh_side_cutout"));
                frontItem(id, existing(family, model));
                return;
            }
            if (com.l1ght.samidare.board.WritableSignBlock.TOFU.equals(id) || id.equals("shop_sign_horizontal") || id.equals("shop_sign_vertical")) {
                boolean vertical = id.endsWith("vertical");
                appliance(id, family, model + "_single", state -> model + "_" + switch (state.getValue(Props.CONN4)) {
                    case LEFT -> vertical ? "top" : "right";
                    case RIGHT -> vertical ? "bottom" : "left";
                    case MIDDLE -> "mid";
                    default -> "single";
                } + (com.l1ght.samidare.board.WritableSignBlock.TOFU.equals(id)
                        && !state.getValue(BlockStateProperties.LIT) ? "_off" : ""));
                return;
            }
            switch (asset.style()) {
                case SINGLE, THIN -> {
                    if (id.equals("konbini_freezer")) {
                        appliance(id, family, model, state -> state.getValue(BlockStateProperties.OPEN) ? model + "_open" : model);
                    } else if (id.equals("rail_ticket_gate")) {
                        appliance(id, family, model, state -> state.getValue(BlockStateProperties.OPEN) ? model : model + "_closed");
                    } else if (id.equals("retaining_wall_coping")) {
                        appliance(id, family, null, state -> model + "_supported");
                        guiItem(id, worldModel(family, model + "_supported"), 12, 159,
                                art.fit(existing(family, model).getLocation(), 12, 159));
                    } else if (deskWithGroove(model)) {
                        String corrected = model + "_smooth_top";
                        appliance(id, family, null, state -> corrected);
                        guiItem(id, worldModel(family, corrected), 12, 159,
                                art.fit(existing(family, model).getLocation(), 12, 159));
                    } else if (id.equals("municipal_info_screen")) {
                        appliance(id, family, model + "_weather", state -> model + "_"
                                + state.getValue(com.l1ght.samidare.block.InfoScreenBlock.CONTENT).getSerializedName());
                    } else if (id.contains("_noren")) {
                        appliance(id, family, model, state -> state.getValue(Props.HANG) == Props.Hang.CENTER ? model
                                : model + "_hang_" + state.getValue(Props.HANG).getSerializedName());
                    } else if (com.l1ght.samidare.block.RoofBlock.roof(id)) {
                        appliance(id, family, model, state -> com.l1ght.samidare.block.RoofBlock.model(id,
                                com.l1ght.samidare.block.RoofBlock.ridge(id) ? com.l1ght.samidare.block.RoofBlock.ridgeModel(model, state) : model, state));
                    } else {
                        appliance(id, family, model, state -> model);
                    }
                }
                case POWERED -> appliance(id, family, model, state ->
                        state.getValue(BlockStateProperties.LIT) ? model + "_lit_emissive"
                                : id.equals("air_conditioner_wall") ? model + "_faces" : model);
                case LINE, CORNER, RUN_GATE -> {
                    boolean gate = asset.style() == ExportedBlocks.Style.RUN_GATE;
                    String base = gate ? "school_gate_leaf" : model;
                    String single = id.equals("genkan_step") ? "straight"
                            : com.l1ght.samidare.registry.ShinkansenNose.hollowCenter(id) ? "left" : "single";
                    getVariantBuilder(block(id)).forAllStates(state -> {
                        boolean corner = asset.style() == ExportedBlocks.Style.CORNER;
                        Props.Conn conn = state.getValue(corner ? Props.CONN6 : Props.CONN4);
                        if (conn == Props.Conn.SINGLE && com.l1ght.samidare.block.RailLineBlock.hasSinglePost(id)) {
                            String name = base + "_post_only_" + state.getValue(Props.OFFSET).getSerializedName();
                            return configured(new ModelFile.UncheckedModelFile(modLoc("block/" + family + "/" + name)),
                                    0, Shape.rotY(state.getValue(HorizontalDirectionalBlock.FACING)));
                        }
                        String suffix = switch (conn) {
                            case SINGLE -> single;
                            case OUTER_FLIP -> "outer";
                            case INNER_FLIP -> "inner";
                            default -> conn.getSerializedName();
                        };
                        if (id.equals("genkan_step") && suffix.equals("middle")) suffix = "straight";
                        if (family.startsWith("rail/")) suffix = switch (suffix) {
                            case "single" -> "end";
                            case "left" -> "end_e";
                            case "right" -> "end_w";
                            default -> "straight";
                        };
                        String name = base + "_" + suffix;
                        if (state.getBlock() instanceof com.l1ght.samidare.block.EdgeLineBlock.CurtainWall)
                            name += com.l1ght.samidare.block.EdgeLineBlock.CurtainWall.stackSuffix(state);
                        if (gate && state.getValue(BlockStateProperties.OPEN)) name += "_open";
                        if (id.equals("genkan_step") && suffix.equals("inner")) name += "_supported";
                        if (com.l1ght.samidare.block.RoofBlock.roof(id)) name = com.l1ght.samidare.block.RoofBlock.model(id, name, state);
                        if (patchedFaces(name)) name += "_faces";
                        Direction facing = corner ? CounterBlock.modelFacing(state) : state.getValue(HorizontalDirectionalBlock.FACING);
                        if (state.hasProperty(Props.OFFSET) && state.getValue(Props.OFFSET) != Props.Offset.CENTER)
                            return configured(new ModelFile.UncheckedModelFile(modLoc("block/" + family + "/" + name + "_"
                                    + state.getValue(Props.OFFSET).getSerializedName())), 0, Shape.rotY(facing));
                        return configured(worldModel(family, name), 0, Shape.rotY(facing));
                    });
                    String item = family.startsWith("rail/") ? base + "_item" : base + "_" + single;
                    if (patchedFaces(item)) guiItem(id, worldModel(family, item + "_faces"), 12, 159,
                            art.fit(existing(family, item).getLocation(), 12, 159));
                    else frontItem(id, existing(family, item));
                }
                case ROWS, GRID -> appliance(id, family, null, state -> {
                    int col = ((com.l1ght.samidare.block.MultiBlock) state.getBlock()).colOf(state), row = com.l1ght.samidare.block.MultiBlock.rowOf(state);
                    if (BusShelterBlock.moduleColumn(id) >= 0) return row < 3 ? id + "_r" + row : null;
                    if (id.equals("bus_stop_shelter")) {
                        boolean tall = state.getValue(BusShelterBlock.TALL);
                        if (!tall && row > 1) return null;
                        return ExportedBlocks.columnModel(asset, col, row) + (tall ? "_tall" : "");
                    }
                    if (state.getBlock() instanceof ResizedSignBlock) {
                        boolean large = state.getValue(ResizedSignBlock.LARGE);
                        if (col >= asset.width() || row >= asset.height() || !large && (col >= 2 || row >= 2)) return null;
                        return ExportedBlocks.columnModel(asset, col, row)
                                + (large ? "_large" : id.equals("street_notice_board") && row == 0 ? "_joined_bar" : "");
                    }
                    if (state.getBlock() instanceof LargeTelevisionBlock) {
                        if (col >= asset.width() || row >= asset.height()) return null;
                        return ExportedBlocks.columnModel(asset, col, row)
                                + (state.getValue(BlockStateProperties.LIT) ? "_lit_emissive" : "");
                    }
                    if (state.getBlock() instanceof com.l1ght.samidare.board.StationSignBlock) {
                        return col < 2 && row < 2 ? ExportedBlocks.columnModel(asset, col, row) : null;
                    }
                    if (col < asset.width() && row < asset.height() && state.hasProperty(ClassroomBoardBlock.EDITED)) {
                        String base = state.getValue(ClassroomBoardBlock.EDITED) ? "classroom_blackboard_blank" : "classroom_blackboard";
                        return base + "_c" + col + "_r" + row;
                    }
                    if (id.equals("storage_cabinet") && col == 0 && row < asset.height())
                        return model + "_" + state.getValue(Props.CONN4).getSerializedName() + "_r" + row;
                    if (id.equals("phone_booth") && row < asset.height())
                        return model + (state.getValue(BlockStateProperties.OPEN) ? "_open" : "") + "_r" + row;
                    if (col >= asset.width() || row >= asset.height()) return null;
                    String part = ExportedBlocks.columnModel(asset, col, row);
                    return deskWithGroove(part) ? part + "_smooth_top" : part;
                });
                case GATE -> {
                    String item = id.equals("green_mesh_gate") ? id : builtItem(asset) ? null : id + "_item";
                    boolean net = id.startsWith("green_mesh_") || id.startsWith("ball_net_");
                    appliance(id, family, net ? null : item, state -> {
                        int col = ((MultiBlock) state.getBlock()).colOf(state), row = MultiBlock.rowOf(state);
                        if (col >= asset.width() || row >= asset.height()) return null;
                        String name = id;
                        if (state.hasProperty(com.l1ght.samidare.block.ExportedMultiBlock.LOCKED)
                                && state.getValue(com.l1ght.samidare.block.ExportedMultiBlock.LOCKED)
                                && !state.getValue(BlockStateProperties.OPEN)) name += "_locked";
                        if (state.hasProperty(BlockStateProperties.LIT) && state.getValue(BlockStateProperties.LIT)) name += "_lit";
                        if (hingedDoor(id) && state.getValue(BlockStateProperties.DOOR_HINGE) == DoorHingeSide.RIGHT)
                            name += "_r";
                        if (id.equals("door_sliding_automatic") && state.getValue(AutoDoorBlock.MOVING)) name += "_frame";
                        else if (state.getValue(BlockStateProperties.OPEN)) name += "_open";
                        if (state.hasProperty(HousingGateBlock.GarbageStation.OPEN_EMPTY)) {
                            return name + (state.getValue(BlockStateProperties.OPEN)
                                    && state.getValue(HousingGateBlock.GarbageStation.OPEN_EMPTY) ? "_empty" : "_filled");
                        }
                        if (asset.width() == 2) name += "_c" + (id.endsWith("_double_gate") ? 1 - col : col);
                        if (asset.height() > 1) name += "_r" + row;
                        if (id.equals("elevator_door")) return name + "_portal";
                        return net && !name.equals("green_mesh_gate_open") ? name + "_cutout" : name;
                    });
                    if (net) guiItem(id, worldModel(family, item + "_cutout"), 12, 159,
                            art.fit(existing(family, item).getLocation(), 12, 159));
                }
                case PLANAR -> {
                    var cells = ExportedBlocks.footprint(asset);
                    appliance(id, family, null, state -> {
                        int x = state.getValue(PlanarMultiBlock.X), z = state.getValue(PlanarMultiBlock.Z);
                        if (!cells.contains(new PlanarMultiBlock.Cell(x, z))) return null;
                        String part = ExportedBlocks.planarModel(asset, x, z);
                        return id.equals("bathtub") ? part + (state.getValue(BathtubBlock.FILLED) ? "_faces" : "_empty") : part;
                    });
                }
                case PANE, CONE -> exportedPanel(asset);
                case PAINT -> appliance(id, family, model + "_red",
                        state -> model + (state.getValue(Props.COLOR) == Props.Paint.WHITE ? "_white" : "_red"));
                case NOTICE -> appliance(id, family, model + "_wanted",
                        state -> model + "_" + state.getValue(NoticeBoardBlock.CONTENT).getSerializedName());
                case PARASOL -> appliance(id, family, null, ParasolBlock::model);
                case TRAM -> appliance(id, family, null, state -> TramCarBlock.model(id, state));
                case REVOLVE -> appliance(id, family, null, state -> com.l1ght.samidare.block.RevolvingDoorBlock.model(id, state));
            }
        }

        private void exportedPanel(ExportedBlocks.Asset asset) {
            String id = asset.id(), family = asset.family();
            var parts = getMultipartBuilder(block(id));
            if (block(id) instanceof com.l1ght.samidare.block.MeshTransitionPostBlock post) {
                for (int row = 0; row < asset.height(); row++) {
                    rowCond(parts.part().modelFile(existing(family, id + "_r" + row)).addModel(), asset, row).end();
                }
                for (Direction facing : Direction.Plane.HORIZONTAL) {
                    for (boolean right : new boolean[]{false, true}) {
                        var lane = right ? post.right() : post.left();
                        var side = right ? facing.getClockWise() : facing.getCounterClockWise();
                        for (var profile : lane.getPossibleValues()) {
                            if (profile == com.l1ght.samidare.block.MeshTransitionPostBlock.Profile.NONE) continue;
                            parts.part().modelFile(worldModel(family, profile.model())).rotationY(Shape.rotY(side)).addModel()
                                    .condition(HorizontalDirectionalBlock.FACING, facing).condition(lane, profile).end();
                            parts.part().modelFile(existing(family, profile.clip())).rotationY(Shape.rotY(side)).addModel()
                                    .condition(HorizontalDirectionalBlock.FACING, facing).condition(lane, profile).end();
                        }
                    }
                }
                var preview = existing(family, id + "_item");
                guiItem(id, preview, 12, 159, art.fit(preview.getLocation(), 12, 159));
                return;
            }
            boolean glass = ConnectedPanelBlock.isGlassPanel(id);
            boolean cone = asset.style() == ExportedBlocks.Style.CONE;
            if (cone) {
                parts.part().modelFile(existing(family, id)).addModel().end();
                for (Direction arm : Direction.Plane.HORIZONTAL) {
                    parts.part().modelFile(existing(family, "traffic_cone_bar_side")).rotationY(Shape.rotY(arm)).addModel()
                            .condition(GuardrailBlock.ARMS.get(arm), true).end();
                }
                frontItem(id, existing(family, id));
                return;
            }
            if (com.l1ght.samidare.block.ConnectedPanelBlock.shiftable(id, family)) {
                shiftPanel(asset, parts);
                return;
            }
            if (com.l1ght.samidare.block.MeshTerminalBlock.handles(id)) {
                String net = id.startsWith("ball_net_") ? "ball_net" : asset.height() == 2 ? "green_mesh_tall" : "green_mesh";
                for (int row = 0; row < asset.height(); row++) {
                    String suffix = asset.height() == 1 ? "" : "_r" + row;
                    for (Direction facing : Direction.Plane.HORIZONTAL) {
                        rowCond(parts.part().modelFile(existing(family, id + "_pole" + suffix))
                                .rotationY(Shape.rotY(facing)).addModel(), asset, row)
                                .condition(HorizontalDirectionalBlock.FACING, facing).end();
                    }
                    meshPostLinks(asset, parts, row, worldModel(family, net + "_side" + suffix + "_cutout"));
                }
                guiItem(id, existing(family, id + "_item"), 12, 159,
                        art.fit(existing(family, id + "_item").getLocation(), 12, 159));
                return;
            }
            boolean mesh = family.equals("fence");
            String cut = mesh ? "_cutout" : "";
            for (int row = 0; row < asset.height(); row++) {
                String suffix = asset.height() == 1 ? "" : "_r" + row;
                if (!glass && !cone) {
                    String post = !mesh ? id + "_post" + suffix : asset.height() == 1 && id.equals("green_mesh_fence") ? "green_mesh_pole" : id + "_post" + suffix;
                    var postModel = existing(family, post);
                    rowCond(parts.part().modelFile(postModel).addModel(), asset, row)
                            .condition(GuardrailBlock.POST, true).end();
                    rowCond(applyMask(parts.part().modelFile(postModel).addModel(), 0), asset, row)
                            .condition(GuardrailBlock.POST, false).end();
                    if (id.equals("ball_net_single"))
                        parts.part().modelFile(existing(family, id + "_cap")).addModel()
                                .condition(GuardrailBlock.POST, true).condition(Props.UP, false).end();
                }
                for (Direction arm : Direction.Plane.HORIZONTAL) {
                    if (glass) {
                        var side = GuardrailBlock.ARMS.get(arm);
                        for (String name : new String[]{"glass_side", "sill_side", "head_side"}) {
                            var builder = parts.part().modelFile(existing(family, id + "_" + name)).rotationY(Shape.rotY(arm))
                                    .addModel().condition(side, true);
                            if (name.equals("sill_side")) builder.condition(Props.DOWN, false);
                            if (name.equals("head_side")) builder.condition(Props.UP, false);
                            builder.end();
                        }
                    } else if (id.equals("ball_net_single")) {
                        var side = GuardrailBlock.ARMS.get(arm);
                        parts.part().modelFile(worldModel(family, id + "_side_cutout")).rotationY(Shape.rotY(arm))
                                .addModel().condition(side, true).condition(Props.UP, true).end();
                        parts.part().modelFile(worldModel(family, "ball_net_side_r2_cutout")).rotationY(Shape.rotY(arm))
                                .addModel().condition(side, true).condition(Props.UP, false).end();
                    } else {
                        String side = id.equals("green_mesh_fence") ? "green_mesh_side" : id + "_side" + suffix;
                        rowCond(parts.part().modelFile(worldModel(family, side + cut)).rotationY(Shape.rotY(arm)).addModel(), asset, row)
                                .condition(GuardrailBlock.ARMS.get(arm), true).end();
                    }
                }
            }
            if (glass) {
                var mullion = existing(family, id + "_mullion");
                parts.part().modelFile(mullion).addModel().condition(GuardrailBlock.POST, true).end();
                // Existing isolated panes can have POST=false in saved worlds.
                applyMask(parts.part().modelFile(mullion).addModel(), 0).condition(GuardrailBlock.POST, false).end();
                for (int mask = 0; mask < 16; mask++) {
                    int count = Integer.bitCount(mask);
                    boolean line = mask == 5 || mask == 10;
                    if (mask == 0) continue;
                    if (!line || id.equals("curtain_wall_glass_continuous")) for (String name : new String[]{"sill_post", "head_post"}) {
                        var builder = applyMask(parts.part().modelFile(existing(family, id + "_" + name)).addModel(), mask);
                        if (name.equals("head_post")) builder.condition(Props.UP, false);
                        else builder.condition(Props.DOWN, false);
                        builder.end();
                    }
                    if (count == 1) {
                        int rotation = (Integer.numberOfTrailingZeros(mask) * 90 + 180) % 360;
                        applyMask(parts.part().modelFile(existing(family, id + "_end")).rotationY(rotation).addModel(), mask).end();
                    }
                }
            }
            String item = id.equals("green_mesh_fence") ? id : id + "_item";
            if (glass) frontItem(id, existing(family, item));
            else guiItem(id, worldModel(family, item + cut), 12, 159, art.fit(existing(family, item).getLocation(), 12, 159));
        }

        private void meshPostLinks(ExportedBlocks.Asset asset,
                net.neoforged.neoforge.client.model.generators.MultiPartBlockStateBuilder parts, int row, ModelFile net) {
            var layout = com.l1ght.samidare.block.MeshPostLayout.forId(asset.id());
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                for (var port : layout.ports()) {
                    rowCond(parts.part().modelFile(net).rotationY(Shape.rotY(port.side(facing))).addModel(), asset, row)
                            .condition(HorizontalDirectionalBlock.FACING, facing).condition(port.property(), true).end();
                }
            }
        }

        private void shiftPanel(ExportedBlocks.Asset asset,
                net.neoforged.neoforge.client.model.generators.MultiPartBlockStateBuilder parts) {
            String id = asset.id(), family = asset.family();
            Direction[] sides = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
            for (int row = 0; row < asset.height(); row++) {
                String suffix = asset.height() == 1 ? "" : "_r" + row;
                String side = "block/" + family + "/" + id + "_side" + suffix + "_s";
                for (int nx = 0; nx < 3; nx++) {
                    for (int nz = 0; nz < 3; nz++) {
                        var post = new ModelFile.UncheckedModelFile(modLoc("block/" + family + "/" + id + "_post" + suffix + "_p" + nx + nz));
                        rowCond(parts.part().modelFile(post).addModel(), asset, row)
                                .condition(GuardrailBlock.NX, nx).condition(GuardrailBlock.NZ, nz)
                                .condition(GuardrailBlock.POST, true).end();
                        rowCond(applyMask(parts.part().modelFile(post).addModel(), 0), asset, row)
                                .condition(GuardrailBlock.NX, nx).condition(GuardrailBlock.NZ, nz)
                                .condition(GuardrailBlock.POST, false).end();
                        int[][] arms = {{nx, nz, 0}, {nz, 2 - nx, 90}, {2 - nx, 2 - nz, 180}, {2 - nz, nx, 270}};
                        for (int a = 0; a < 4; a++) {
                            rowCond(parts.part().modelFile(new ModelFile.UncheckedModelFile(modLoc(side + arms[a][0] + arms[a][1])))
                                    .rotationY(arms[a][2]).addModel(), asset, row)
                                    .condition(GuardrailBlock.NX, nx).condition(GuardrailBlock.NZ, nz)
                                    .condition(GuardrailBlock.ARMS.get(sides[a]), true).end();
                        }
                    }
                }
            }
            frontItem(id, existing(family, id + "_item"));
        }

        private static net.neoforged.neoforge.client.model.generators.MultiPartBlockStateBuilder.PartBuilder rowCond(
                net.neoforged.neoforge.client.model.generators.MultiPartBlockStateBuilder.PartBuilder builder, ExportedBlocks.Asset asset, int row) {
            return asset.height() > 1 ? builder.condition(MultiBlock.rowProperty(asset.height()), row) : builder;
        }

        private static net.neoforged.neoforge.client.model.generators.MultiPartBlockStateBuilder.PartBuilder applyMask(
                net.neoforged.neoforge.client.model.generators.MultiPartBlockStateBuilder.PartBuilder builder, int mask) {
            Direction[] directions = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
            for (int bit = 0; bit < directions.length; bit++)
                builder.condition(GuardrailBlock.ARMS.get(directions[bit]), (mask & (1 << bit)) != 0);
            return builder;
        }

        private void floor(String id) {
            ResourceLocation texture = modLoc("block/floor/" + FloorMaterials.texture(id) + "_v0");
            ModelFile full = models().cubeAll(id, texture);
            simpleBlockWithItem(block(id), full);
            String slab = id + "_slab", stairs = id + "_stairs", wall = id + "_wall";
            slabBlock((SlabBlock) block(slab), full.getLocation(), texture);
            stairsBlock((StairBlock) block(stairs), texture);
            wallBlock((WallBlock) block(wall), texture);
            simpleBlockItem(block(slab), models().getExistingFile(modLoc("block/" + slab)));
            simpleBlockItem(block(stairs), models().getExistingFile(modLoc("block/" + stairs)));
            simpleBlockItem(block(wall), models().wallInventory(wall + "_inventory", texture));
            for (String shape : new String[]{"plate", "coping", "skirting", "end"}) {
                Block block = block(id + "_" + shape);
                ModelFile model = floorTemplate(id + "_" + shape, shape, texture);
                getVariantBuilder(block).forAllStates(state -> {
                    Direction facing = state.getValue(shape.equals("plate") ? BlockStateProperties.FACING : HorizontalDirectionalBlock.FACING);
                    int x = shape.equals("plate") ? (facing == Direction.UP ? 0 : facing == Direction.DOWN ? 180 : 90) : 0;
                    int y = !facing.getAxis().isHorizontal() ? 0 : Shape.rotY(facing);
                    return configured(model, x, y);
                });
                if (shape.equals("skirting") || shape.equals("end")) guiItem(id + "_" + shape, model, 18, 160, new ModelAdaptations.Gui(0, 0, .6f));
                else simpleBlockItem(block, model);
            }
            Block column = block(id + "_column");
            ModelFile shaft = floorTemplate(id + "_column", "column_stem", texture);
            var parts = getMultipartBuilder(column);
            parts.part().modelFile(shaft).addModel().end();
            parts.part().modelFile(floorTemplate(id + "_column_top", "column_cap_top", texture)).addModel().condition(Props.UP, false).end();
            parts.part().modelFile(floorTemplate(id + "_column_bottom", "column_cap_bottom", texture)).addModel().condition(Props.DOWN, false).end();
            simpleBlockItem(column, floorTemplate(id + "_column_inventory", "column_shaft", texture));
        }

        private ModelFile floorTemplate(String name, String template, ResourceLocation texture) {
            return models().withExistingParent(name, modLoc("block/floor/template_" + template)).texture("all", texture);
        }

        private void appliance(String id, String family, String itemModel, Function<BlockState, String> select) {
            compactVariants(block(id), state -> variant(select.apply(state), state.getValue(HorizontalDirectionalBlock.FACING)),
                    name -> worldModel(family, name));
            if (itemModel != null) frontItem(id, existing(family, itemModel));
        }

        private record Variant(String model, int rotation) {}

        private static Variant variant(String model, Direction facing) {
            return new Variant(model, model == null ? 0 : Shape.rotY(facing));
        }

        private void compactVariants(Block block, Function<BlockState, Variant> select, Function<String, ModelFile> modelFile) {
            Map<Map<Property<?>, Comparable<?>>, Variant> variants = new LinkedHashMap<>();
            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                variants.put(state.getValues(), select.apply(state));
            }
            int previousSize;
            do {
                previousSize = variants.size();
                for (Property<?> property : block.getStateDefinition().getProperties()) {
                    // Only merge when all values of a property lead to the same model and rotation.
                    record Group(Map<Property<?>, Comparable<?>> conditions, Variant variant) {}
                    Map<Group, java.util.List<Map<Property<?>, Comparable<?>>>> groups = new LinkedHashMap<>();
                    for (var entry : variants.entrySet()) {
                        if (!entry.getKey().containsKey(property)) continue;
                        var conditions = new LinkedHashMap<>(entry.getKey());
                        conditions.remove(property);
                        var group = new Group(conditions, entry.getValue());
                        groups.computeIfAbsent(group, key -> new java.util.ArrayList<>()).add(entry.getKey());
                    }
                    for (var entry : groups.entrySet()) {
                        if (entry.getValue().size() != property.getPossibleValues().size()) continue;
                        entry.getValue().forEach(variants::remove);
                        variants.put(entry.getKey().conditions(), entry.getKey().variant());
                    }
                }
            } while (variants.size() < previousSize);

            var builder = getVariantBuilder(block);
            for (var entry : variants.entrySet()) {
                var condition = builder.partialState();
                for (var value : entry.getKey().entrySet()) {
                    condition = withValue(condition, value.getKey(), value.getValue());
                }
                Variant variant = entry.getValue();
                ModelFile model = variant.model() == null ? models().getExistingFile(modLoc("block/empty")) : modelFile.apply(variant.model());
                condition.addModels(configured(model, 0, variant.rotation()));
            }
        }

        private static <T extends Comparable<T>> PartialBlockstate withValue(PartialBlockstate condition, Property<T> property, Comparable<?> value) {
            return condition.with(property, property.getValueClass().cast(value));
        }

        private void wasteBins() {
            for (String id : WASTE_BINS) {
                var bin = (MultiBlock) block(id);
                appliance(id, "street", id.equals("station_recycling_cabinet") ? null : id, state -> {
                    String name = bin instanceof LiddedBinBlock ? id + state.getValue(LiddedBinBlock.LID).modelSuffix()
                            : state.getValue(OpenBinBlock.FILLED) ? id + "_filled" : id;
                    if (bin.w == 1 && bin.h == 1) return name;
                    int col = bin.colOf(state), row = MultiBlock.rowOf(state);
                    return col < bin.w && row < bin.h ? name + cellSuffix(col, row) : null;
                });
            }
            var frame = existing("street", "street_bin_sorted");
            var contents = existing("street", "street_bin_contents");
            var sorted = getMultipartBuilder(block("street_bin_sorted"));
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                int rotation = Shape.rotY(facing);
                sorted.part().modelFile(frame).rotationY(rotation).addModel()
                        .condition(HorizontalDirectionalBlock.FACING, facing).end();
                sorted.part().modelFile(contents).rotationY(rotation).addModel()
                        .condition(HorizontalDirectionalBlock.FACING, facing).condition(OpenBinBlock.FILLED, true).end();
            }
            frontItem("street_bin_sorted", frame);
        }

        private ModelFile worldModel(String family, String model) {
            if (model.contains("_cell_") || model.equals("street_light_head_lit") || model.endsWith("_supported")
                    || model.endsWith("_emissive") || model.equals("green_mesh_gate_open") || model.endsWith("_cutout")
                    || model.endsWith("_faces") || model.endsWith("_active") || model.contains("_hang_") || model.startsWith("dining_table_join_")
                    || model.endsWith("_join_arm") || model.endsWith("_large")
                    || model.endsWith("_smooth_top") || model.endsWith("_joined_bar") || model.contains("_flush") || model.contains("_depth_")
                    || model.startsWith("garbage_station_") && (model.endsWith("_empty") || model.endsWith("_filled"))
                    || model.endsWith("_meeting_stile") || model.endsWith("_post_only")
                    || model.startsWith("tram_station_name_sign_hanging_") || model.endsWith("_portal")
                    || model.startsWith("elevator_cabin_")
                    || model.startsWith("television_3x2_") || model.startsWith("television_wall_3x2_")
                    || model.endsWith("_mounted") && (model.startsWith("bus_") || model.equals("konbini_facade_trim_mounted"))
                    || model.endsWith("_open") && (model.startsWith("washing_machine") || model.equals("toilet_open"))
                    || model.startsWith("bus_stop_shelter_") && model.endsWith("_tall")
                    || BusShelterBlock.moduleColumn(model.replaceFirst("_r[0-2]$", "")) >= 0
                    || model.startsWith("bathtub_") && model.endsWith("_empty"))
                return new ModelFile.UncheckedModelFile(modLoc("block/" + family + "/" + model));
            return existing(family, model);
        }

        private ModelFile redRailModel(String name) {
            if (name.contains("_join_") || name.endsWith("_center") || name.endsWith("_right") && !name.equals("rail_red_end_right")) {
                return new ModelFile.UncheckedModelFile(modLoc("block/rail_red/" + name));
            }
            return existing("rail_red", name);
        }

        private void heiseiFuturism() {
            String folder = "heisei_futurism/cube";
            for (String id : java.util.List.of("aero_bubble_chair", "aero_drop_chair")) {
                var chair = (AeroChairBlock) block(id);
                getVariantBuilder(chair).forAllStates(state -> {
                    String model = id + state.getValue(Props.AERO_COLOR).suffix(chair.defaultColor());
                    return configured(existing(folder, model), 0, Shape.rotY(state.getValue(HorizontalDirectionalBlock.FACING)));
                });
                frontItem(id, existing(folder, id));
            }
            jellyPartition(folder);
            frontItem("aero_jelly_glass", existing(folder, "aero_jelly_glass_panel"));
            for (String id : SamidareContent.AURORA_GLASS) {
                var pane = getMultipartBuilder(block(id));
                pane.part().modelFile(existing(folder, id + "_post")).addModel().end();
                for (Direction side : Direction.Plane.HORIZONTAL) {
                    for (boolean joined : new boolean[]{false, true}) {
                        var model = existing(folder, id + (joined ? "_side" : "_end"));
                        pane.part().modelFile(model).rotationY(Shape.rotY(side)).addModel()
                                .condition(PipeBlock.PROPERTY_BY_DIRECTION.get(side), joined).end();
                    }
                }
                frontItem(id, existing(folder, id + "_item"));
            }
            for (String id : List.of("aero_bar", "aero_bar_corner")) {
                var bar = (AeroBarBlock) block(id);
                facingArt(folder, id, bar::model);
            }
            var aquarium = (AeroAquariumBlock) block("aero_aquarium");
            facingArt(folder, "aero_aquarium", aquarium::model);
            facingArt(folder, "aero_jellyfish_lamp", state -> state.getValue(BlockStateProperties.LIT)
                    ? "aero_jellyfish_lamp" : "aero_jellyfish_lamp_off");
            facingArt(folder, "aero_soda_glass", state -> "aero_soda_glass");
            for (String id : List.of("aero_jelly_glass_brick", "aero_microcement")) {
                var model = existing(folder, id);
                simpleBlock(block(id), model);
                frontItem(id, model);
            }
            for (String id : SamidareContent.AERO_RIBBON_TILES) facingArt(folder, id, state -> id);
        }

        private void jellyPartition(String folder) {
            var parts = getMultipartBuilder(block("aero_jelly_glass"));
            String partition = folder + "/jelly_partition";
            for (Props.AeroColor color : Props.AeroColor.values()) {
                String suffix = color.suffix(Props.AeroColor.BLUE);
                for (Direction facing : List.of(Direction.NORTH, Direction.EAST)) {
                    int yaw = Shape.rotY(facing);
                    parts.part().modelFile(existing(partition, "body" + suffix)).rotationY(yaw).addModel()
                            .condition(Props.AERO_COLOR, color)
                            .condition(HorizontalDirectionalBlock.FACING, facing, facing.getOpposite()).end();
                    for (boolean joined : new boolean[]{false, true}) {
                        String joinSuffix = joined ? "_joint" : "";
                        parts.part().modelFile(existing(partition, "top" + joinSuffix + suffix)).rotationY(yaw).addModel()
                                .condition(Props.AERO_COLOR, color).condition(AeroJellyGlassBlock.UP, joined)
                                .condition(HorizontalDirectionalBlock.FACING, facing, facing.getOpposite()).end();
                        parts.part().modelFile(existing(partition, "bottom" + joinSuffix + suffix)).rotationY(yaw).addModel()
                                .condition(Props.AERO_COLOR, color).condition(AeroJellyGlassBlock.DOWN, joined)
                                .condition(HorizontalDirectionalBlock.FACING, facing, facing.getOpposite()).end();
                    }
                }
            }
        }

        private void facingArt(String folder, String id, Function<BlockState, String> modelName) {
            Block target = block(id);
            getVariantBuilder(target).forAllStates(state -> configured(existing(folder, modelName.apply(state)),
                    0, Shape.rotY(state.getValue(HorizontalDirectionalBlock.FACING))));
            frontItem(id, existing(folder, modelName.apply(target.defaultBlockState())));
        }

        private void frontItem(String id, ModelFile model) {
            boolean paving = id.startsWith("paving_") || id.startsWith("aero_ribbon_") || id.equals("aero_microcement");
            float pitch = paving ? 30 : 12;
            float yaw = paving ? 225 : 159;
            guiItem(id, model, pitch, yaw, art.fit(model.getLocation(), pitch, yaw));
        }

        private void guiItem(String id, ModelFile model, float pitch, float yaw, ModelAdaptations.Gui fit) {
            if (art.hasModel(modLoc("item/" + id))) return;
            var transforms = itemModels().getBuilder(id).parent(model).transforms();
            transforms.transform(ItemDisplayContext.GUI).rotation(pitch, yaw, 0)
                    .translation(fit.x(), fit.y(), 0).scale(fit.scale()).end();
            float handScale = Math.clamp(fit.scale() * .62f, .13f, .38f);
            if (id.startsWith("vending_") || id.equals("dumpster_green") || id.equals("konbini_cup_recycler")
                    || id.equals("station_recycling_cabinet")) handScale = Math.min(handScale, .17f);
            for (ItemDisplayContext hand : HANDS) {
                transforms.transform(hand).rotation(0, yaw, 0).translation(0, 1, 0).scale(handScale).end();
            }
        }

        private ModelFile existing(String folder, String name) {
            return models().getExistingFile(modLoc("block/" + folder + "/" + name));
        }

        private static ConfiguredModel[] configured(ModelFile model, int x, int y) {
            return ConfiguredModel.builder().modelFile(model).rotationX(x).rotationY(y).build();
        }

        private static String cellModel(BlockState state, String source, int width) {
            int col = ((MultiBlock) state.getBlock()).colOf(state), row = MultiBlock.rowOf(state);
            return col < width && row < 2 ? source + cellSuffix(col, row) : null;
        }

    }

    private static final String[][] NAMES = {
            {MOD_DESCRIPTION,
                    "五月雨是为创造模式打造的日本现代建筑模组。使用道路、轨道与静态列车、便利店、住宅、家具和城市设施搭建街区，还可编辑站名牌、招牌与电子看板。",
                    "五月雨は、クリエイティブモードで現代日本の街並みを作るための建築MODです。道路・線路・静態展示用の車両、コンビニ、住宅、家具や街の設備を収録し、駅名標・看板・電光掲示板の内容も編集できます。",
                    "Samidare is a creative-mode building mod for modern Japanese streets and interiors. Build neighborhoods with roads, tracks, static trains, convenience stores, housing, furniture, and street fixtures. Customize station signs, storefront lettering, and digital displays."},
            {"konbini_shelf", "便利店货架", "コンビニ陳列棚", "Convenience Store Shelf"},
            {"konbini_cooler", "便利店冷柜", "コンビニ冷蔵棚", "Convenience Store Cooler"},
            {"konbini_counter", "便利店柜台", "コンビニカウンター", "Convenience Store Counter"},
            {"konbini_auto_door", "便利店自动门", "コンビニ自動ドア", "Convenience Store Automatic Door"},
            {"konbini_sliding_door", "便利店推拉门", "コンビニ引き戸", "Convenience Store Sliding Door"},
            {"konbini_swing_door", "便利店平开门", "コンビニ開き戸", "Convenience Store Hinged Door"},
            {"konbini_window", "便利店橱窗", "コンビニ窓", "Convenience Store Window"},
            {"konbini_fascia", "便利店门头", "コンビニ帯看板", "Convenience Store Fascia"},
            {"konbini_fascia_logo", "带标便利店门头", "ロゴ付きコンビニ帯看板", "Logo Fascia"},
            {"konbini_register", "便利店收银机", "コンビニレジ", "Cash Register"},
            {"konbini_hot_case", "便利店保温柜", "ホットケース", "Hot Food Case"},
            {"konbini_oden", "关东煮柜", "おでんケース", "Oden Case"},
            {"vending_drink_1x2", "窄型饮料贩卖机", "小型飲料自販機", "Narrow Drink Vending Machine"},
            {"vending_coffee_1x2", "咖啡贩卖机", "コーヒー自販機", "Coffee Vending Machine"},
            {"vending_drink_2x2", "宽型饮料贩卖机", "大型飲料自販機", "Wide Drink Vending Machine"},
            {"vending_snack_2x2", "零食贩卖机", "菓子自販機", "Snack Vending Machine"},
            {"rail_red_straight", "红色双管扶手", "赤い二段手すり", "Red Double Rail"},
            {"rail_red_ramp", "红色双管扶手斜段", "赤い二段手すり・傾斜", "Red Double Rail Ramp"},
            {"rail_red_end_left", "红色双管扶手左端", "赤い二段手すり・左端", "Red Double Rail Left End"},
            {"rail_red_end_right", "红色双管扶手右端", "赤い二段手すり・右端", "Red Double Rail Right End"},
            {"street_light_base", "路灯基座", "街灯基部", "Street Light Base"},
            {"street_light_pole", "路灯立杆", "街灯支柱", "Street Light Pole"},
            {"street_light_head", "路灯灯头", "街灯灯具", "Street Light Head"},
            {"street_guardrail", "街道护栏", "街路柵", "Street Guardrail"},
            {"street_bin_sorted", "街头分类垃圾箱", "街頭分別ごみ箱", "Street Recycling Bin"},
            {"dumpster_green", "后巷大型垃圾箱", "大型ダストボックス", "Alley Dumpster"},
            {"wastebasket_plastic_mesh", "塑料网格纸篓", "プラスチック製メッシュくず入れ", "Plastic Mesh Wastebasket"},
            {"trash_can_galvanized", "老式镀锌铁皮垃圾桶", "レトロなトタン製ごみ箱", "Vintage Galvanized Trash Can"},
            {"trash_can_stainless", "细长不锈钢垃圾桶", "スリムステンレスごみ箱", "Slim Stainless Steel Trash Can"},
            {"recycling_bin_bottles", "自贩机旁瓶罐回收桶", "自販機用ボトル・缶回収箱", "Vending Bottle and Can Bin"},
            {"konbini_cup_recycler", "便利店杯具回收柜", "コンビニ用カップ回収台", "Convenience Store Cup Recycler"},
            {"station_recycling_cabinet", "车站嵌墙分类柜", "駅の壁埋め込み分別ボックス", "Station Wall Recycling Cabinet"},
            {"park_litter_bin", "公园带雨帽敞口桶", "屋根付き公園ごみ箱", "Park Litter Bin with Rain Cap"},
            {"school_paper_recycling_bin", "教室纸类回收箱", "教室用古紙回収箱", "Classroom Paper Recycling Bin"},
            {"clinic_pedal_bin", "诊所脚踏垃圾桶", "診療所用ペダル式ごみ箱", "Clinic Pedal Bin"},
            {"shop_wheelie_bin", "商铺后巷带轮垃圾桶", "店舗裏用キャスター付きごみ箱", "Shop Wheelie Bin"},
            {"restroom_wall_bin", "洗手间壁挂垃圾箱", "洗面所用壁掛けごみ箱", "Restroom Wall Bin"},
            {"postbox_red_pillar", "红色立式邮筒", "赤い郵便ポスト", "Red Pillar Postbox"},
            {"postbox_red_small", "小型红色邮筒", "小型赤ポスト", "Small Red Postbox"},
            {"paving_asphalt", "沥青路面", "アスファルト舗装", "Asphalt Paving"},
            {"paving_kerb", "倒角路缘砖", "面取り縁石", "Chamfered Kerb"},
            {"paving_kerb_ramp", "路缘降坡", "縁石スロープ", "Kerb Ramp"},
            {"manhole_cover", "检修井", "マンホール", "Manhole"},
            {"storm_drain_inlet", "雨水口", "雨水桝", "Storm Drain Inlet"},
            {"paving_tactile_guide", "盲道导向砖", "線状ブロック", "Directional Tactile Paving"},
            {"paving_tactile_warning", "盲道警示砖", "点状ブロック", "Warning Tactile Paving"},
            {"shop_signboard", "可写店铺招牌", "編集できる店舗看板", "Editable Shop Sign"},
            {"blackboard_wall_panel", "贴墙黑板", "壁掛け黒板パネル", "Wall Blackboard Panel"},
            {"whiteboard_wall_panel", "贴墙白板", "壁掛け白板パネル", "Wall Whiteboard Panel"},
            {"blackboard_standing", "立式黑板", "スタンド黒板", "Standing Blackboard"},
            {"whiteboard_standing", "立式白板", "スタンド白板", "Standing Whiteboard"},
            {"tab/building_materials", "五月雨 - 建筑材料", "五月雨 - 建材", "Samidare - Building Materials"},
            {"tab/structure_exterior", "五月雨 - 结构外立面", "五月雨 - 構造・外装", "Samidare - Structure and Exterior"},
            {"tab/housing", "五月雨 - 住宅公寓", "五月雨 - 住宅", "Samidare - Housing"},
            {"tab/furniture", "五月雨 - 家具生活", "五月雨 - 家具", "Samidare - Furniture"},
            {"tab/kitchen_bath_appliances", "五月雨 - 厨卫电器", "五月雨 - キッチン・水回り", "Samidare - Kitchen and Bath"},
            {"tab/electronics", "五月雨 - 数码设备", "五月雨 - 電子機器", "Samidare - Electronics"},
            {"tab/rail_trams", "五月雨 - 轨道电车", "五月雨 - 路面電車", "Samidare - Trams"},
            {"tab/parks_sports", "五月雨 - 公园体育", "五月雨 - 公園・スポーツ", "Samidare - Parks and Sports"},
            {"tab/medical_safety", "五月雨 - 医院警消", "五月雨 - 医療・警察・消防", "Samidare - Medical and Public Safety"},
            {"tab/interior_finishes", "五月雨 - 室内装修", "五月雨 - 内装", "Samidare - Interior Finishes"},
            {"tab/lighting_electrical", "五月雨 - 灯具电气", "五月雨 - 照明・電気", "Samidare - Lighting and Electrical"},
            {"tab/roads_traffic", "五月雨 - 道路交通", "五月雨 - 道路交通", "Samidare - Roads and Traffic"},
            {"tab/municipal", "五月雨 - 市政公用", "五月雨 - 公共設備", "Samidare - Municipal"},
            {"tab/industrial", "五月雨 - 工业工务", "五月雨 - 工事・工業", "Samidare - Industry and Works"},
            {"tab/commerce", "五月雨 - 商业服务", "五月雨 - 商業施設", "Samidare - Commerce"},
            {"tab/schools", "五月雨 - 学校校园", "五月雨 - 学校", "Samidare - Schools"},
            {"tab/signage", "五月雨 - 标识文字", "五月雨 - 看板・文字", "Samidare - Signage"},
            {"tab/heisei_futurism", "五月雨 - 平成近未来", "五月雨 - 平成の近未来", "Samidare - Heisei Futurism"},
            {"aero_bubble_chair", "气泡椅", "バブルチェア", "Bubble Chair"},
            {"aero_drop_chair", "水滴椅", "ウォータードロップチェア", "Water Drop Chair"},
            {"aero_jelly_glass", "果冻玻璃隔断", "ジェリーガラス間仕切り", "Jelly Glass Partition"},
            {"aero_aurora_glass", "虹彩极光玻璃板", "虹色オーロラガラス板", "Rainbow Aurora Glass Pane"},
            {"aero_aurora_glass_blue_lavender", "青蓝淡紫极光玻璃板", "青紫オーロラガラス板", "Cyan–Lavender Aurora Glass Pane"},
            {"aero_bar", "水景吧台", "アクアカウンター", "Aqua Bar Counter"},
            {"aero_bar_corner", "水景吧台转角", "アクアカウンターのコーナー", "Aqua Bar Counter Corner"},
            {"aero_jellyfish_lamp", "水母灯", "クラゲランプ", "Jellyfish Lamp"},
            {"aero_aquarium", "桌面鱼缸", "卓上水槽", "Tabletop Aquarium"},
            {"aero_soda_glass", "蓝汽水杯", "ブルーソーダグラス", "Blue Soda Glass"},
            {"aero_jelly_glass_brick", "果冻玻璃砖", "ジェリーガラスブロック", "Jelly Glass Brick"},
            {"aero_microcement", "微水泥地砖", "マイクロセメントタイル", "Microcement Tile"},
            {"aero_ribbon_straight", "流线地砖（直线）", "流水ラインタイル（直線）", "Ribbon Floor Tile (Straight)"},
            {"aero_ribbon_end", "流线地砖（收尾）", "流水ラインタイル（端部）", "Ribbon Floor Tile (End)"},
            {"aero_ribbon_arc_00", "流线地砖（弧线左上）", "流水ラインタイル（曲線・左上）", "Ribbon Floor Tile (Curve Top Left)"},
            {"aero_ribbon_arc_01", "流线地砖（弧线右上）", "流水ラインタイル（曲線・右上）", "Ribbon Floor Tile (Curve Top Right)"},
            {"aero_ribbon_arc_10", "流线地砖（弧线左下）", "流水ラインタイル（曲線・左下）", "Ribbon Floor Tile (Curve Bottom Left)"},
            {"aero_ribbon_arc_11", "流线地砖（弧线右下）", "流水ラインタイル（曲線・右下）", "Ribbon Floor Tile (Curve Bottom Right)"},
            {"samidare.board.not_rect", "板面必须组成完整矩形。", "板面を長方形にしてください。", "The board must form a complete rectangle."},
            {"samidare.board.even", "两格高的招牌须为偶数列。", "高さ2の看板は偶数列が必要です。", "Two-high signs need an even number of columns."},
            {"samidare.board.too_long", "文字超过板面限制。", "板面の文字数制限を超えています。", "The text exceeds the board limit."},
            {"samidare.board.invalid", "文字或样式设置无效。", "文字または書式が無効です。", "Invalid text or styling."},
            {"screen.samidare.board", "编辑板面", "板面を編集", "Edit Board"},
            {"message.samidare.door_locked", "已上锁", "施錠しました", "Locked"},
            {"message.samidare.door_unlocked", "已解锁", "解錠しました", "Unlocked"},
            {"message.samidare.signal_wait", "请稍候，即将变为绿灯", "おまちください", "Please wait for the signal"},
            {"message.samidare.signal_control.on", "信号控制箱：红石输出开启", "信号制御機：出力オン", "Signal controller: output on"},
            {"message.samidare.signal_control.off", "信号控制箱：红石输出关闭", "信号制御機：出力オフ", "Signal controller: output off"},
            {"message.samidare.signal_control.pulse", "发出了一次红石脉冲", "レッドストーン信号を送りました", "Redstone pulse sent"},
            {"message.samidare.signal_control.wired", "红石模式：有信号亮绿灯，无信号亮红灯", "レッドストーン制御：入力で青、入力なしで赤", "Wired mode: power gives green; no power gives red"},
            {"message.samidare.signal_control.automatic", "已恢复定时模式", "時差式の自動運転に戻しました", "Automatic cycle restored"},
            {"message.samidare.parking_control.wired", "道闸改由红石控制：通电抬杆", "レッドストーン制御：入力で開く", "Barrier switched to redstone control: powered opens it"},
            {"message.samidare.parking_control.manual", "道闸已恢复手动开关", "手動操作に戻しました", "Manual barrier control restored"},
            {"message.samidare.shrine.old_tie", "这张是旧版的装饰签，没有保存签文。", "古い飾りのおみくじです。文面の記録はありません。", "This is an older decorative slip without saved text."},
            {"message.samidare.wall_source.auto", "取材：自动", "壁材：自動", "Wall material: automatic"},
            {"message.samidare.wall_source.left", "取材：正面看左侧", "壁材：正面から左", "Wall material: left as seen from the front"},
            {"message.samidare.wall_source.right", "取材：正面看右侧", "壁材：正面から右", "Wall material: right as seen from the front"},
            {"message.samidare.wall_source.below", "取材：下方", "壁材：下", "Wall material: below"},
            {"message.samidare.wall_source.above", "取材：上方", "壁材：上", "Wall material: above"},
            {"message.samidare.wall_source.native", "取材：保留原材质", "壁材：既定の素材", "Wall material: original finish"},
            {"tooltip.samidare.tree_prune", "潜行时用剪刀右键，可修剪单格树冠，不会拆掉整棵树。", "ハサミを持ち、スニーク右クリックで枝葉を一マスずつ剪定。", "Sneak-use shears to prune one canopy cell without taking down the tree."},
            {"tooltip.samidare.mark_edge_fit", "邻近斑马线时，优先选择能接上的纹样。潜行放置不吸附。", "横断歩道の隣では縞を合わせる。スニーク設置で吸着しない。", "Placement aligns matching crosswalk stripes. Sneak-place to bypass alignment."},
            {"tooltip.samidare.barrier_visual", "杆臂是演出，不拦实体；机身有碰撞。", "遮断桿は演出用で通行を妨げない。本体には当たり判定。", "The arm is visual only. The housing has collision."},
            {"tooltip.samidare.parking_control", "右键开关。空手潜行右键切换手动或红石控制。", "右クリックで開閉。素手でスニーク右クリックして手動とレッドストーンを切替。", "Use to open or close. Sneak-use with an empty hand to toggle wired control."},
            {"tooltip.samidare.signal_button", "右键发出一秒的红石脉冲；要控制信号灯，请接红石线路。", "右クリックで1秒間出力。信号機との接続には配線が必要。", "Use for a one-second pulse. Wire it to a signal to control its lamp."},
            {"tooltip.samidare.signal_controller", "右键保持或停止红石输出。自行布线控制信号灯。", "右クリックで持続出力をオン／オフ。信号機へ配線して使用。", "Use to toggle a sustained redstone output. Connect it to signals with wiring."},
            {"tooltip.samidare.signal_wired", "默认定时。手持红石右键切换模式；红石模式通电亮绿灯。", "通常は時間制御。レッドストーンを持って右クリックすると入力制御に切替。", "Cycles by default. Use redstone dust to switch modes; wired signals turn green when powered."},
            {"tooltip.samidare.vending_display_only", "可换涂装；这台贩卖机不出售物品。", "色替え可能。商品の購入はできません。", "Recolorable display vending machine; it does not sell items."},
            {"terminal.samidare.placed_wrong_direction", "方块已经放到位，但正面应该朝%s。", "位置は合っています。正面を%sに向けてください。", "The position is right, but the front should face %s."},
            {"terminal.samidare.placed_wrong_height", "方块对了，但标高不对。对准上一段的端面放置。", "部材は合っていますが、高さが違います。前の部材の端を狙ってください。", "The piece is right, but its height is off. Aim at the adjoining end."},
            {"create.bogey.style.enoden", "江之电", "江ノ電", "Enoden"},
            {"create.bogey.style.n700s", "N700S", "N700S", "N700S"},
            {"block.samidare.bogey_enoden", "江之电转向架", "江ノ電台車", "Enoden Bogey"},
            {"block.samidare.bogey_n700s", "N700S 转向架", "N700S台車", "N700S Bogey"},
            {"block.samidare.bogey_enoden_static", "江之电转向架", "江ノ電台車", "Enoden Bogey"},
            {"block.samidare.bogey_n700s_static", "N700S 转向架", "N700S台車", "N700S Bogey"},
            {"item.samidare.train_placer_enoden2000", "江之电2000型列车放置器", "江ノ電2000形車両設置ツール", "Enoden 2000 Train Placer"},
            {"item.samidare.train_placer_n700s", "N700S 列车放置器", "N700S車両設置ツール", "N700S Train Placer"},
            {"item.samidare.train_placer_toden", "都电8800型列车放置器", "都電8800形車両設置ツール", "Toden 8800 Train Placer"},
            {"item.samidare.train_placer_hiroden", "广电800型列车放置器", "広電800形車両設置ツール", "Hiroden 800 Train Placer"},
            {"item.samidare.train_placer_hankai", "阪堺モ701型列车放置器", "阪堺モ701形車両設置ツール", "Hankai Mo 701 Train Placer"},
            {"item.samidare.train_placer_s0", "新干线0系列车放置器", "新幹線0系車両設置ツール", "Shinkansen Series 0 Train Placer"},
            {"item.samidare.train_placer.instructions", "面对列车延伸方向，对空地顶部或直线轨道右键", "車両を伸ばす方向を向き、地面の上面か直線の線路を右クリック", "Face along the train's length and right-click open ground or straight track"},
            {"item.samidare.train_placer.straight", "请使用水平直线轨道", "水平で直線の線路に使ってください", "Use a straight, level track"},
            {"item.samidare.train_placer.blocked", "列车在 %s 处被挡住了", "車両が %s で塞がれています", "The train is obstructed at %s"},
            {"item.samidare.train_placer.missing", "无法读取这款列车的结构", "この車両の構造を読み込めません", "The train template could not be loaded"},
            {"item.samidare.train_placer.step_back", "请站到列车占用范围外再放置", "車両を設置する範囲の外に出てください", "Stand clear of the train before placing it"},
            {"item.samidare.train_placer.outside", "%s 未加载或不在可放置范围内", "%s は未読み込み、または設置範囲外です", "%s is unloaded or outside the area you can build in"},
            {"item.samidare.train_placer.placed", "列车已放置", "車両を設置しました", "Train placed"},
            {"screen.samidare.sign_text", "编辑招牌文字", "看板の文字を編集", "Edit Sign Text"},
            {"custom_direction_board_2x1", "自定义路口方向牌（2×1）", "編集できる方面案内標識（2×1）", "Editable Direction Board (2×1)"},
            {"custom_direction_board_2x2", "自定义路口方向牌（2×2）", "編集できる方面案内標識（2×2）", "Editable Direction Board (2×2)"},
            {"custom_direction_board_3x1", "自定义路口方向牌（3×1）", "編集できる方面案内標識（3×1）", "Editable Direction Board (3×1)"},
            {"custom_direction_board_3x2", "自定义路口方向牌（3×2）", "編集できる方面案内標識（3×2）", "Editable Direction Board (3×2)"},
            {"custom_direction_board_3x3", "自定义路口方向牌（3×3）", "編集できる方面案内標識（3×3）", "Editable Direction Board (3×3)"},
            {"screen.samidare.direction_board", "编辑路口方向牌（%s×%s）", "方面案内標識を編集（%s×%s）", "Edit Direction Board (%s×%s)"},
            {"screen.samidare.direction_board.primary", "地名 / 主标题", "地名・見出し", "Destination / main text"},
            {"screen.samidare.direction_board.secondary", "主文字第二行（选填）", "行先の2行目（任意）", "Destination line 2 (optional)"},
            {"screen.samidare.direction_board.english", "英文副行", "英語表記", "English subtitle"},
            {"screen.samidare.direction_board.arrow", "方向箭头", "方向矢印", "Arrow"},
            {"screen.samidare.direction_board.none", "隐藏箭头", "矢印なし", "No arrow"},
            {"screen.samidare.direction_board.forward", "直行", "直進", "Straight ahead"},
            {"screen.samidare.direction_board.forward_left", "左前方", "左前方", "Ahead left"},
            {"screen.samidare.direction_board.forward_right", "右前方", "右前方", "Ahead right"},
            {"screen.samidare.direction_board.left", "左", "左", "Left"},
            {"screen.samidare.direction_board.right", "右", "右", "Right"},
            {"screen.samidare.direction_board.back", "后方", "後方", "Back"},
            {"screen.samidare.direction_board.back_left", "左后方", "左後方", "Back left"},
            {"screen.samidare.direction_board.back_right", "右后方", "右後方", "Back right"},
            {"screen.samidare.direction_board.changed", "牌面已更新，请重新右键编辑", "標識が更新されました。右クリックして開き直してください", "The board changed. Right-click it to open the editor again"},
            {"tooltip.samidare.direction_board.mount", "点墙面或横梁安装，牌面从点击格向右、向上展开", "壁面または梁に取り付け、クリックしたマスから右と上に展開", "Attach to a wall or beam. The board extends right and up from the clicked block"},
            {"tooltip.samidare.direction_board.edit", "空手右键编辑地名、英文与方向箭头", "素手で右クリックして地名・英語表記・方向矢印を編集", "Right-click with an empty hand to edit the destination, English text and arrow"},
            {"shibuya_screen", "LED 拼接显示屏", "LEDビジョン", "LED Video Wall"},
            {"screen.samidare.screen", "大屏设置", "大型ビジョン設定", "Screen Settings"},
            {"screen.samidare.screen.browse", "选择图片…", "画像を選択…", "Browse…"},
            {"screen.samidare.screen.precision", "像素精度：%s/格", "画素精度：%s/ブロック", "Precision: %s px/block"},
            {"screen.samidare.screen.fit.0", "拉伸", "引き伸ばし", "Stretch"},
            {"screen.samidare.screen.fit.1", "填充", "塗りつぶし", "Fill"},
            {"screen.samidare.screen.fit.2", "原比例", "元の比率", "Original Ratio"},
            {"screen.samidare.screen.clear", "清除图片", "画像を消去", "Clear Image"},
            {"screen.samidare.screen.preset", "预设图：%s", "プリセット：%s", "Preset: %s"},
            {"screen.samidare.screen.cleared", "已清除，点完成生效", "消去しました（完了で適用）", "Cleared, press Done to apply"},
            {"screen.samidare.screen.too_large", "图片超过 2MB", "画像が 2MB を超えています", "Image exceeds 2 MB"},
            {"screen.samidare.screen.bad_image", "无法读取图片（仅支持 PNG/JPEG）", "画像を読み込めません（PNG/JPEG のみ）", "Cannot read image (PNG/JPEG only)"},
            {"screen.samidare.screen.size", "屏幕尺寸：%s×%s", "画面サイズ：%s×%s", "Screen size: %s×%s"},
            {"screen.samidare.screen.incomplete", "屏幕不是完整矩形，图片不会显示", "画面が長方形ではないため表示されません", "Screen is not a full rectangle; image hidden"},
            {"message.samidare.screen_bad_image", "大屏图片上传失败", "画像のアップロードに失敗しました", "Screen image upload failed"},
            {"message.samidare.door_is_locked","门已上锁（潜行右键解锁）", "鍵がかかっています（スニーク右クリックで解錠）", "Locked (sneak + right-click to unlock)"},
            {"screen.samidare.station", "编辑电车站名牌", "電停駅名標を編集", "Edit Tram Station Sign"},
            {"screen.samidare.station.kana", "本站假名", "駅名（かな）", "Station name (kana)"},
            {"screen.samidare.station.kanji", "本站汉字", "駅名（漢字）", "Station name (kanji)"},
            {"screen.samidare.station.romaji", "本站罗马音", "駅名（ローマ字）", "Station name (romaji)"},
            {"screen.samidare.station.left", "正面左侧邻站", "正面左側の隣駅", "Left station (front)"},
            {"screen.samidare.station.right", "正面右侧邻站", "正面右側の隣駅", "Right station (front)"},
            {"screen.samidare.board.background_on", "背景：开", "背景：オン", "Background: On"},
            {"screen.samidare.board.background_off", "背景：关", "背景：オフ", "Background: Off"},
            {"screen.samidare.board.glow_on", "发光：开", "発光：オン", "Glow: On"},
            {"screen.samidare.board.glow_off", "发光：关", "発光：オフ", "Glow: Off"},
            {"samidare.door.slide_left", "推拉门向左开启（从正面看）", "引き戸：正面から見て左開き", "Sliding door opens left when viewed from the front"},
            {"samidare.door.slide_right", "推拉门向右开启（从正面看）", "引き戸：正面から見て右開き", "Sliding door opens right when viewed from the front"},
            {"screen.samidare.board.size", "字号：%s%%", "文字サイズ：%s%%", "Text Size: %s%%"},
            {"tooltip.samidare.offset", "Shift+空手右键：切换 居中/靠左/靠右，仅同偏移相连", "Shift+素手右クリック：中央/左寄せ/右寄せを切替（同じ位置同士のみ接続）", "Shift + empty-hand right-click: cycle center/left/right; only same offset connects"},
            {"tooltip.samidare.seawall", "自动连接；末端收于立柱；放在台阶上自动变斜坡；垂直相邻自动转角", "自動接続・端部は支柱で終端・階段上で勾配・直交で自動コーナー", "Auto-connects; ends on a post; slopes on stairs; turns corners automatically"},
            {"tooltip.samidare.ramp", "放在台阶上自动识别坡道起止段", "階段上で勾配の始点・終点を自動判定", "Detects ramp start and end on stairs automatically"},
            {"tooltip.samidare.rail_corner", "可与末端栏杆自动组成内/外转角", "端部手すりと自動で内外コーナーを形成", "Forms inner/outer corners with end rails automatically"},
            {"tooltip.samidare.connect", "自动连接相邻同类方块", "隣接する同種ブロックと自動接続", "Auto-connects to adjacent blocks of the same type"},
            {"tooltip.samidare.curtain_wall_stack", "并排或叠高自动接合。叠高后只在最下方留裙板，最上方留顶框。",
                    "横並び・縦積みで自動接続。下端に腰板、上端に上枠が付きます。",
                    "Joins side by side and when stacked. Keeps the spandrel at the bottom and the frame at the top."},
            {"tooltip.samidare.corridor_rail_join", "从两侧向外续放会沿原边线接合，只在整排两端收边。",
                    "端面から延長すると同じ位置でつながり、列の両端だけに端柱が付きます。",
                    "Extend from either end to keep the same edge. End posts appear only at the ends of the run."},
            {"tooltip.samidare.platform_wall_join", "可横向连接同类墙段和半高站台门的外端。固定墙段没有开门动作。",
                    "同種の柵やホームドアの外端に横につながる固定柵です。",
                    "Joins matching panels and the outer ends of platform gates. The wall stays fixed."},
            {"tooltip.samidare.aero_bar_join", "从吧台端面续接，直段自动收边", "カウンターの端面から延長すると直線部分の端が自動で整う", "Extend from a counter end face to join and cap straight sections automatically"},
            {"tooltip.samidare.aero_jelly_join", "并排和叠高都会自动接合，支持混色", "横並び・縦積みで自動接続。色違いも接続可能", "Joins side by side and when stacked. Colours can be mixed"},
            {"tooltip.samidare.aero_aurora_join", "玻璃板自动连接，同款的渐变延续到叠层和转角", "ガラス板は自動でつながり、同色の縦積みや角でもグラデーションが続く", "Panes connect automatically. Matching colours form a continuous gradient across stacks and corners"},
            {"tooltip.samidare.wall_vine_growth", "空手 Shift＋右键切换本段的六种长势", "素手で Shift＋右クリックして6種類の生え方を切替", "Sneak and right-click with an empty hand to cycle six growth patterns"},
            {"tooltip.samidare.aero_aquarium_contents", "空手右键循环切换有鱼、有水和空缸", "素手で右クリックして魚入り・水入り・空を切替", "Right-click with an empty hand to cycle fish, water and empty states"},
            {"tooltip.samidare.aero_ribbon_arc", "四片保持同朝向，按左上、右上、左下、右下拼成 2×2 弧线", "4 枚を同じ向きにそろえ、左上・右上・左下・右下の 2×2 に並べる", "Place all four pieces facing the same way in their 2×2 positions"},
            {"tooltip.samidare.garden_planter", "空手 Shift+右键切换空盆、带土和预植", "素手で Shift＋右クリックして空・土入り・植栽済みを切替", "Sneak and right-click with an empty hand to cycle empty, soil and planted"},
            {"tooltip.samidare.garden_tree_fit", "右键树干底部装配。空手 Shift+右键拆下", "幹の根元を右クリックして装着。素手で Shift＋右クリックして外す", "Right-click the base of a trunk to fit this piece. Sneak and right-click with an empty hand to remove it"},
            {"tooltip.samidare.torii_beam", "接在梁端会继承截面，空手 Shift+右键切换下贯和上梁", "横木の端から置くと断面を継承。素手で Shift＋右クリックして貫と笠木を切替", "Extend from a beam end to match its profile. Sneak and right-click with an empty hand to switch the beam"},
            {"tooltip.samidare.torii_tip", "从对应横梁端面放置，自动调整外挑方向", "横木の端面から設置すると、張り出す向きを自動で合わせる", "Place against a matching beam end to face outward automatically"},
            {"tooltip.samidare.mesh_snap", "从网栏端面续接，可换色混搭", "端面から続けて設置。異なる色も組み合わせ可能", "Extend from the fence end. Both colours can be joined"},
            {"tooltip.samidare.ground_litter", "同格可混叠四层，空手 Shift+右键取下最上层", "同じマスに4層まで混ぜて重ね、素手で Shift＋右クリックして上から取り除く", "Mix up to four layers in one block. Sneak and right-click with an empty hand to remove the top layer"},
            {"samidare.park.no_room", "这段横梁周围没有足够空间切换截面。", "横木の断面を切り替えるための空きがありません。", "There is not enough room to switch this beam's profile."},
            {"tooltip.samidare.connect_corner", "自动连接相邻同类方块，可转角/T字/十字", "同種と自動接続（コーナー・T字・十字対応）", "Auto-connects; supports corners, T and cross joins"},
            {"tooltip.samidare.guardrail_shift", "Shift+右键：横向平移位置", "Shift+右クリック：横方向に位置をずらす", "Shift + right-click: shift position sideways"},
            {"tooltip.samidare.cab_console", "面向驾驶座摆放。列车经机械动力车站组装后，右键接管驾驶。",
                "運転席に向けて設置。Createの駅で組み立てた列車を右クリックで運転できます。",
                "Face the driver's seat. Right-click to drive after assembling the train at a Create station."},
            {"tooltip.samidare.cone", "与路锥连杆自动连接", "コーンバーと自動接続", "Connects with cone bars automatically"},
            {"tooltip.samidare.mesh_post", "可连接围网", "フェンス網と接続可能", "Connects to mesh fences"},
            {"tooltip.samidare.mesh_transition", "用一根柱接同系列的高、低网。沿同一条直线摆放，两侧分别收边。",
                    "同じシリーズの高い網と低い網を直線でつなぎます。左右は別々に接続します。",
                    "Joins high and low fences of the same family in a straight line, matching each side independently."},
            {"tooltip.samidare.mesh_height", "在底格放置，按同系列的相邻高度接网。单格球场网叠高后只在最上层封顶",
                "下段に設置すると、同系統の網に段ごとに接続。単段ネットは積み重ねの最上段に上桟が付きます",
                "Place at the base. Matching mesh joins at each shared level. Stacked single panels cap the top row."},
            {"tooltip.samidare.kawara_wall", "潜行右键切换裸瓦、随坡衬墙和齐平墙。",
                "スニーク＋右クリックで瓦のみ・勾配下地・柱面揃えの壁を切り替え。",
                "Sneak and right-click to cycle bare tile, profiled backing and flush wall."},
            {"tooltip.samidare.roof_wall_material", "有衬墙时，墙面会自动取下方实心建材的材质。",
                "壁付きの形状では、下にある不透明な建材の仕上げに自動でそろう。",
                "In the backed form, the wall automatically matches the solid building material below."},
            {"tooltip.samidare.billboard_wall", "对准完整的墙面侧放，也可用底部支撑摆放",
                "壁面に向けて設置。床から支えることもできます",
                "Place against a full backing wall or on a supported base."},
            {"tooltip.samidare.crossing_power", "默认定时运行。空手潜行右键切换定时与红石模式",
                "初期設定は定時運転。素手でスニーク＋右クリックすると定時とレッドストーンを切り替え",
                "Cycles automatically. Sneak and right-click with an empty hand to toggle redstone control."},
            {"message.samidare.crossing.automatic", "道口设备：定时演示", "踏切設備：定時運転", "Crossing equipment: timed demonstration"},
            {"message.samidare.crossing.redstone", "道口设备：红石控制", "踏切設備：レッドストーン制御", "Crossing equipment: redstone control"},
            {"tooltip.samidare.pipe_ports", "点现有管口择向，潜行右键微调朝向",
                "既設管の継ぎ口に向けて設置。スニーク＋右クリックで向きを調整",
                "Place against a pipe port to align. Sneak and right-click to rotate."},
            {"tooltip.samidare.fascia_corner", "接在门头端部。潜行右键可旋转转角",
                "看板の端に設置。スニーク＋右クリックでコーナーを回転",
                "Extend the fascia at either end. Sneak and right-click to rotate."},
            {"tooltip.samidare.shelter_mount", "放在候车棚前侧。长椅、时刻表、站牌分别对准底层、中层和顶层",
                "待合所の正面に設置。ベンチは下段、時刻表は中段、停留所標は上段に合わせます",
                "Place in front of the shelter. Bench, timetable and sign align with the base, middle and roof rows."},
            {"tooltip.samidare.fascia_trim", "从门头正面装入，压条会对齐下方门窗框",
                "看板の正面から付けると、下のサッシ上端に揃います",
                "Fit from the front of a fascia to align with the glazing below."},
            {"tooltip.samidare.balcony_flush", "新放置时与格顶齐平，潜行右键切换安装高度",
                "新規設置では上面揃え。スニーク＋右クリックで取付高さを切り替え",
                "New placement aligns with the top of the block. Sneak and right-click to change the height."},
            {"tooltip.samidare.colour", "Shift+右键：切换颜色", "Shift+右クリック：色を切替", "Shift + right-click: cycle colour"},
            {"tooltip.samidare.parasol", "右键：撑开/收起", "右クリック：開く/閉じる", "Right-click: open/close"},
            {"tooltip.samidare.goods", "Shift+右键：切换陈列商品", "Shift+右クリック：陳列商品を切替", "Shift + right-click: cycle goods"},
            {"tooltip.samidare.open", "右键：开/关", "右クリック：開閉", "Right-click: open/close"},
            {"tooltip.samidare.open_row", "右键：整排一起开/关", "右クリック：一列まとめて開閉", "Right-click: open/close the whole row"},
            {"tooltip.samidare.hinge", "Shift+右键（关闭时）：切换开启方向", "Shift+右クリック（閉時）：開く向きを切替", "Shift + right-click while closed: switch opening side"},
            {"tooltip.samidare.lock", "Shift+右键（关闭时）：上锁/解锁", "Shift+右クリック（閉時）：施錠/解錠", "Shift + right-click while closed: lock/unlock"},
            {"tooltip.samidare.light", "Shift+右键：开/关灯", "Shift+右クリック：照明オン/オフ", "Shift + right-click: toggle light"},
            {"tooltip.samidare.auto_door", "有人靠近时自动开启", "人が近づくと自動で開く", "Opens automatically when someone approaches"},
            {"tooltip.samidare.sit", "右键：坐下", "右クリック：座る", "Right-click: sit"},
            {"tooltip.samidare.form", "Shift+右键：切换形态", "Shift+右クリック：形態を切替", "Shift + right-click: cycle form"},
            {"tooltip.samidare.notice", "右键：切换内容", "右クリック：掲示内容を切替", "Right-click: cycle content"},
            {"tooltip.samidare.noren", "Shift+右键：切换挂法", "Shift+右クリック：掛け方を切替", "Shift + right-click: cycle hanging style"},
            {"tooltip.samidare.power", "右键：开/关", "右クリック：電源オン/オフ", "Right-click: power on/off"},
            {"tooltip.samidare.fan_shift", "Shift+右键：启动或停止风扇", "Shift+右クリック：ファンのオン・オフ", "Shift + right-click: toggle the fan"},
            {"tooltip.samidare.drawer", "右键：拉开或推回抽屉", "右クリック：引き出しを開閉", "Right-click: open or close the drawer"},
            {"tooltip.samidare.fridge_door", "右键：开合所点的门", "右クリック：選んだ扉を開閉", "Right-click: open or close the selected door"},
            {"tooltip.samidare.shift_power", "Shift+右键：开关电源", "Shift+右クリック：電源オン・オフ", "Shift + right-click: toggle power"},
            {"tooltip.samidare.basin_fill", "右键：蓄水或排空", "右クリック：水を張る・抜く", "Right-click: fill or drain the basin"},
            {"tooltip.samidare.use", "右键：使用", "右クリック：使用", "Right-click: use"},
            {"tooltip.samidare.toilet", "Shift+右键：开/合马桶盖", "Shift+右クリック：便座ふたの開閉", "Shift + right-click: open/close the lid"},
            {"tooltip.samidare.bath", "Shift+右键：放水/排水", "Shift+右クリック：湯張り/排水", "Shift + right-click: fill/drain"},
            {"tooltip.samidare.sleep", "右键：睡觉", "右クリック：眠る", "Right-click: sleep"},
            {"tooltip.samidare.edit", "右键：打开编辑界面", "右クリック：編集画面を開く", "Right-click: open editor"},
            {"tooltip.samidare.sign_lit", "右键：开/关灯；Shift+右键：编辑文字", "右クリック：点灯切替／Shift+右クリック：文字を編集", "Right-click: toggle light; Shift + right-click: edit text"},
            {"tooltip.samidare.board_merge", "相邻拼接成大板面", "隣接して大きな板面に結合", "Adjacent boards merge into one"},
            {"tooltip.samidare.screen", "Shift+右键：打开设置", "Shift+右クリック：設定を開く", "Shift + right-click: open settings"},
            {"tooltip.samidare.manhole", "右键：打开/盖上", "右クリック：開閉", "Right-click: open/close"}
    };

    private static String withBackingName(String id, String name, int language) {
        if (!com.l1ght.samidare.block.RoofBlock.inheritsWall(id)) return name;
        return name + switch (language) {
            case 0 -> "（衬墙取材）";
            case 1 -> "（壁材連動）";
            default -> " (Matching Backing)";
        };
    }

    private SamidareData() {}
}
