package com.l1ght.samidare.board;

import net.minecraft.nbt.CompoundTag;

/** Optional, color-free formatting for one face. Zero is the original, block-specific layout. */
public record BoardStyle(int bits) {
    public static final BoardStyle DEFAULT = new BoardStyle(0);
    public static final int LEFT = 1, CENTER = 2, RIGHT = 3;
    public static final int BOLD = 4, ITALIC = 8, UNDERLINE = 16;
    public static final int MIN_TRACK = -2, MAX_TRACK = 6, MIN_LEAD = -1, MAX_LEAD = 6;
    public static final int BOARD_LIMIT = 2048, PRINT_LIMIT = 512, LETTER_LIMIT = 64;
    private static final int TRACK = 5, LEAD = 9;
    // Bits 13..15 are stable wire/save IDs. Old layouts always have face zero (game font).
    private static final int FACE = 13;
    public static final int GAME = 0, SANS = 1, MINCHO = 2, HAND = 3, DOT = 4;
    public int typeface() { return bits >>> FACE; }
    public BoardStyle typeface(int id) {
        if (id < GAME || id > DOT) throw new IllegalArgumentException("Unknown board typeface");
        return new BoardStyle((bits & ((1 << FACE) - 1)) | id << FACE);
    }
    private static final String KEY = "layout";

    public int alignment(int fallback) { return (bits & 3) == 0 ? fallback : bits & 3; }
    public boolean has(int flag) { return (bits & flag) != 0; }
    public BoardStyle align(int value) { return new BoardStyle((bits & ~3) | value); }
    public BoardStyle toggle(int flag) { return new BoardStyle(bits ^ flag); }
    // Signed nibbles. Tracking steps are half a font pixel, leading steps one pixel.
    private int signed(int shift) { return ((bits >> shift & 15) ^ 8) - 8; }
    public int tracking() { return signed(TRACK); }
    public int leading() { return signed(LEAD); }
    public BoardStyle spacing(boolean horizontal, int value) {
        int shift = horizontal ? TRACK : LEAD;
        return new BoardStyle((bits & ~(15 << shift)) | (value & 15) << shift);
    }
    public boolean valid() {
        return typeface() <= DOT && tracking() >= MIN_TRACK && tracking() <= MAX_TRACK
                && leading() >= MIN_LEAD && leading() <= MAX_LEAD;
    }
    public boolean flatOnly() { return has(BOLD | ITALIC | UNDERLINE) || typeface() != GAME; }
    public void save(CompoundTag tag) {
        if (bits != 0 && valid()) tag.putInt(KEY, bits);
        else tag.remove(KEY);
    }
    public static BoardStyle load(CompoundTag tag) {
        var layout = new BoardStyle(tag.getIntOr(KEY, 0));
        return layout.valid() && layout.bits != 0 ? layout : DEFAULT;
    }
    public static boolean validSize(float size) { return Float.isFinite(size) && size >= .1f && size <= 1; }
    public static float size(CompoundTag tag, float fallback) {
        float size = tag.getFloatOr("size", 0F);
        return validSize(size) ? size : fallback;
    }
    public static boolean plain(int code) {
        return code != '\u00a7' && code != 0x2028 && code != 0x2029 && !Character.isISOControl(code)
                && Character.getType(code) != Character.FORMAT && Character.getType(code) != Character.SURROGATE;
    }
    public static boolean validText(String value, int limit) {
        return value.length() <= limit && value.codePoints().allMatch(c -> c == '\n' || plain(c));
    }
    public static String clean(String value, int limit, boolean multiline) {
        int end = Math.min(limit, value.length());
        if (end > 0 && Character.isHighSurrogate(value.charAt(end - 1))) end--;
        String clipped = value.substring(0, end);
        if (clipped.codePoints().allMatch(c -> plain(c) || multiline && c == '\n')) return clipped;
        var result = new StringBuilder(end);
        clipped.codePoints().filter(c -> plain(c) || multiline && c == '\n').forEach(result::appendCodePoint);
        return result.toString();
    }
}
