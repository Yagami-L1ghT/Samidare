package com.l1ght.samidare.terminal;

import com.google.gson.JsonParser;
import com.l1ght.samidare.registry.FloorMaterials;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

public final class TerminalPrices {
    public static final int MAX_QUANTITY = 64;
    private static final int PACK_COINS = 10;
    private static final Map<String, Price> PRICES = load();

    private record Price(int coins, int pieces) {}

    private TerminalPrices() {}

    public static boolean sells(String id) {
        return PRICES.containsKey(id);
    }

    public static int cost(String id, int quantity) {
        if (quantity < 1 || quantity > MAX_QUANTITY) return 0;
        var price = PRICES.get(id);
        return price == null ? 0 : (quantity * price.coins() + price.pieces() - 1) / price.pieces();
    }

    private static Map<String, Price> load() {
        var prices = new HashMap<String, Price>();
        for (String[] material : FloorMaterials.ALL) {
            for (String shape : FloorMaterials.SHAPES) {
                int pieces = switch (shape) {
                    case "_coping", "_skirting", "_end" -> 32;
                    default -> 64;
                };
                add(prices, material[0] + shape, new Price(PACK_COINS, pieces));
            }
        }
        try (var input = new InputStreamReader(Objects.requireNonNull(
                TerminalPrices.class.getResourceAsStream("/data/samidare/terminal/prices.json")),
                StandardCharsets.UTF_8)) {
            var data = JsonParser.parseReader(input).getAsJsonObject();
            for (var category : data.getAsJsonObject("packs").asMap().values()) {
                category.getAsJsonObject().asMap().forEach((pieces, items) -> {
                    var price = new Price(PACK_COINS, Integer.parseInt(pieces));
                    for (var item : items.getAsJsonArray()) add(prices, item.getAsString(), price);
                });
            }
            data.getAsJsonObject("fixed").asMap().forEach((id, coins) -> add(prices, id, new Price(coins.getAsInt(), 1)));
        } catch (IOException error) {
            throw new IllegalStateException("Cannot read terminal prices", error);
        }
        return Map.copyOf(prices);
    }

    private static void add(Map<String, Price> prices, String id, Price price) {
        if (price.coins() <= 0 || price.coins() > Integer.MAX_VALUE / MAX_QUANTITY
                || price.pieces() < 1 || price.pieces() > MAX_QUANTITY) {
            throw new IllegalStateException("Invalid terminal price for " + id);
        }
        if (prices.putIfAbsent(id, price) != null) throw new IllegalStateException("Duplicate terminal price for " + id);
    }
}
