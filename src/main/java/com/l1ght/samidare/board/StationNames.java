package com.l1ght.samidare.board;

public final class StationNames {
    public static final int LIMIT = 48;
    public static final String[] LABELS = {"kana", "kanji", "romaji", "left", "right"};

    public static String[] fields(String text, boolean edited) {
        if (!edited || text.isBlank()) return new String[]{"さみだれ", "五月雨", "Samidare", "あおば", "しぐれ"};
        String[] fields = text.split("\n", -1);
        return fields.length == LABELS.length ? fields : new String[]{text, "", "", "", ""};
    }

    public static boolean valid(String text) {
        String[] fields = text.split("\n", -1);
        if (fields.length != LABELS.length && fields.length != 1) return false;
        for (String field : fields) {
            if (field.length() > LIMIT) return false;
        }
        return true;
    }

    private StationNames() {}
}
