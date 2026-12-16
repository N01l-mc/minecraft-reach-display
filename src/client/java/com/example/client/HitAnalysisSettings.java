package com.example.client;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

public final class HitAnalysisSettings {
    public static final int DEFAULT_DISPLAY_TICKS = 10;
    public static final int MIN_DISPLAY_TICKS = 1;
    public static final int MAX_DISPLAY_TICKS = 20;
    public static final int LABEL_LIMIT = 32;
    private static final Set<String> PREFIX_MODES = Set.of(DistanceDisplaySettings.PREFIX_OPTIONS);

    public int displayTicks = DEFAULT_DISPLAY_TICKS;
    public boolean showCooldown = false;
    public boolean showKind = true;
    public String separatorMode="colon",customSeparator="";
    public String chargeJoin="parentheses",customChargeJoin="";
    public String chargeSuffixMode="standard",customChargeSuffix="";
    public boolean chargeSpaceBeforeSuffix=false,chargeHighlight=false,chargeOwnColor=false;
    public String chargeColor="#FFFFFF",chargeSuffixColor="#FFFFFF",chargeLastColor="#888888";
    public TextAppearance appearance=new TextAppearance();
    public int cooldownDecimals = 0;
    public boolean shadow = false;
    public String prefixMode = "standard";
    public String customPrefix = "";
    public String prefixColor = "#FFFFFF";
    public Map<String, Style> styles = new LinkedHashMap<>();

    public HitAnalysisSettings() {
        repair();
    }

    public void repair() {
        displayTicks = Math.max(MIN_DISPLAY_TICKS, Math.min(MAX_DISPLAY_TICKS, displayTicks));
        cooldownDecimals = Math.max(0, Math.min(4, cooldownDecimals));
        if (prefixMode == null || !PREFIX_MODES.contains(prefixMode)) prefixMode = "standard";
        customPrefix = DistanceDisplaySettings.sanitize(customPrefix, LABEL_LIMIT).strip();
        prefixColor = PvPOverlayConfig.normalizeColorHex(prefixColor, "#FFFFFF");
        separatorMode=TextAppearance.valid(separatorMode,DistanceDisplaySettings.SEPARATOR_OPTIONS,"colon");
        customSeparator=DistanceDisplaySettings.sanitize(customSeparator,16);
        chargeJoin=TextAppearance.valid(chargeJoin,MissAnalysisSettings.AIM_JOINS,"parentheses");
        customChargeJoin=DistanceDisplaySettings.sanitize(customChargeJoin,16);
        chargeSuffixMode=TextAppearance.valid(chargeSuffixMode,new String[]{"standard","none","custom"},"standard");
        customChargeSuffix=DistanceDisplaySettings.sanitize(customChargeSuffix,16);
        chargeColor=PvPOverlayConfig.normalizeColorHex(chargeColor,"#FFFFFF");
        chargeSuffixColor=PvPOverlayConfig.normalizeColorHex(chargeSuffixColor,"#FFFFFF");
        chargeLastColor=PvPOverlayConfig.normalizeColorHex(chargeLastColor,"#888888");
        if(!showKind)showCooldown=true;
        if(appearance==null)appearance=new TextAppearance();
        appearance.repair();
        if (styles == null) styles = new LinkedHashMap<>();

        Map<String, Style> repaired = new LinkedHashMap<>();
        for (HitAnalysis.Kind kind : HitAnalysis.Kind.values()) {
            Style style = styles.get(kind.id);
            if (style == null) style = new Style(kind.defaultColor);
            style.customLabel = DistanceDisplaySettings.sanitize(style.customLabel, LABEL_LIMIT).strip();
            style.color = PvPOverlayConfig.normalizeColorHex(style.color, kind.defaultColor);
            repaired.put(kind.id, style);
        }
        styles = repaired;
    }

    public Style style(HitAnalysis.Kind kind) {
        return styles.get(kind.id);
    }

    public static final class Style {
        public String customLabel = "";
        public String color = "#FFFFFF";

        public Style() {}
        public Style(String color) { this.color = color; }
    }
}
