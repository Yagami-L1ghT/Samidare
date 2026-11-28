package com.l1ght.samidare.registry;

import com.l1ght.samidare.block.Shape;
import java.util.ArrayList;
import java.util.List;

public final class TramKit {
    public static final String[][] LIVERIES = {
            {"toden", "都电8800型", "都電8800形", "Toden 8800"},
            {"hiroden", "广电800型", "広電800形", "Hiroden 800"},
            {"hankai", "阪堺モ701型", "阪堺モ701形", "Hankai Mo 701"},
            {"enoden2000", "江之电2000型", "江ノ電2000形", "Enoden 2000"}};

    private static final Object[][] PIECES = {
            {"side_skirt", "车身裙板", "車体裾板", "Side Skirt", new double[][]{Shape.b(0, 2, 0, 16, 16, 1.2), Shape.b(0, 9, 1.2, 16, 12, 16)}},
            {"side_lower", "车身腰板", "車体腰板", "Side Waist Panel", new double[][]{Shape.b(0, 0, 0, 16, 16, 1.2)}},
            {"side_window", "车窗墙", "側窓", "Side Window", new double[][]{Shape.b(0, 0, 0, 16, 16, 1.2)}},
            {"side_plain", "车身平墙", "車体平板", "Side Plain Panel", new double[][]{Shape.b(0, 0, 0, 16, 16, 1.2)}},
            {"bench", "车内长椅", "ロングシート", "Long Seat", new double[][]{Shape.b(0, 0, 14.8, 16, 16, 16), Shape.b(0, 0, 6.4, 16, 7, 14.8), Shape.b(0, 7, 13.2, 16, 13, 14.8)}},
            {"roof_side", "车顶侧边", "屋根肩", "Roof Side", new double[][]{Shape.b(0, 0, 0, 16, 6.4, 16), Shape.b(0, 6.4, 2, 16, 9.4, 16)}},
            {"front_skirt", "车头裙板", "前面裾板", "Front Skirt", new double[][]{Shape.b(0, 2, 0, 16, 16, 1.2), Shape.b(0, 9, 1.2, 16, 12, 16)}},
            {"front_lower", "车头下部", "前面腰板", "Front Lower", new double[][]{Shape.b(0, 0, 0, 16, 16, 1.2)}},
            {"front_window", "车头挡风窗", "前面窓", "Front Windshield", new double[][]{Shape.b(0, 0, 0, 16, 16, 1.2)}},
            {"front_top", "车头顶部", "前面幕板", "Front Top", new double[][]{Shape.b(0, 0, 0, 16, 6.4, 16)}}};

    public static final String[][] DOOR_NAMES = names();
    public static final List<ExportedBlocks.Asset> ASSETS = assets();

    public static boolean bench(String id) {
        return id.startsWith("tram_kit_") && id.endsWith("_bench") || id.startsWith("shinkansen_") && id.contains("_seat_");
    }

    private static String[][] names() {
        var out = new String[LIVERIES.length][];
        for (int i = 0; i < LIVERIES.length; i++) {
            String[] l = LIVERIES[i];
            out[i] = new String[]{"tram_kit_" + l[0] + "_door", l[1] + "车门", l[2] + "客用扉", l[3] + " Door"};
        }
        return out;
    }

    private static List<ExportedBlocks.Asset> assets() {
        var out = new ArrayList<ExportedBlocks.Asset>();
        for (String[] l : LIVERIES) {
            for (Object[] p : PIECES) {
                String id = "tram_kit_" + l[0] + "_" + p[0];
                out.add(new ExportedBlocks.Asset(id, l[1] + p[1], l[2] + p[2], l[3] + " " + p[3], "rail_trams", "tram", id,
                        ExportedBlocks.Style.LINE, 1, 1, 0, (double[][]) p[4]));
            }
        }
        out.add(new ExportedBlocks.Asset("tram_kit_enoden2000_gangway", "江之电2000型连接罩", "江ノ電2000形連結幌", "Enoden 2000 Gangway", "rail_trams", "tram",
                "tram_kit_enoden2000_gangway", ExportedBlocks.Style.LINE, 1, 1, 0, new double[][]{Shape.b(0, 0, 0, 16, 16, 1.6)}));
        out.add(asset("tram_kit_enoden2000_jacobs_bogie", "江之电2000型连接转向架", "江ノ電2000形連接台車", "Enoden 2000 Jacobs Bogie", ExportedBlocks.Style.SINGLE, 0, Shape.b(0, 0, 0, 16, 16, 16)));
        out.add(asset("tram_kit_floor", "电车地板", "電車床", "Tram Floor", ExportedBlocks.Style.SINGLE, 0, Shape.b(0, 9, 0, 16, 12, 16)));
        out.add(asset("tram_kit_roof_center", "电车车顶中段", "電車屋根中央", "Tram Roof Center", ExportedBlocks.Style.SINGLE, 0, Shape.b(0, 0, 0, 16, 9.4, 16)));
        out.add(asset("tram_kit_roof_ac", "电车车顶空调", "電車屋上クーラー", "Tram Roof Air Conditioner", ExportedBlocks.Style.LINE, 0, Shape.b(0, 0, 0, 16, 9.4, 16), Shape.b(1.5, 9.4, 2, 14.5, 13.4, 14)));
        out.add(asset("tram_kit_roof_pantograph", "电车受电弓", "電車パンタグラフ", "Tram Pantograph", ExportedBlocks.Style.SINGLE, 0, Shape.b(0, 0, 0, 16, 9.4, 16), Shape.b(1, 9.4, 1, 15, 12, 15)));
        out.add(asset("tram_kit_strap_light", "电车吊环与灯带", "電車吊革と室内灯", "Tram Straps and Light", ExportedBlocks.Style.LINE, 14, Shape.b(0, 15, 0, 16, 16, 16)));
        return List.copyOf(out);
    }

    private static ExportedBlocks.Asset asset(String id, String zh, String ja, String en, ExportedBlocks.Style style, int light, double[]... boxes) {
        return new ExportedBlocks.Asset(id, zh, ja, en, "rail_trams", "tram", id, style, 1, 1, light, boxes);
    }

    private TramKit() {
    }
}
