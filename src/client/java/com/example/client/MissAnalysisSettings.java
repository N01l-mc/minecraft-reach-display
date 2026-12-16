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
    public boolean aimEnabled = true;
    public int aimToleranceTenths = DEFAULT_AIM_TENTHS;
    public DistanceDisplaySettings aimDisplay = defaultDisplay();
    public DistanceDisplaySettings display = defaultDisplay();

    public static DistanceDisplaySettings defaultDisplay() {
        DistanceDisplaySettings s = new DistanceDisplaySettings();
        s.decimals = 3;
        s.highlightLastDigit = false;
        s.valueColor = "#FF5555";
        return s;
    }

    public double aimTolerance() { return aimToleranceTenths / 10.0; }

    public void repair() {
        displayTicks = Math.max(1, Math.min(20, displayTicks));
        extraBlocks = Math.max(1, Math.min(3, extraBlocks));
        if (display == null) display = defaultDisplay();
        display.repair();
        aimToleranceTenths = Math.max(1, Math.min(10, aimToleranceTenths));
        if (aimDisplay == null) aimDisplay = defaultDisplay();
        aimDisplay.repair();
    }
}
