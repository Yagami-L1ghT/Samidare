package com.l1ght.samidare.client.terminal;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.l1ght.samidare.home.RollerCargo;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import net.minecraft.client.Minecraft;

/** A local, lazy index. Entries belong to one catalogue generation, never a world or network session. */
final class TerminalTips {
    record Card(String key, String title, String body, List<TerminalCatalog.Entry> items) {}
    record Topic(String title, List<Card> cards) {}
    final List<Topic> topics;
    int group, row;

    private TerminalTips(List<Topic> topics) {
        this.topics = List.copyOf(topics);
    }

    Topic topic() { return topics.get(group); }
    Card card() { return topic().cards().get(row); }
    void topic(int index) {
        group = Math.floorMod(index, topics.size());
        row = 0;
    }
    void advance(int step) {
        int next = row + step;
        if (next >= topic().cards().size()) topic(group + 1);
        else if (next < 0) {
            topic(group - 1);
            row = topic().cards().size() - 1;
        } else row = next;
    }

    boolean focus(String key, String item) {
        for (int i = 0; i < topics.size(); i++) {
            var cards = topics.get(i).cards();
            for (int j = 0; j < cards.size(); j++) {
                var card = cards.get(j);
                if (card.key().equals(key) || item != null && card.items().stream().anyMatch(e -> e.id().equals(item))) {
                    group = i;
                    row = j;
                    return true;
                }
            }
        }
        return false;
    }

    private static JsonObject read(String name) throws IOException {
        var in = TerminalTips.class.getResourceAsStream("/assets/samidare/terminal/tips/" + name + ".json");
        if (in == null) throw new IOException("Missing terminal tips: " + name);
        try (var reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }

    static TerminalTips load(TerminalCatalog catalog) {
        try {
            var lang = switch (Minecraft.getInstance().getLanguageManager().getSelected()) {
                case "zh_cn" -> "zh_cn";
                case "zh_tw", "zh_hk" -> "zh_tw";
                default -> "en_us";
            };
            var words = read(lang);
            var entries = new HashMap<String, TerminalCatalog.Entry>();
            for (var entry : catalog.items) entries.putIfAbsent(entry.id(), entry);
            var topics = new ArrayList<Topic>();
            for (var topic : read("index").entrySet()) {
                // The bridge is installed only on ports with working Create integration.
                if (topic.getKey().equals("create") && RollerCargo.drive == null) continue;
                var cards = new ArrayList<Card>();
                for (var line : topic.getValue().getAsJsonObject().entrySet()) {
                    var items = new ArrayList<TerminalCatalog.Entry>();
                    for (var id : line.getValue().getAsJsonArray()) {
                        var item = entries.get(id.getAsString());
                        if (item != null) items.add(item);
                    }
                    if (items.isEmpty()) continue;
                    var content = words.getAsJsonArray(line.getKey());
                    cards.add(new Card(line.getKey(), content.get(0).getAsString(), content.get(1).getAsString(), List.copyOf(items)));
                }
                if (!cards.isEmpty()) topics.add(new Topic(words.get(topic.getKey()).getAsString(), List.copyOf(cards)));
            }
            return new TerminalTips(topics);
        } catch (IOException | RuntimeException error) {
            com.mojang.logging.LogUtils.getLogger().warn("Cannot load Samidare terminal tips", error);
            return new TerminalTips(List.of());
        }
    }
}
