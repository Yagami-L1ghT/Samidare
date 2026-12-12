package com.l1ght.samidare.city;

import com.google.gson.Gson;
import java.io.InputStreamReader;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.BiConsumer;

public final class CityFixtureText {
    private static final Type TRANSLATIONS = new com.google.gson.reflect.TypeToken<Map<String, List<String>>>() {}.getType();
    private static final Map<String, List<String>> TEXT = load();

    private static Map<String, List<String>> load() {
        try (var stream = Objects.requireNonNull(CityFixtureText.class.getResourceAsStream("/assets/samidare/city_fixture_strings.json"));
                var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            return Map.copyOf(new Gson().<Map<String, List<String>>>fromJson(reader, TRANSLATIONS));
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    public static void addTranslations(int language, BiConsumer<String, String> add) {
        for (var spec : CityFixtures.ALL) add.accept("block.samidare." + spec.id(), spec.name(language));
        TEXT.forEach((key, values) -> add.accept(key, values.get(language)));
    }

    public static List<String> tooltips(CityFixtures.Spec spec) {
        return switch (spec.number()) {
            case 1 -> List.of("city.fares");
            case 2 -> List.of("city.recharge");
            case 3 -> List.of("city.reader");
            case 4 -> List.of("city.gate", "city.gate_fit");
            case 5, 35, 45, 47 -> List.of("city.preset", "city.edit");
            case 8 -> List.of("city.clock");
            case 9 -> List.of("city.mirror");
            case 10 -> List.of("connect", "sit");
            case 11, 12, 25 -> List.of("city.stock");
            case 13, 20 -> List.of("city.power");
            case 14 -> List.of("city.drum");
            case 15 -> List.of("city.photo");
            case 16 -> List.of("city.laundry");
            case 17 -> List.of("connect");
            case 28 -> List.of("connect_corner");
            case 18 -> List.of("city.copier");
            case 24 -> List.of("city.coffee");
            case 27, 29, 32, 33 -> List.of("sit");
            case 30, 31 -> List.of("city.climb");
            case 34 -> List.of("city.hoop");
            case 36 -> List.of("city.parcel");
            case 37 -> List.of("city.intercom");
            case 38 -> List.of("sit", "city.quilt");
            case 39 -> List.of("open");
            case 40 -> List.of("city.aed");
            case 41, 46 -> List.of("city.water");
            case 48 -> List.of("city.bed");
            case 49 -> List.of("city.curtain");
            case 50 -> List.of("city.call");
            default -> List.of("city.preset");
        };
    }

    private CityFixtureText() {}
}
