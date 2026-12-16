package com.example.client;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

public final class MissAnalysisDisplay {
    private MissAnalysisDisplay() {}

    public static DistanceDisplay.Line line(MissAnalysisSettings settings, double gap, boolean genericMiss) {
        DistanceDisplaySettings s = settings.display;
        DistanceDisplay.Line base = DistanceDisplay.line(PvPOverlayConfig.MODULE_MISS_ANALYSIS, s, gap);
        if (Double.isFinite(gap)) {
            return new DistanceDisplay.Line(base.prefix(), "+" + base.number(), base.last(), base.suffix(),
                    base.prefixColor(), base.valueColor(), base.lastColor(), base.suffixColor(), base.shadow());
        }
        String placeholder = genericMiss
                ? Component.translatable("overlay.pvp-overlay.miss_analysis.generic").getString() : "-";
        // "Miss" alone conveys that there was no measured distance; no fictitious units.
        return new DistanceDisplay.Line(genericMiss ? "" : base.prefix(), placeholder, "", "",
                base.prefixColor(), base.valueColor(), base.lastColor(), base.suffixColor(), base.shadow());
    }

    public static int stableWidth(Minecraft mc, MissAnalysisSettings settings) {
        DistanceDisplay.Line example = line(settings, settings.extraBlocks, false);
        int digitWidth = 0;
        for (int i = 0; i <= 9; i++) digitWidth = Math.max(digitWidth, mc.font.width(Integer.toString(i)));
        int decimals = settings.display.decimals;
        int numberWidth = mc.font.width("+") + digitWidth * (1 + decimals)
                + (decimals > 0 ? mc.font.width(".") : 0);
        int numeric = mc.font.width(example.prefix()) + numberWidth + mc.font.width(example.suffix())
                + (example.shadow() ? 1 : 0);
        return Math.max(numeric, Math.max(line(settings, Double.NaN, false).width(mc),
                settings.showNoTarget ? line(settings, Double.NaN, true).width(mc) : 0));
    }
}
