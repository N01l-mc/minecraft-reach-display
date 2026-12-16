package com.example.client;

public final class MissAnalysisSettings {
    public static final int DEFAULT_DISPLAY_TICKS = 10;
    public static final int DEFAULT_EXTRA_BLOCKS = 3;
    public int displayTicks = DEFAULT_DISPLAY_TICKS;
    public int extraBlocks = DEFAULT_EXTRA_BLOCKS;
    public boolean playersOnly = true;
    public boolean showNoTarget = true;
    public DistanceDisplaySettings display = defaultDisplay();

    public static DistanceDisplaySettings defaultDisplay() {
        DistanceDisplaySettings s = new DistanceDisplaySettings();
        s.decimals = 3;
        s.highlightLastDigit = false;
        s.valueColor = "#FF5555";
        return s;
    }

    public void repair() {
        displayTicks = Math.max(1, Math.min(20, displayTicks));
        extraBlocks = Math.max(1, Math.min(3, extraBlocks));
        if (display == null) display = defaultDisplay();
        display.repair();
    }
}
