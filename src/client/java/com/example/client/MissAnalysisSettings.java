package com.example.client;

public final class MissAnalysisSettings {
    public static final int DEFAULT_DISPLAY_TICKS = 10;
    public static final int DEFAULT_EXTRA_BLOCKS = 3;
    public static final String AIM_DISPLAY_ID = "aim_miss";
    public static final int DEFAULT_AIM_TENTHS = 5;
    public int displayTicks = DEFAULT_DISPLAY_TICKS;
    public int extraBlocks = DEFAULT_EXTRA_BLOCKS;
    public boolean playersOnly = true;
    public boolean showNoTarget = true;
    public String genericLabel="";
    public boolean genericOwnColor=false,distanceShowSign=true,angleFirst=false;
    public String genericColor="#FF5555";
    public TextAppearance appearance=new TextAppearance();
    public boolean aimEnabled = true;
    public int aimToleranceTenths = DEFAULT_AIM_TENTHS;
    public DistanceDisplaySettings aimDisplay = defaultDisplay();
    public DistanceDisplaySettings aimAngleDisplay = defaultAngleDisplay();
    public static final String[] AIM_MODES = {"blocks", "degrees", "both"};
    public static final String[] ANGLE_SUFFIXES = {"standard", "lower", "capital", "b", "none", "custom"};
    public static final String[] AIM_JOINS = {"parentheses", "slash", "pipe", "comma", "space", "custom"};
    public String aimMode = "blocks";
    public String aimJoin = "parentheses";
    public String aimCustomJoin = "";
    public String aimJoinColor = "#FFFFFF";
    public DistanceDisplaySettings display = defaultDisplay();

    public static DistanceDisplaySettings defaultDisplay() {
        DistanceDisplaySettings s = new DistanceDisplaySettings();
        s.decimals = 3;
        s.highlightLastDigit = false;
        s.valueColor = "#FF5555";
        return s;
    }

    public static DistanceDisplaySettings defaultAngleDisplay() {
        DistanceDisplaySettings s = defaultDisplay();
        s.decimals = 2;
        s.spaceBeforeSuffix = false;
        return s;
    }

    public void resetAimText() {
        aimDisplay = defaultDisplay();
        aimAngleDisplay = defaultAngleDisplay();
        aimMode = "blocks";
        aimJoin = "parentheses";
        aimCustomJoin = "";
        aimJoinColor = "#FFFFFF";
        angleFirst=false;
    }

    public double aimTolerance() { return aimToleranceTenths / 10.0; }

    public void repair() {
        genericLabel=DistanceDisplaySettings.sanitize(genericLabel,32);
        genericColor=PvPOverlayConfig.normalizeColorHex(genericColor,"#FF5555");
        if(appearance==null)appearance=new TextAppearance();
        appearance.repair();
        displayTicks = Math.max(1, Math.min(20, displayTicks));
        extraBlocks = Math.max(1, Math.min(3, extraBlocks));
        if (display == null) display = defaultDisplay();
        display.repair();
        aimToleranceTenths = Math.max(1, Math.min(10, aimToleranceTenths));
        if (aimDisplay == null) aimDisplay = defaultDisplay();
        aimDisplay.repair();
        if (aimAngleDisplay == null) aimAngleDisplay = defaultAngleDisplay();
        aimAngleDisplay.repair();
        aimAngleDisplay.suffixMode = valid(aimAngleDisplay.suffixMode, ANGLE_SUFFIXES, "standard");
        aimMode = valid(aimMode, AIM_MODES, "blocks");
        aimJoin = valid(aimJoin, AIM_JOINS, "parentheses");
        aimCustomJoin = DistanceDisplaySettings.sanitize(aimCustomJoin, DistanceDisplaySettings.SUFFIX_LIMIT);
        aimJoinColor = PvPOverlayConfig.normalizeColorHex(aimJoinColor, "#FFFFFF");
    }

    private static String valid(String value, String[] choices, String fallback) {
        for (String choice : choices) if (choice.equals(value)) return choice;
        return fallback;
    }
}
