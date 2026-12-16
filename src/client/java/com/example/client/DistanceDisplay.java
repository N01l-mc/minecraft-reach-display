package com.example.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

public final class DistanceDisplay {
    private DistanceDisplay() {}

    public static String prefixOption(String moduleId, String option) {
        String key = "overlay.pvp-overlay.distance." + moduleId + ".";
        return switch (option) {
            case "none", "custom" -> tr("option.pvp-overlay." + option);
            case "standard" -> tr("overlay.pvp-overlay." + moduleId);
            default -> tr(key + option);
        };
    }

    public static String suffixOption(String option) {
        return switch (option) {
            case "none", "custom" -> tr("option.pvp-overlay." + option);
            case "standard" -> tr("overlay.pvp-overlay.blocks");
            case "b", "B" -> option;
            default -> tr("overlay.pvp-overlay.distance.unit." + option);
        };
    }

    private static String tr(String key) {
        return Component.translatable(key).getString();
    }

    public static Line line(String moduleId, DistanceDisplaySettings s, double distance) {
        String prefix = switch (s.prefixMode) {
            case "none" -> "";
            case "custom" -> s.customPrefix.strip();
            default -> prefixOption(moduleId, s.prefixMode);
        };
        String suffix = switch (s.suffixMode) {
            case "none" -> "";
            case "custom" -> s.customSuffix.strip();
            default -> suffixOption(s.suffixMode);
        };
        if (!prefix.isEmpty()) prefix += s.separator();
        if (!suffix.isEmpty() && s.spaceBeforeSuffix) suffix = " " + suffix;

        String number = s.formatNumber(distance);
        if (number.equals("-")) suffix = "";
        String last = "";
        if (s.highlightLastDigit && s.decimals > 0 && !number.equals("-")) {
            last = number.substring(number.length() - 1);
            number = number.substring(0, number.length() - 1);
        }
        return new Line(prefix, number, last, suffix,
                PvPOverlayConfig.parseRgb(s.prefixColor, 0xFFFFFFFF),
                PvPOverlayConfig.parseRgb(s.valueColor, 0xFFFFFFFF),
                PvPOverlayConfig.parseRgb(s.lastDigitColor, 0xFF888888),
                PvPOverlayConfig.parseRgb(s.suffixColor, 0xFFFFFFFF), s.shadow);
    }

    public record Line(String prefix, String number, String last, String suffix,
                       int prefixColor, int valueColor, int lastColor, int suffixColor, boolean shadow) {
        public Line opacity(int percent) {
            return new Line(prefix,number,last,suffix,TextAppearance.opacity(prefixColor,percent),
                    TextAppearance.opacity(valueColor,percent),TextAppearance.opacity(lastColor,percent),
                    TextAppearance.opacity(suffixColor,percent),shadow);
        }
        public int width(Minecraft mc) {
            return mc.font.width(prefix) + mc.font.width(number) + mc.font.width(last)
                    + mc.font.width(suffix) + (shadow ? 1 : 0);
        }

        public void draw(GuiGraphics graphics, Minecraft mc, int x, int y) {
            x = segment(graphics, mc, prefix, x, y, prefixColor);
            x = segment(graphics, mc, number, x, y, valueColor);
            x = segment(graphics, mc, last, x, y, lastColor);
            segment(graphics, mc, suffix, x, y, suffixColor);
        }

        private int segment(GuiGraphics graphics, Minecraft mc, String text, int x, int y, int color) {
            if (!text.isEmpty() && (color >>> 24) > 0) {
                graphics.drawString(mc.font, Component.literal(text), x, y, color, shadow);
            }
            return x + mc.font.width(text);
        }
    }
}
