package com.example.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import java.util.ArrayList;
import java.util.List;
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

    public static DistanceDisplay.Line aimLine(MissAnalysisSettings settings, double gap) {
        return DistanceDisplay.line(MissAnalysisSettings.AIM_DISPLAY_ID, settings.aimDisplay, gap);
    }

    public static String angleSuffixOption(String mode) {
        return switch (mode) {
            case "standard" -> "°";
            case "lower" -> Component.translatable("overlay.pvp-overlay.angle.degrees").getString();
            case "capital" -> Component.translatable("overlay.pvp-overlay.angle.degrees_capital").getString();
            case "b" -> Component.translatable("overlay.pvp-overlay.angle.abbreviation").getString();
            default -> Component.translatable("option.pvp-overlay."+mode).getString();
        };
    }

    public static RenderLine renderDistance(MissAnalysisSettings s, double gap, boolean generic) {
        return new RenderLine(List.of(line(s,gap,generic)));
    }

    public static RenderLine renderAim(MissAnalysisSettings s, double gap, double degrees) {
        DistanceDisplay.Line base = aimLine(s,gap);
        if ("blocks".equals(s.aimMode)) return new RenderLine(List.of(base));
        boolean shadow = s.aimDisplay.shadow;
        DistanceDisplaySettings angle = s.aimAngleDisplay;
        String suffix = switch (angle.suffixMode) {
            case "none" -> "";
            case "custom" -> angle.customSuffix.strip();
            default -> angleSuffixOption(angle.suffixMode);
        };
        String number = angle.formatNumber(degrees);
        if (number.equals("-")) suffix="";
        if (!suffix.isEmpty() && angle.spaceBeforeSuffix) suffix=" "+suffix;
        String last="";
        if (angle.highlightLastDigit && angle.decimals>0 && !number.equals("-")) {
            last=number.substring(number.length()-1);
            number=number.substring(0,number.length()-1);
        }
        boolean both="both".equals(s.aimMode);
        var parts=new ArrayList<DistanceDisplay.Line>(4);
        int joinColor=PvPOverlayConfig.parseRgb(s.aimJoinColor,0xFFFFFFFF);
        if (both) {
            parts.add(base);
            String join=switch (s.aimJoin) {
                case "slash" -> " / ";
                case "pipe" -> " | ";
                case "comma" -> ", ";
                case "space" -> " ";
                case "custom" -> s.aimCustomJoin;
                default -> " (";
            };
            parts.add(literal(join,joinColor,shadow));
        }
        parts.add(new DistanceDisplay.Line(both?"":base.prefix(),number,last,suffix,
                base.prefixColor(),PvPOverlayConfig.parseRgb(angle.valueColor,0xFFFF5555),
                PvPOverlayConfig.parseRgb(angle.lastDigitColor,0xFF888888),
                PvPOverlayConfig.parseRgb(angle.suffixColor,0xFFFFFFFF),shadow));
        if (both && "parentheses".equals(s.aimJoin)) parts.add(literal(")",joinColor,shadow));
        return new RenderLine(List.copyOf(parts));
    }

    private static DistanceDisplay.Line literal(String text,int color,boolean shadow) {
        return new DistanceDisplay.Line(text,"","","",color,color,color,color,shadow);
    }

    public record RenderLine(List<DistanceDisplay.Line> parts) {
        public int width(Minecraft mc) {
            int width=0; boolean shadow=false;
            for (var p:parts) {
                width+=p.width(mc)-(p.shadow()?1:0);
                shadow|=p.shadow();
            }
            return width+(shadow?1:0);
        }

        public void draw(GuiGraphics graphics,Minecraft mc,int x,int y) {
            for (var p:parts) {
                p.draw(graphics,mc,x,y);
                x+=p.width(mc)-(p.shadow()?1:0);
            }
        }

        public int worstWidth(Minecraft mc,int digitWidth) {
            int width=0; boolean shadow=false;
            for (var p:parts) {
                width+=mc.font.width(p.prefix())+mc.font.width(p.suffix());
                shadow|=p.shadow();
                for (String part:List.of(p.number(),p.last())) {
                    for (int i=0;i<part.length();i++) {
                        char c=part.charAt(i);
                        width+=c>='0' && c<='9'?digitWidth:mc.font.width(String.valueOf(c));
                    }
                }
            }
            return width+(shadow?1:0);
        }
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
        if (settings.aimEnabled) {
            // The unsigned angle is at most 180°, and the block gap at most 1.
            // Reserve enough for the currently configured mode with any possible digits.
            numeric = Math.max(numeric, renderAim(settings,1,180).worstWidth(mc,digitWidth));
        }
        return Math.max(numeric, Math.max(line(settings, Double.NaN, false).width(mc),
                settings.showNoTarget ? line(settings, Double.NaN, true).width(mc) : 0));
    }
}
