package com.example.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

public final class HitAnalysisDisplay {
    private HitAnalysisDisplay() {}

    public static String defaultLabel(HitAnalysis.Kind kind) {
        return Component.translatable("overlay.pvp-overlay.hit_analysis." + kind.id).getString();
    }

    private static String label(HitAnalysisSettings settings, HitAnalysis.Kind kind) {
        String custom = settings.style(kind).customLabel;
        return custom.isEmpty() ? defaultLabel(kind) : custom;
    }

    public static String prefix(HitAnalysisSettings settings) {
        String value = switch (settings.prefixMode) {
            case "none" -> "";
            case "custom" -> settings.customPrefix;
            default -> Component.translatable("overlay.pvp-overlay.hit_analysis.prefix").getString();
        };
        return value.isEmpty() ? "" : value + ": ";
    }

    public static Line line(HitAnalysisSettings settings, HitAnalysis.Kind kind, double cooldown) {
        String value = kind == null ? "-" : label(settings, kind);
        if (kind != null && settings.showCooldown && Double.isFinite(cooldown) && cooldown >= 0) {
            value += " (" + String.format(java.util.Locale.US, "%." + settings.cooldownDecimals + "f",
                    Math.min(100.0, cooldown)) + "%)";
        }
        int color = kind == null ? 0xFFFFFFFF
                : PvPOverlayConfig.parseRgb(settings.style(kind).color, 0xFFFFFFFF);
        return new Line(prefix(settings), value,
                PvPOverlayConfig.parseRgb(settings.prefixColor, 0xFFFFFFFF), color, settings.shadow);
    }

    public static int stableWidth(Minecraft minecraft, HitAnalysisSettings settings) {
        int longest = minecraft.font.width("-");
        int maxDigit = 0;
        for (int i = 0; i <= 9; i++) {
            maxDigit = Math.max(maxDigit, minecraft.font.width(Integer.toString(i)));
        }
        int cooldownWidth = settings.showCooldown
                ? minecraft.font.width(" (%)") + (3 + settings.cooldownDecimals) * maxDigit
                    + (settings.cooldownDecimals > 0 ? minecraft.font.width(".") : 0) : 0;
        for (HitAnalysis.Kind kind : HitAnalysis.Kind.values()) {
            longest = Math.max(longest, minecraft.font.width(label(settings, kind)) + cooldownWidth);
        }
        return minecraft.font.width(prefix(settings)) + longest + (settings.shadow ? 1 : 0);
    }

    public record Line(String prefix, String value, int prefixColor, int valueColor, boolean shadow) {
        public int width(Minecraft mc) {
            return mc.font.width(prefix) + mc.font.width(value) + (shadow ? 1 : 0);
        }

        public void draw(GuiGraphics graphics, Minecraft mc, int x, int y) {
            if (!prefix.isEmpty()) graphics.drawString(mc.font, prefix, x, y, prefixColor, shadow);
            graphics.drawString(mc.font, value, x + mc.font.width(prefix), y, valueColor, shadow);
        }
    }
}
