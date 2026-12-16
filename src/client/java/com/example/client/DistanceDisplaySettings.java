package com.example.client;

import java.util.Locale;
import java.util.Set;

/** Serialized independently for Hit and Taken. */
public final class DistanceDisplaySettings {
    public static final int PREFIX_LIMIT = 32;
    public static final int SUFFIX_LIMIT = 16;

    public static final String[] PREFIX_OPTIONS = {"standard", "short", "upper", "lower", "none", "custom"};
    public static final String[] SUFFIX_OPTIONS = {"standard", "lower", "capital", "singular", "singular_capital", "b", "B", "none", "custom"};
    public static final String[] SEPARATOR_OPTIONS = {"colon", "equals", "pipe", "dash", "space", "none", "custom"};
    private static final Set<String> PREFIX_VALUES = Set.of(PREFIX_OPTIONS);
    private static final Set<String> SUFFIX_VALUES = Set.of(SUFFIX_OPTIONS);
    private static final Set<String> SEPARATOR_VALUES = Set.of(SEPARATOR_OPTIONS);

    public String prefixMode = "standard";
    public String customPrefix = "";
    public String separatorMode = "colon";
    public String customSeparator = "";
    public TextAppearance appearance = new TextAppearance();
    public int expireTicks = 0;
    public String suffixMode = "standard";
    public String customSuffix = "";
    public boolean spaceBeforeSuffix = true;

    // Preserve the pre-existing display: four decimal places, last digit grey, no shadow.
    public int decimals = 4;
    public String prefixColor = "#FFFFFF";
    public String valueColor = "#FFFFFF";
    public String suffixColor = "#FFFFFF";
    public String lastDigitColor = "#888888";
    public boolean highlightLastDigit = true;
    public boolean shadow = false;

    private transient long cachedBits;
    private transient int cachedDecimals = -1;
    private transient String cachedNumber;
    private transient long otherCachedBits;
    private transient int otherCachedDecimals = -1;
    private transient String otherCachedNumber;

    public void repair() {
        prefixMode = valid(prefixMode, PREFIX_VALUES, "standard");
        suffixMode = valid(suffixMode, SUFFIX_VALUES, "standard");
        separatorMode = valid(separatorMode, SEPARATOR_VALUES, "colon");
        if (appearance == null) appearance = new TextAppearance();
        appearance.repair();
        expireTicks = Math.max(0, Math.min(20, expireTicks));
        customSeparator = sanitize(customSeparator, SUFFIX_LIMIT);
        customPrefix = sanitize(customPrefix, PREFIX_LIMIT);
        customSuffix = sanitize(customSuffix, SUFFIX_LIMIT);
        decimals = Math.max(0, Math.min(4, decimals));
        prefixColor = PvPOverlayConfig.normalizeColorHex(prefixColor, "#FFFFFF");
        valueColor = PvPOverlayConfig.normalizeColorHex(valueColor, "#FFFFFF");
        suffixColor = PvPOverlayConfig.normalizeColorHex(suffixColor, "#FFFFFF");
        lastDigitColor = PvPOverlayConfig.normalizeColorHex(lastDigitColor, "#888888");
    }

    private static String valid(String value, Set<String> allowed, String fallback) {
        return value != null && allowed.contains(value) ? value : fallback;
    }

    /** Reject formatting controls, malformed Unicode and invisible directional controls. */
    public static String sanitize(String input, int limit) {
        if (input == null || limit <= 0) return "";
        StringBuilder out = new StringBuilder();
        int count = 0;
        for (int i = 0; i < input.length() && count < limit;) {
            int cp = input.codePointAt(i);
            i += Character.charCount(cp);
            int type = Character.getType(cp);
            if (cp == 0xA7 || cp == 0x034F || cp == 0x115F || cp == 0x1160 ||
                    cp == 0x3164 || cp == 0xFFA0 || cp == 0x2800 ||
                    (cp >= 0xFE00 && cp <= 0xFE0F) || (cp >= 0xE0100 && cp <= 0xE01EF) ||
                    Character.isISOControl(cp) || type == Character.FORMAT ||
                    type == Character.SURROGATE || type == Character.LINE_SEPARATOR ||
                    type == Character.PARAGRAPH_SEPARATOR || type == Character.UNASSIGNED) {
                continue;
            }
            out.appendCodePoint(type == Character.SPACE_SEPARATOR ? ' ' : cp);
            count++;
        }
        return out.toString();
    }

    public String separator() {
        return TextAppearance.separator(separatorMode,customSeparator);
    }

    public String formatNumber(double distance) {
        if (!Double.isFinite(distance) || distance < 0) return "-";
        long bits = Double.doubleToLongBits(distance);
        if (cachedNumber == null || cachedBits != bits || cachedDecimals != decimals) {
            if (otherCachedNumber != null && otherCachedBits == bits && otherCachedDecimals == decimals) {
                return otherCachedNumber;
            }
            otherCachedBits = cachedBits;
            otherCachedDecimals = cachedDecimals;
            otherCachedNumber = cachedNumber;
            cachedNumber = String.format(Locale.US, "%." + decimals + "f", distance);
            cachedBits = bits;
            cachedDecimals = decimals;
        }
        return cachedNumber;
    }
}
