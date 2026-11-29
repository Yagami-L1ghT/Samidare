package com.l1ght.samidare.registry;

import java.util.ArrayList;
import java.util.List;

import static com.l1ght.samidare.block.Shape.b;
import static com.l1ght.samidare.registry.ExportedBlocks.Style.*;

final class AssemblyAssets {
    static final List<ExportedBlocks.Asset> ALL = build();

    private static List<ExportedBlocks.Asset> build() {
        var assets = new ArrayList<ExportedBlocks.Asset>();
        assets.add(asset("public_info_screen_wall", "壁挂公共信息屏", "壁掛け公共案内モニター", "Wall-Mounted Public Information Display",
                "municipal", "sign/screen", GRID, 2, 1, b(0, 1.1, 12.7, 16, 14.9, 16)));
        assets.add(asset("konbini_fascia_corner", "便利店门头外角", "コンビニ看板 出隅", "Convenience Store Fascia Outer Corner",
                "commerce", "konbini", SINGLE, 1, 1, b(3.5, .75, 3.5, 16, 15.25, 11.5), b(3.5, .75, 11.5, 11.5, 15.25, 16),
                b(11, .75, 11, 16, 15.25, 16)));
        assets.add(asset("konbini_fascia_end_left", "便利店门头左端盖", "コンビニ看板 左エンド", "Convenience Store Fascia Left End",
                "commerce", "konbini", SINGLE, 1, 1, b(0, .75, 3.5, 16, 15.25, 16)));
        assets.add(asset("konbini_fascia_end_right", "便利店门头右端盖", "コンビニ看板 右エンド", "Convenience Store Fascia Right End",
                "commerce", "konbini", SINGLE, 1, 1, b(0, .75, 3.5, 16, 15.25, 16)));
        assets.add(asset("konbini_facade_trim", "便利店门窗通用压条", "コンビニサッシ 見切り材", "Convenience Store Glazing Header Trim",
                "commerce", "konbini", SINGLE, 1, 1, b(0, 0, 6.5, 16, 1.15, 10.1)));
        assets.add(asset("konbini_fascia_back_panel", "便利店灯箱检修背板", "コンビニ看板 点検背板", "Convenience Store Lightbox Service Cover",
                "commerce", "konbini", SINGLE, 1, 1, b(0, .75, 14.35, 16, 15.25, 16)));
        assets.add(asset("konbini_fascia_cable_exit", "便利店灯箱出线板", "コンビニ看板 ケーブル出口", "Convenience Store Lightbox Cable Outlet",
                "commerce", "konbini", SINGLE, 1, 1, b(4.9, 0, 13.0, 11.1, 7.9, 16)));
        assets.add(asset("bus_shelter_left", "候车棚左端", "バス待合所 左端", "Bus Shelter Left End",
                "municipal", "bus", ROWS, 1, 3));
        assets.add(asset("bus_shelter_right", "候车棚右端", "バス待合所 右端", "Bus Shelter Right End",
                "municipal", "bus", ROWS, 1, 3));
        assets.add(asset("bus_shelter_bay", "候车棚连续中段", "バス待合所 連結中間", "Bus Shelter Extension Bay",
                "municipal", "bus", ROWS, 1, 3));
        assets.add(asset("bus_shelter_roof", "候车棚连铺顶板", "バス待合所 連結屋根", "Bus Shelter Roof Module",
                "municipal", "bus", SINGLE, 1, 1, b(0, 7.3, 0, 16, 11.5, 16)));
        assets.add(asset("bus_stop_timetable_arm", "候车棚时刻表臂", "バス待合所 時刻表アーム", "Shelter Timetable Bracket",
                "municipal", "bus", SINGLE, 1, 1, b(4.25, 3.1, 8.3, 11.75, 14.2, 16)));
        assets.add(asset("bus_shelter_bench", "候车棚配套长椅", "バス待合所 連結ベンチ", "Bus Shelter Bench",
                "municipal", "bus", SINGLE, 1, 1, b(0, 5.9, 7.2, 16, 7.25, 13.35),
                b(1, 0, 8.5, 2.35, 5.9, 12.6), b(13.65, 0, 8.5, 15, 5.9, 12.6)));
        assets.add(asset("bus_stop_sign_shelter", "候车棚悬挂站牌", "バス待合所 吊り下げ停留所標", "Hanging Bus Shelter Sign",
                "municipal", "bus", SINGLE, 1, 1, b(1.05, 2.6, 5.6, 14.95, 9.15, 8.15),
                b(2.18, 9.15, 5.85, 4.02, 16, 7.82), b(11.98, 9.15, 5.85, 13.82, 16, 7.82)));
        assets.add(asset("balcony_ac_plinth", "阳台齐平外机台座", "バルコニー床面揃え室外機架台", "Flush Balcony AC Plinth",
                "housing", "structure", SINGLE, 1, 1, b(0, 12, 0, 16, 16, 16)));
        assets.add(asset("ac_bracket_graphite", "石墨灰外机墙托", "チャコール室外機壁面架台", "Graphite AC Wall Bracket",
                "housing", "structure", SINGLE, 1, 1));
        assets.add(asset("wall_base_sleeve_back", "穿墙套管背口", "壁貫通スリーブ 裏口", "Wall Sleeve Rear Outlet",
                "structure_exterior", "structure", SINGLE, 1, 1, b(6.4, 6.4, 0, 9.6, 9.6, 16),
                b(5.4, 5.4, 11.84, 10.6, 10.6, 12.24), b(5.51, 5.51, 12.24, 10.49, 10.49, 13.25)));
        assets.add(asset("downpipe_horizontal_strapped", "落水管 带束带短接", "横引き樋 バンド付き短管", "Strapped Downpipe Coupler",
                "structure_exterior", "structure", SINGLE, 1, 1, b(6.4, 6.4, 0, 9.6, 9.6, 16),
                b(6.17, 6.17, 5.78, 10.05, 9.83, 10.22)));
        assets.add(asset("downpipe_horizontal_corner_reverse", "落水管 水平反向弯头", "横引き樋 逆エルボ", "Reverse Downpipe Elbow",
                "structure_exterior", "structure", SINGLE, 1, 1, b(6.4, 6.4, 0, 9.6, 9.6, 8),
                b(0, 6.1, 6.1, 9.9, 9.9, 9.9)));
        assets.add(asset("downpipe_horizontal_end", "落水管 水平封端", "横引き樋 端部キャップ", "Downpipe End Cap",
                "structure_exterior", "structure", SINGLE, 1, 1, b(6.1, 6.1, 0, 9.9, 9.9, 9.6)));
        assets.add(asset("downpipe_horizontal_reducer", "落水管 同心变径", "横引き樋 同心レデューサー", "Concentric Downpipe Reducer",
                "structure_exterior", "structure", SINGLE, 1, 1, b(6.4, 6.4, 0, 9.6, 9.6, 6.24),
                b(6.17, 6.17, 6.24, 9.83, 9.83, 8.53), b(6.86, 6.86, 8.53, 9.14, 9.14, 16)));
        assets.add(asset("downpipe_horizontal_narrow", "落水管 水平细管", "横引き樋 細径直管", "Narrow Horizontal Downpipe",
                "structure_exterior", "structure", SINGLE, 1, 1, b(6.86, 6.86, 0, 9.14, 9.14, 16)));
        assets.add(asset("downpipe_horizontal_riser", "落水管 立转横", "竪樋 横引き変換", "Downpipe Vertical-to-Horizontal Elbow",
                "structure_exterior", "structure", SINGLE, 1, 1, b(6.4, 0, 9.4, 9.6, 9.6, 12.6),
                b(6.4, 6.4, 0, 9.6, 9.6, 11)));
        assets.add(asset("curtain_wall_glass_continuous", "通高单元式玻璃幕墙", "連層ユニット式カーテンウォール", "Continuous Unitized Glass Curtain Wall",
                "structure_exterior", "structure", PANE, 1, 1));
        assets.add(asset("coffee_table_display", "高脚陈设茶几", "ディスプレイサイドテーブル", "Display Coffee Table",
                "furniture", "furniture", SINGLE, 1, 1, b(1, 15.2, 2.5, 15, 16, 13.5),
                b(1.6, 0, 3, 2.6, 15.2, 13), b(13.4, 0, 3, 14.4, 15.2, 13)));

        for (int height = 1; height <= 3; height++) {
            String prefix = switch (height) { case 1 -> "green_mesh"; case 2 -> "green_mesh_tall"; default -> "ball_net"; };
            String zh = switch (height) { case 1 -> "绿网"; case 2 -> "高绿网"; default -> "球场防护网"; };
            String ja = switch (height) { case 1 -> "緑網"; case 2 -> "背高緑網"; default -> "防球ネット"; };
            String en = switch (height) { case 1 -> "Green Mesh"; case 2 -> "Tall Green Mesh"; default -> "Ball Stop Net"; };
            String tab = height == 3 ? "parks_sports" : "roads_traffic";
            if (height > 1) {
                assets.add(asset(prefix + "_end_post", zh + "端柱", ja + "端柱", en + " End Post", tab, "fence", PANE, 1, height));
                assets.add(asset(prefix + "_corner_post", zh + "转角柱", ja + "角柱", en + " Corner Post", tab, "fence", PANE, 1, height));
            }
            assets.add(asset(prefix + "_tee_post", zh + "三通柱", ja + "三方柱", en + " Tee Post", tab, "fence", PANE, 1, height));
            assets.add(asset(prefix + "_gate_post", zh + "门接柱", ja + "門接続柱", en + " Gate Return Post", tab, "fence", PANE, 1, height));
        }
        return List.copyOf(assets);
    }

    private static ExportedBlocks.Asset asset(String id, String zh, String ja, String en, String tab, String group,
            ExportedBlocks.Style style, int width, int height, double[]... boxes) {
        return new ExportedBlocks.Asset(id, zh, ja, en, tab, group, id, style, width, height, 0, boxes);
    }

    private AssemblyAssets() {}
}
