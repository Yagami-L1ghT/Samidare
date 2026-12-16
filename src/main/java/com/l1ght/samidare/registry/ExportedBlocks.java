package com.l1ght.samidare.registry;

import com.l1ght.samidare.block.Shape;
import java.util.List;

public final class ExportedBlocks {
    public static boolean concreteJoin(String id) {
        return id.startsWith("concrete_fair_faced_wall") || id.startsWith("concrete_fair_faced_column")
                || id.startsWith("concrete_fair_faced_beam");
    }
    public enum Style { SINGLE, THIN, POWERED, LINE, CORNER, ROWS, GRID, GATE, PLANAR, PANE, CONE, PAINT, RUN_GATE, NOTICE, PARASOL, TRAM, REVOLVE }
    public record Asset(String id, String zh, String ja, String en, String tab, String family, String model,
            Style style, int width, int height, int light, double[][] boxes) {}

    private static final List<Asset> BASE = List.of(
            part("station_platform_wall", "半高站台固定墙", "ホーム半高固定柵", "Half-Height Platform Screen Wall",
                    "rail_trams", "structure", Style.LINE, 1, 1, Shape.b(0, 0, 6.4, 16, 15.45, 11.45)),
            single("concrete_fair_faced", "清水混凝土", "打放しコンクリート", "Fair-Faced Concrete", "building_materials", "concrete", "concrete_fair_faced_smooth", Shape.b(0, 0, 0, 16, 16, 16)),
            single("concrete_fair_faced_horizontal_seam", "清水混凝土横缝", "打放しコンクリート横目地", "Horizontal Seam Concrete", "building_materials", "concrete", "concrete_fair_faced_horizontal_seam", Shape.b(0, 0, 0, 16, 16, 16)),
            single("concrete_fair_faced_vertical_seam", "清水混凝土竖缝", "打放しコンクリート縦目地", "Vertical Seam Concrete", "building_materials", "concrete", "concrete_fair_faced_vertical_seam", Shape.b(0, 0, 0, 16, 16, 16)),
            single("concrete_fair_faced_floor_band", "清水混凝土层间带", "打放しコンクリート帯", "Concrete Floor Band", "building_materials", "concrete", "concrete_fair_faced_floor_band", Shape.b(0, 0, 0, 16, 16, 16)),
            single("concrete_fair_faced_patched", "修补清水混凝土", "補修打放しコンクリート", "Patched Concrete", "building_materials", "concrete", "concrete_fair_faced_patched", Shape.b(0, 0, 0, 16, 16, 16)),
            single("concrete_fair_faced_stained", "污渍清水混凝土", "汚れ打放しコンクリート", "Stained Concrete", "building_materials", "concrete", "concrete_fair_faced_stained", Shape.b(0, 0, 0, 16, 16, 16)),
            single("concrete_fair_faced_rain_streaked", "雨痕清水混凝土", "雨だれ打放しコンクリート", "Rain-Streaked Concrete", "building_materials", "concrete", "concrete_fair_faced_rain_streaked", Shape.b(0, 0, 0, 16, 16, 16)),
            single("concrete_fair_faced_tie_hole_panel", "清水混凝土拉杆孔板", "セパ穴コンクリート板", "Tie-Hole Concrete Panel", "building_materials", "concrete", "concrete_fair_faced_tie_hole_panel", Shape.b(0, 0, 0, 16, 16, 16)),
            single("concrete_fair_faced_wall", "清水混凝土墙", "打放しコンクリート壁", "Fair-Faced Concrete Wall", "structure_exterior", "concrete", "concrete_fair_faced_wall", Shape.b(0, 0, 4, 16, 16, 12)),
            single("concrete_fair_faced_wall_precast", "预制混凝土墙", "プレキャスト壁", "Precast Concrete Wall", "structure_exterior", "concrete", "concrete_fair_faced_wall_precast", Shape.b(0, 0, 3.9, 16, 16, 12.1)),
            single("concrete_fair_faced_column", "清水混凝土柱", "打放しコンクリート柱", "Fair-Faced Concrete Column", "structure_exterior", "concrete", "concrete_fair_faced_column", Shape.b(2, 0, 2, 14, 16, 14)),
            single("concrete_fair_faced_column_precast", "预制混凝土柱", "プレキャスト柱", "Precast Concrete Column", "structure_exterior", "concrete", "concrete_fair_faced_column_precast", Shape.b(1.8, 0, 1.8, 14.2, 16, 14.2)),
            single("concrete_fair_faced_beam", "清水混凝土梁", "打放しコンクリート梁", "Fair-Faced Concrete Beam", "structure_exterior", "concrete", "concrete_fair_faced_beam", Shape.b(0, 4, 3, 16, 16, 13)),
            single("concrete_fair_faced_beam_precast", "预制混凝土梁", "プレキャスト梁", "Precast Concrete Beam", "structure_exterior", "concrete", "concrete_fair_faced_beam_precast", Shape.b(0, 4, 3, 16, 16, 13)),
            single("concrete_fair_faced_coping", "清水混凝土压顶", "打放しコンクリート笠木", "Fair-Faced Concrete Coping", "structure_exterior", "concrete", "concrete_fair_faced_coping", Shape.b(0, 0, 2, 16, 3, 14)),
            single("retaining_wall_stone", "石砌挡墙", "石積み擁壁", "Stone Retaining Wall", "structure_exterior", "fence", "retaining_wall_stone", Shape.b(0, 0, 0, 16, 16, 16)),
            single("retaining_wall_coping", "挡墙压顶", "擁壁笠木", "Retaining Wall Coping", "structure_exterior", "fence", "retaining_wall_coping", Shape.b(0, 0, 0, 16, 6.2, 16)),
            single("green_mesh_post", "绿网直柱", "緑網支柱", "Green Mesh Line Post", "roads_traffic", "fence", "green_mesh_post", Shape.b(6.2, 0, 6.2, 9.8, 16, 9.8)),
            single("green_mesh_corner_post", "绿网角柱", "緑網角柱", "Green Mesh Corner Post", "roads_traffic", "fence", "green_mesh_corner_post", Shape.b(6.2, 0, 6.2, 10.2, 16, 10.35)),
            single("green_mesh_end_post", "绿网端柱", "緑網端柱", "Green Mesh End Post", "roads_traffic", "fence", "green_mesh_end_post", Shape.b(4.5, 0, 4.5, 11.5, 16, 11.5)),
            single("rail_red_post", "红色双管扶手立柱", "赤い二段手すり支柱", "Red Double Rail Post", "roads_traffic", "rail_red", "rail_red_post", Shape.b(7.1, 0, 1.5, 8.9, 13.05, 3)),
            single("rail_red_landing", "红色双管扶手平台角", "赤い二段手すり踊り場", "Red Double Rail Landing", "roads_traffic", "rail_red", "rail_red_landing", Shape.b(1.65, 0, 1.5, 3.15, 12.95, 3), Shape.b(2.25, 5.55, 1.7, 16, 12.57, 2.8), Shape.b(1.7, 5.55, 2.25, 2.8, 12.57, 16)),
            single("rail_red_return", "红色双管扶手回弯", "赤い二段手すり折返し", "Red Double Rail Return", "roads_traffic", "rail_red", "rail_red_return", Shape.b(1.35, 0, 7.25, 3.15, 12.55, 8.75), Shape.b(1.7, 5.55, 2, 5, 12.57, 14), Shape.b(4, 5.55, 1.7, 16, 12.57, 2.8), Shape.b(4, 5.55, 13.2, 16, 12.57, 14.3)),
            single("park_bench_straight", "公园长椅直段", "公園ベンチ直線", "Park Bench Straight", "municipal", "park", "park_bench_straight", Shape.b(0, 5.8, 1.5, 16, 7.65, 14.5)),
            single("park_bench_end_left", "公园长椅左端", "公園ベンチ左端", "Park Bench Left End", "municipal", "park", "park_bench_end_left", Shape.b(0, 5.8, 1.5, 14.8, 7.65, 14.5), Shape.b(12, 0, 1.5, 14.8, 12.45, 14.5)),
            single("park_bench_end_right", "公园长椅右端", "公園ベンチ右端", "Park Bench Right End", "municipal", "park", "park_bench_end_right", Shape.b(1.2, 5.8, 1.5, 16, 7.65, 14.5), Shape.b(1.2, 0, 1.5, 4, 12.45, 14.5)),
            single("park_table", "公园桌", "公園テーブル", "Park Table", "municipal", "park", "park_table", Shape.b(1, 14.03, 1.3, 15, 16, 14.55), Shape.b(6, 0, 6, 10, 14.03, 10)),
            single("tree_pit", "树池", "植樹桝", "Tree Pit", "municipal", "park", "tree_pit", Shape.b(0, 0, 0, 16, 16, 16)),
            single("bus_stop_platform", "公交站台", "バス乗り場", "Bus Stop Platform", "municipal", "bus", "bus_stop_platform", Shape.b(0, 0, 0, 16, 5.15, 16)),
            powered("ceiling_downlight", "天花筒灯", "ダウンライト", "Recessed Downlight", "lighting_electrical", "light", "ceiling_downlight", 14, Shape.b(3.1, 15.6, 3.1, 12.9, 16, 12.9)),
            powered("desk_lamp", "台灯", "デスクライト", "Desk Lamp", "lighting_electrical", "light", "desk_lamp", 10, Shape.b(4.8, 0, 3.57, 11.2, 1, 10), Shape.b(5, 1, 7, 11, 12.21, 15.43)),
            powered("exit_light", "壁挂出口灯", "壁付非常口灯", "Wall Exit Light", "lighting_electrical", "light", "exit_light", 8, Shape.b(1.96, 2.9, 14.32, 14.04, 11, 16)),
            powered("exit_light_ceiling", "吊装出口灯", "吊下げ非常口灯", "Hanging Exit Light", "lighting_electrical", "light", "exit_light_ceiling", 8, Shape.b(2, 4.7, 6.8, 14, 16, 9.2)),
            powered("globe_porch_lamp", "门廊球灯", "玄関球形灯", "Globe Porch Lamp", "lighting_electrical", "light", "globe_porch_lamp", 12, Shape.b(4, 3.4, 4.4, 12, 14.4, 16)),
            powered("pendant_lamp", "吊灯", "ペンダントライト", "Pendant Lamp", "lighting_electrical", "light", "pendant_lamp", 14, Shape.b(2.5, 3.15, 2.5, 13.5, 8.7, 13.5), Shape.b(7.1, 8.7, 7.1, 8.9, 16, 8.9)),
            powered("pendant_lamp_bar", "条形吊灯", "バー形ペンダントライト", "Bar Pendant Lamp", "lighting_electrical", "light", "pendant_lamp_bar", 14, Shape.b(4.45, 3.65, 4.45, 11.55, 7, 11.55), Shape.b(6.9, 7, 6.9, 9.1, 16, 9.1)),
            powered("wall_lamp", "壁灯", "ブラケットライト", "Wall Lamp", "lighting_electrical", "light", "wall_lamp", 12, Shape.b(4.7, 3.5, 5.3, 11.3, 13.4, 16)),
            single("air_conditioner_outdoor", "空调室外机", "エアコン室外機", "Air Conditioner Outdoor Unit", "lighting_electrical", "furniture", "air_conditioner_outdoor", Shape.b(.6, 0, .8, 16, 13.6, 14.4)),
            powered("air_conditioner_wall", "壁挂空调", "壁掛けエアコン", "Wall Air Conditioner", "lighting_electrical", "furniture", "air_conditioner_wall", 0,
                    Shape.b(.2, 7.4, 6.9, 15.8, 15.05, 16), Shape.b(14.1, 0, 14.9, 15.1, 5.5, 16),
                    Shape.b(13, 2, 15.4, 13.5, 7.4, 16)),
            single("dining_chair", "餐椅", "ダイニングチェア", "Dining Chair", "furniture", "furniture", "dining_chair", Shape.b(2.2, 0, 2.2, 13.8, 7.5, 13.8), Shape.b(2.2, 7.5, 11.5, 13.8, 16, 13.8)),
            single("fan_desk", "台式风扇", "卓上扇風機", "Desk Fan", "kitchen_bath_appliances", "furniture", "fan_desk", Shape.b(2.55, 0, 4.5, 13.45, 15.85, 12.6)),
            single("fan_floor", "落地风扇", "床置き扇風機", "Floor Fan", "kitchen_bath_appliances", "furniture", "fan_floor", Shape.b(3.25, 0, 2.7, 12.75, 16, 13.5)),
            single("fan_wall", "壁挂风扇", "壁掛け扇風機", "Wall Fan", "kitchen_bath_appliances", "furniture", "fan_wall", Shape.b(1.95, 0, 4.9, 14.05, 15.65, 16)),
            powered("television", "电视", "テレビ", "Television", "electronics", "furniture", "television", 0, Shape.b(.6, 2.9, 6.8, 15.4, 12.2, 8.8), Shape.b(3, 0, 6.4, 13, .7, 10.6), Shape.b(7, .7, 8.6, 9, 6.25, 9.48)),
            part("television_3x2", "电视 3×2", "テレビ 3×2", "Television 3×2", "electronics", "furniture", Style.GRID, 3, 2),
            powered("television_wall", "壁挂电视", "壁掛けテレビ", "Wall Television", "electronics", "furniture", "television_wall", 0, Shape.b(.6, 3.2, 12.8, 15.4, 12.5, 14.8), Shape.b(4.5, 4.5, 14.8, 11.5, 11.5, 16), Shape.b(12.84, .15, 15.53, 13.36, 6.34, 16)),
            part("television_wall_3x2", "壁挂电视 3×2", "壁掛けテレビ 3×2", "Wall Television 3×2", "electronics", "furniture", Style.GRID, 3, 2),
            single("balcony_partition", "阳台隔户板", "バルコニー隔て板", "Balcony Partition", "housing", "home", "balcony_partition", Shape.b(0, 0, 6.9, 16, 16, 9.1)),
            single("lattice_window", "格栅窗", "格子窓", "Lattice Window", "housing", "door", "lattice_window", Shape.b(0, 0, 4.2, 16, 16, 11)),
            thin("residential_noren", "住宅暖帘", "住宅のれん", "Residential Noren", "housing", "home", "residential_noren", Shape.b(0, 2.6, 7.4, 16, 16, 8.7)),
            thin("residential_noren_backlit", "背光住宅暖帘", "照明付き住宅のれん", "Backlit Residential Noren", "housing", "home", "residential_noren_backlit", Shape.b(0, 2.6, 6.8, 16, 16, 9.3)),
            single("tatami_floor","榻榻米", "畳", "Tatami Floor", "interior_finishes", "home", "tatami_floor_x", Shape.b(0, 0, 0, 16, 16, 16)),
            single("tatami_floor_half", "半幅榻榻米", "半畳", "Half Tatami", "interior_finishes", "home", "tatami_floor_half", Shape.b(0, 0, 0, 16, 15.93, 16)),
            single("kitchen_sink", "厨房水槽", "キッチンシンク", "Kitchen Sink", "kitchen_bath_appliances", "home", "kitchen_sink", Shape.b(0, 0, 1.38, 16, 16, 16)),
            single("kitchen_stove", "厨房炉灶", "キッチンコンロ", "Kitchen Stove", "kitchen_bath_appliances", "home", "kitchen_stove", Shape.b(0, 0, 1.15, 16, 16, 16)),
            single("shower_fixture", "花洒", "シャワー金具", "Shower Fixture", "kitchen_bath_appliances", "home", "shower_fixture", Shape.b(1.6, 0, 9, 14.4, 16, 16)),
            single("toilet", "马桶", "便器", "Toilet", "kitchen_bath_appliances", "home", "toilet", Shape.b(3.4, 0, .6, 12.6, 8, 13), Shape.b(3.4, 0, 12, 16, 16, 16)),
            single("washing_machine", "洗衣机", "洗濯機", "Washing Machine", "kitchen_bath_appliances", "home", "washing_machine", Shape.b(0, 0, 0, 16, 16, 16)),
            thin("road_crosswalk", "斑马线", "横断歩道", "Crosswalk", "roads_traffic", "road", "road_crosswalk", Shape.b(1.33, 0, 0, 14.67, .08, 16)),
            thin("road_stop_line", "停止线", "停止線", "Stop Line", "roads_traffic", "road", "road_stop_line", Shape.b(0, 0, 3.6, 16, .08, 12.35)),
            thin("parking_bay_marking_corner", "停车格转角", "駐車枠角", "Parking Bay Corner", "roads_traffic", "road", "parking_bay_marking_corner", Shape.b(6.2, 0, 0, 16, .08, 9.8)),
            thin("parking_bay_marking_end", "停车格端线", "駐車枠端", "Parking Bay End", "roads_traffic", "road", "parking_bay_marking_end", Shape.b(0, 0, 0, 16, .08, 9.85)),
            part("traffic_cone", "施工锥", "カラーコーン", "Traffic Cone", "roads_traffic", "road", Style.CONE, 1, 1, Shape.b(3, 0, 3, 13, 1.2, 13), Shape.b(5, 1.2, 5, 11, 14, 11)),
            single("restaurant_menu_board", "墙挂菜单牌", "壁掛けメニュー板", "Wall Menu Board", "commerce", "restaurant", "restaurant_menu_board", Shape.b(0, .8, 13.2, 16, 15.8, 16)),
            single("restaurant_menu_board_stand", "立式菜单牌", "立て看板メニュー", "Standing Menu Board", "commerce", "restaurant", "restaurant_menu_board_stand", Shape.b(1, 0, .6, 15, 16, 14.7)),
            thin("restaurant_noren", "餐馆暖帘", "飲食店のれん", "Restaurant Noren", "commerce", "restaurant", "restaurant_noren", Shape.b(0, .6, 6.9, 16, 16, 9.3)),
            thin("restaurant_noren_menu_white", "米白菜单暖帘", "お品書きのれん（生成り）", "Ivory Menu Noren", "commerce", "restaurant", "restaurant_noren_menu_white", Shape.b(0, .75, 7, 16, 16, 9)),
            thin("restaurant_noren_menu_indigo", "靛蓝菜单暖帘", "お品書きのれん（藍）", "Indigo Menu Noren", "commerce", "restaurant", "restaurant_noren_menu_indigo", Shape.b(0, .75, 7, 16, 16, 9)),
            thin("restaurant_noren_backlit", "背光暖帘", "照明付きのれん", "Backlit Noren", "commerce", "restaurant", "restaurant_noren_backlit", Shape.b(0, .6, 5.9, 16, 16, 10.2)),
            single("restaurant_exhaust_duct_vertical", "竖向排烟管", "縦排気ダクト", "Vertical Exhaust Duct", "commerce", "restaurant", "restaurant_exhaust_duct_vertical", Shape.b(2.55, 0, 2.55, 13.45, 16, 13.45)),
            single("restaurant_exhaust_duct_elbow", "排烟弯管", "排気エルボ", "Exhaust Duct Elbow", "commerce", "restaurant", "restaurant_exhaust_duct_elbow", Shape.b(2.55, 0, 2.55, 13.45, 16, 13.45), Shape.b(2.55, 2.55, 0, 13.45, 13.45, 2.55)),
            single("restaurant_exhaust_duct_hood", "排烟罩", "排気フード", "Exhaust Hood", "commerce", "restaurant", "restaurant_exhaust_duct_hood", Shape.b(0, 1.6, 0, 16, 16, 16)),
            single("tram_grooved_rail_straight", "槽轨直段", "溝付きレール直線", "Straight Grooved Tram Rail", "rail_trams", "tram", "tram_grooved_rail_straight", Shape.b(0, 0, 0, 16, 16, 16)),
            single("tram_level_crossing_track", "电车平交铺段", "路面電車踏切軌道", "Tram Crossing Track", "rail_trams", "tram", "tram_level_crossing_track", Shape.b(0, 0, 0, 16, 16, 16)),
            single("tram_platform_warning_strip", "电车站台警示带", "電停警告帯", "Tram Platform Warning Strip", "rail_trams", "tram", "tram_platform_warning_strip", Shape.b(0, 0, 0, 16, 16, 16)),
            part("dining_table", "餐桌", "ダイニングテーブル", "Dining Table", "furniture", "furniture", Style.LINE, 1, 1, Shape.b(0, 13, .3, 16, 16, 15.7), Shape.b(2, 0, 2, 4, 13, 4), Shape.b(12, 0, 12, 14, 13, 14)),
            part("sofa", "布艺沙发", "布張りソファ", "Fabric Sofa", "furniture", "furniture", Style.CORNER, 1, 1, Shape.b(0, 0, 1, 16, 8.4, 16), Shape.b(0, 8.4, 10.5, 16, 15.5, 16)),
            part("sofa_leather", "皮质沙发", "革張りソファ", "Leather Sofa", "furniture", "furniture", Style.CORNER, 1, 1, Shape.b(0, 0, 1, 16, 8.4, 16), Shape.b(0, 8.4, 10.5, 16, 15.5, 16)),
            part("genkan_step", "玄关台", "上がり框", "Genkan Step", "housing", "home", Style.CORNER, 1, 1, Shape.b(0, 0, 0, 16, 16, 16)),
            part("genkan_shoe_cabinet", "玄关鞋柜", "下駄箱", "Shoe Cabinet", "housing", "home", Style.LINE, 1, 1, Shape.b(0, 0, 3.4, 16, 15.6, 16)),
            part("kitchen_base_cabinet", "厨房地柜", "キッチンベースキャビネット", "Kitchen Base Cabinet", "kitchen_bath_appliances", "home", Style.CORNER, 1, 1, Shape.b(0, 0, 1.4, 16, 16, 16)),
            part("restaurant_bar_counter", "餐馆吧台", "飲食店カウンター", "Restaurant Bar Counter", "commerce", "restaurant", Style.CORNER, 1, 1, Shape.b(0, 0, .5, 16, 16, 16)),
            part("restaurant_booth", "餐馆卡座", "ボックス席", "Restaurant Booth", "commerce", "restaurant", Style.LINE, 1, 1, Shape.b(0, 0, 1, 16, 8.8, 16), Shape.b(0, 8.8, 12, 16, 16, 16)),
            part("restaurant_exhaust_duct", "横向排烟管", "横排気ダクト", "Horizontal Exhaust Duct", "commerce", "restaurant", Style.SINGLE, 1, 1, Shape.b(2, 2.5, 0, 14, 16, 16)),
            part("plaza_lamp", "广场灯", "広場灯", "Plaza Lamp", "lighting_electrical", "park", Style.ROWS, 1, 3),
            part("bus_stop_sign", "公交站牌", "バス停標識", "Bus Stop Sign", "municipal", "bus", Style.ROWS, 1, 3),
            part("bus_stop_shelter", "公交候车棚", "バス停上屋", "Bus Stop Shelter", "municipal", "bus", Style.GRID, 3, 3),
            part("storage_cabinet", "储物柜", "収納棚", "Storage Cabinet", "furniture", "furniture", Style.ROWS, 1, 2, Shape.b(0, 0, 0, 16, 16, 16)),
            part("bathroom_vanity", "洗面台", "洗面化粧台", "Bathroom Vanity", "kitchen_bath_appliances", "home", Style.ROWS, 1, 2),
            part("refrigerator", "冰箱", "冷蔵庫", "Refrigerator", "kitchen_bath_appliances", "home", Style.ROWS, 1, 2, Shape.b(.2, 0, .4, 15.9, 16, 16)),
            part("tram_station_name_sign", "电车站名牌", "電停駅名標", "Tram Station Name Sign", "rail_trams", "tram", Style.GRID, 2, 2, Shape.b(0, 0, 6.5, 16, 16, 12.4)),
            part("tram_station_name_sign_hanging", "悬挂式电车站名牌", "吊り下げ式電停駅名標", "Hanging Tram Station Name Sign", "rail_trams", "tram", Style.GRID, 2, 2),
            part("tram_car_static", "静态电车（车头）", "路面電車（先頭車）", "Static Tram Car (Head)", "rail_trams", "tram", Style.TRAM, 3, 3),
            part("tram_car_static_middle", "静态电车（中间车）", "路面電車（中間車）", "Static Tram Car (Middle)", "rail_trams", "tram", Style.TRAM, 3, 3),
            part("residential_entry_door", "日式住宅门", "住宅玄関ドア", "Residential Entry Door", "housing", "door", Style.GATE, 1, 2),
            part("restaurant_service_door","餐馆后门", "飲食店勝手口", "Restaurant Service Door", "commerce", "restaurant", Style.GATE, 1, 2),
            part("green_mesh_gate", "绿网门", "緑網ゲート", "Green Mesh Gate", "roads_traffic", "fence", Style.GATE, 1, 1),
            part("green_mesh_tall_gate", "高绿网单门", "背高緑網片開き門", "Tall Green Mesh Single Gate", "roads_traffic", "fence", Style.GATE, 1, 2),
            part("green_mesh_double_gate", "高绿网双门", "背高緑網両開き門", "Tall Green Mesh Double Gate", "roads_traffic", "fence", Style.GATE, 2, 2),
            part("green_mesh_fence", "绿网围栏", "緑網フェンス", "Green Mesh Fence", "roads_traffic", "fence", Style.PANE, 1, 1),
            part("green_mesh_tall", "高绿网围栏", "背高緑網フェンス", "Tall Green Mesh Fence", "roads_traffic", "fence", Style.PANE, 1, 2),
            part("green_mesh_transition_post", "绿网高低过渡柱", "緑網の段違い支柱", "Green Mesh Height Transition Post",
                    "roads_traffic", "fence", Style.PANE, 1, 2),
            part("ball_net", "球场防护网", "防球ネット", "Ball Stop Net", "parks_sports", "fence", Style.PANE, 1, 3),
            part("ball_net_single", "球场防护网（单格）", "防球ネット（1マス）", "Ball Stop Net Segment", "parks_sports", "fence", Style.PANE, 1, 1),
            part("ball_net_transition_post", "球场围网高低过渡柱", "防球ネットの段違い支柱", "Ball Net Height Transition Post",
                    "parks_sports", "fence", Style.PANE, 1, 3),
            part("ball_net_gate", "球场网单门", "防球ネット片開き門", "Ball Net Single Gate", "parks_sports", "fence", Style.GATE, 1, 2),
            part("ball_net_double_gate", "球场网双门", "防球ネット両開き門", "Ball Net Double Gate", "parks_sports", "fence", Style.GATE, 2, 2),
            part("curtain_glass", "落地玻璃幕墙", "ガラスカーテンウォール", "Glass Curtain Wall", "structure_exterior", "glass", Style.PANE, 1, 1),
            part("traffic_cone_round", "圆底施工锥", "丸型カラーコーン", "Round Traffic Cone", "roads_traffic", "road", Style.CONE, 1, 1, Shape.b(2.4, 0, 2.4, 13.6, 1.2, 13.6), Shape.b(5, 1.2, 5, 11, 16, 11)),
            part("traffic_cone_bar", "施工锥连杆", "コーンバー", "Traffic Cone Bar", "roads_traffic", "road", Style.CONE, 1, 1, Shape.b(3, 0, 3, 13, 1.2, 13), Shape.b(5, 1.2, 5, 11, 15.5, 11)),
            part("traffic_water_barrier", "施工水马", "注水式バリケード", "Water-Filled Barrier", "roads_traffic", "road", Style.PAINT, 1, 1, Shape.b(0, 0, 4.15, 16, 13.3, 11.8)),
            single("road_signal_vehicle", "车辆信号灯", "車両用信号機", "Vehicle Traffic Signal", "roads_traffic", "road", "road_signal_vehicle", Shape.b(0, 5, 4.5, 16, 11, 10)),
            single("road_signal_pedestrian", "人行信号灯", "歩行者用信号機", "Pedestrian Signal", "roads_traffic", "road", "road_signal_pedestrian",
                    Shape.b(4, 1, 2.05, 12, 15, 5.65), Shape.b(4, 14.4, .45, 12, 15, 2.65),
                    Shape.b(4, 7.6, .45, 12, 8.2, 2.65), Shape.b(6.15, 2.7, 5.65, 9.85, 4.15, 6.5),
                    Shape.b(6.15, 11.7, 5.65, 9.85, 13.15, 6.5)),
            single("road_signal_pole", "信号杆", "信号柱", "Signal Pole", "roads_traffic", "road", "road_signal_pole", Shape.b(6.5, 0, 6.5, 9.5, 16, 9.5)),
            single("road_signal_arm", "信号横臂", "信号アーム", "Signal Arm", "roads_traffic", "road", "road_signal_arm", Shape.b(6.5, 0, 6.5, 9.5, 16, 9.5), Shape.b(0, 12, 7, 16, 14.5, 9)),
            single("road_signal_controller", "信号控制箱", "信号制御機", "Signal Controller", "roads_traffic", "road", "road_signal_controller",
                    Shape.b(3.5, 1, .4, 12.5, 14, 5.7), Shape.b(3, 0, .2, 13, 1, 6.2),
                    Shape.b(3, 14, .2, 13, 15, 6.2), Shape.b(6.05, 3, 5.7, 9.95, 4.45, 6.5),
                    Shape.b(6.05, 10.6, 5.7, 9.95, 12.05, 6.5)),
            single("rail_crossing_alarm_box", "道口警报箱", "踏切警報箱", "Crossing Alarm Box", "rail_trams", "structure", "rail_crossing_alarm_box",
                    Shape.b(6.5, 0, 6.5, 9.5, 16, 9.5), Shape.b(4.5, 7, 2.75, 11.5, 14.25, 6.5)),
            single("rail_ticket_gate", "车站检票闸机", "自動改札機", "Station Ticket Gate", "rail_trams", "structure", "rail_ticket_gate",
                    Shape.b(.25, 0, .375, 5.875, 12.75, 15.625)),
            single("road_crash_block", "混凝土防撞块", "コンクリート車止め", "Concrete Crash Block", "roads_traffic", "road", "road_crash_block", Shape.b(0, 0, 2, 16, 11.5, 14)),
            single("parking_barrier_gate", "停车场道闸", "駐車場ゲート", "Parking Barrier Gate", "roads_traffic", "road", "parking_barrier_gate", Shape.b(3, 0, 3, 13, 15, 13)),
            single("municipal_info_screen", "公共信息屏", "インフォメーションモニター", "Municipal Info Screen", "municipal", "civic", "municipal_info_screen", Shape.b(1, 0, 6, 15, 16, 12)),
            single("road_signal_button", "行人按钮盒", "押ボタン箱", "Pedestrian Push Button", "roads_traffic", "road", "road_signal_button",
                    Shape.b(5, 6, 3.87, 11, 13.43, 6.5), Shape.b(6.67, 7.76, 3.2, 9.33, 10.42, 3.87),
                    Shape.b(6.3, 6.18, 6.3, 9.7, 6.98, 9.7), Shape.b(6.3, 11.97, 6.3, 9.7, 12.77, 9.7)),
            part("cushion_drum", "防撞缓冲桶", "クッションドラム", "Cushion Drum", "roads_traffic", "road", Style.PAINT, 1, 1, Shape.b(1, 0, 1, 15, 15, 15)),
            part("bed", "单人床", "シングルベッド", "Single Bed", "furniture", "furniture", Style.PLANAR, 1, 2, Shape.b(0, 0, 0, 16, 7, 16)),
            part("bed_double", "双人床", "ダブルベッド", "Double Bed", "furniture", "furniture", Style.PLANAR, 2, 2, Shape.b(0, 0, 0, 16, 7, 16)),
            part("bathtub", "浴缸", "浴槽", "Bathtub", "kitchen_bath_appliances", "home", Style.PLANAR, 2, 1, Shape.b(0, 0, .5, 16, 14.6, 16)),
            part("parking_bay_marking_accessible", "无障碍停车格标线", "車椅子用駐車枠", "Accessible Parking Bay", "roads_traffic", "road", Style.PLANAR, 2, 2, Shape.b(0, 0, 0, 16, .08, 16)),
            part("tram_grooved_rail_curve", "槽轨左曲段", "溝付きレール左カーブ", "Left Grooved Tram Curve", "rail_trams", "tram", Style.PLANAR, 4, 4, Shape.b(0, 0, 0, 16, 16, 16)),
            part("tram_grooved_rail_curve_right", "槽轨右曲段", "溝付きレール右カーブ", "Right Grooved Tram Curve", "rail_trams", "tram", Style.PLANAR, 4, 4, Shape.b(0, 0, 0, 16, 16, 16)),
            thin("road_line_white_solid", "白色实线", "白実線", "Solid White Road Line", "roads_traffic", "road", "road_line_white_solid", Shape.b(6.1, 0, 0, 9.85, .08, 16)),
            thin("road_line_white_solid_corner", "白色实线转角", "白実線角", "Solid White Road Line Corner", "roads_traffic", "road", "road_line_white_solid_corner", Shape.b(6.2, 0, 0, 16, .08, 9.8)),
            thin("road_line_white_dashed", "白色虚线", "白破線", "Dashed White Road Line", "roads_traffic", "road", "road_line_white_dashed", Shape.b(6.1, 0, 3, 9.85, .08, 13)),
            thin("road_line_white_dashed_corner", "白色虚线转角", "白破線角", "Dashed White Road Line Corner", "roads_traffic", "road", "road_line_white_dashed_corner", Shape.b(6.2, 0, 3, 13, .08, 9.8)),
            thin("road_line_yellow_solid", "黄色实线", "黄実線", "Solid Yellow Road Line", "roads_traffic", "road", "road_line_yellow_solid", Shape.b(6.1, 0, 0, 9.85, .08, 16)),
            thin("road_line_yellow_solid_corner", "黄色实线转角", "黄実線角", "Solid Yellow Road Line Corner", "roads_traffic", "road", "road_line_yellow_solid_corner", Shape.b(6.2, 0, 0, 16, .08, 9.8)),
            thin("parking_bay_marking", "停车格边线", "駐車枠側線", "Parking Bay Side Marking", "roads_traffic", "road", "parking_bay_marking_side", Shape.b(6.2, 0, 0, 9.8, .08, 16)),
            part("school_gate", "学校滑动门", "校門引き戸", "Sliding School Gate", "schools", "civic", Style.RUN_GATE, 1, 1),
            part("school_gate_pillar", "校门立柱", "校門門柱", "School Gate Pillar", "schools", "civic", Style.ROWS, 1, 2, Shape.b(1.25, 0, 1, 14.75, 16, 14.8)),
            part("classroom_blackboard", "教室黑板", "教室黒板", "Classroom Blackboard", "schools", "civic", Style.GRID, 3, 2, Shape.b(0, 0, 12, 16, 16, 16)),
            part("classroom_blackboard_blank", "空白教室黑板", "無地の教室黒板", "Blank Classroom Blackboard", "schools", "civic", Style.GRID, 3, 2, Shape.b(0, 0, 12, 16, 16, 16)),
            single("school_student_desk", "学生课桌", "生徒用机", "Student Desk", "schools", "civic", "school_student_desk", Shape.b(1, 13.8, 2, 16, 16, 14), Shape.b(1.5, 0, 3, 3, 13.8, 13), Shape.b(13, 0, 3, 14.5, 13.8, 13)),
            single("school_student_desk_storage", "带储物格课桌", "棚付き生徒用机", "Student Desk With Storage", "schools", "civic", "school_student_desk_storage", Shape.b(1, 11.5, 2, 16, 16, 14), Shape.b(1.5, 0, 3, 3, 11.5, 13), Shape.b(13, 0, 3, 14.5, 11.5, 13)),
            single("school_student_chair", "学生椅", "生徒用椅子", "Student Chair", "schools", "civic", "school_student_chair", Shape.b(2.6, 0, 2.8, 13.4, 8, 14), Shape.b(2.6, 8, 11, 13.4, 15.7, 14)),
            part("school_student_desk_stack", "叠放课桌", "積み重ね生徒用机", "Stacked Student Desks", "schools", "civic", Style.ROWS, 1, 2, Shape.b(1, 0, 2, 16, 16, 14)),
            part("school_student_desk_storage_stack", "叠放储物课桌", "積み重ね棚付き机", "Stacked Storage Desks", "schools", "civic", Style.ROWS, 1, 2, Shape.b(1, 0, 2, 16, 16, 14)),
            part("school_student_chair_stack", "叠放学生椅", "積み重ね生徒用椅子", "Stacked Student Chairs", "schools", "civic", Style.ROWS, 1, 2, Shape.b(2.6, 0, 1.7, 13.4, 16, 14)),
            part("koban_reception_counter", "交番接待台", "交番受付カウンター", "Police Box Reception Counter", "medical_safety", "civic", Style.LINE, 1, 1, Shape.b(0, 0, .2, 16, 16, 15.6)),
            part("koban_notice_board", "交番告示板", "交番掲示板", "Police Box Notice Board", "medical_safety", "civic", Style.NOTICE, 1, 1, Shape.b(1, 1.4, 13, 15, 16, 16)),
            part("clinic_waiting_chair", "诊所等候椅", "クリニック待合椅子", "Clinic Waiting Chair", "medical_safety", "civic", Style.LINE, 1, 1, Shape.b(1, 0, 2.7, 15, 7.2, 13.2), Shape.b(1, 7.2, 11.3, 15, 15.8, 13.2)),
            part("street_notice_board", "街道公告栏", "街頭掲示板", "Street Notice Board", "municipal", "civic", Style.GRID, 3, 3),
            part("outdoor_parasol", "户外遮阳伞", "屋外パラソル", "Outdoor Parasol", "parks_sports", "civic", Style.PARASOL, 1, 3),
            part("kerb_gutter", "路缘排水沟", "縁石側溝", "Kerb Gutter", "roads_traffic", "paving", Style.LINE, 1, 1,
                    Shape.b(0, 0, 0, 16, 16, 16))
    );
    public static final List<Asset> ALL = java.util.stream.Stream.of(BASE, ArtBlocks.ASSETS, StructureBlocks.ALL,
            TramKit.ASSETS, ShinkansenKit.ASSETS, AssemblyAssets.ALL).flatMap(List::stream).toList();

    private static Asset part(String id, String zh, String ja, String en, String tab, String family, Style style,
            int width, int height, double[]... boxes) {
        String model = id.equals("restaurant_exhaust_duct") ? id + "_straight" : id;
        return new Asset(id, zh, ja, en, tab, family, model, style, width, height, 0, boxes);
    }

    public static List<com.l1ght.samidare.block.PlanarMultiBlock.Cell> footprint(Asset asset) {
        var cells = new java.util.ArrayList<com.l1ght.samidare.block.PlanarMultiBlock.Cell>();
        var left = List.of(0, 1, 4, 5, 8, 9, 10, 11, 13, 14, 15);
        for (int z = 0; z < asset.height(); z++) {
            for (int x = 0; x < asset.width(); x++) {
                int modelX = asset.id().endsWith("_right") ? 3 - x : x;
                if (asset.width() != 4 || left.contains(modelX * 4 + z)) {
                    cells.add(new com.l1ght.samidare.block.PlanarMultiBlock.Cell(x, z));
                }
            }
        }
        return List.copyOf(cells);
    }

    public static String planarModel(Asset asset, int x, int z) {
        return switch (asset.id()) {
            case "bed" -> "bed_" + (z == 0 ? "head" : "foot");
            case "bed_double" -> "bed_double_" + (z == 0 ? "head" : "foot") + "_c" + x;
            case "bathtub" -> "bathtub_c" + x;
            case "parking_bay_marking_accessible" -> asset.id() + "_c" + x + "_r0_z" + z;
            default -> "tram_grooved_rail_curve_" + (asset.id().endsWith("_right") ? "right" : "left") + "_c" + x + "_z" + z;
        };
    }

    public static String columnModel(Asset asset, int col, int row) {
        String model = asset.model();
        if (asset.id().equals("storage_cabinet")) model += "_single";
        if (asset.style() == Style.GATE && asset.height() == 1) return model;
        if (asset.style() == Style.GRID || asset.style() == Style.GATE && asset.width() == 2) model += "_c" + col;
        return model + "_r" + row;
    }

    private static Asset single(String id, String zh, String ja, String en, String tab, String family, String model,
            double[]... boxes) {
        return new Asset(id, zh, ja, en, tab, family, model, Style.SINGLE, 1, 1, 0, boxes);
    }

    private static Asset thin(String id, String zh, String ja, String en, String tab, String family, String model,
            double[]... boxes) {
        return new Asset(id, zh, ja, en, tab, family, model, Style.THIN, 1, 1, 0, boxes);
    }

    private static Asset powered(String id, String zh, String ja, String en, String tab, String family, String model,
            int light, double[]... boxes) {
        return new Asset(id, zh, ja, en, tab, family, model, Style.POWERED, 1, 1, light, boxes);
    }

    private ExportedBlocks() {}
}
