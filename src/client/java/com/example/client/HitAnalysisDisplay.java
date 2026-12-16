package com.example.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import java.util.ArrayList;
import java.util.List;

public final class HitAnalysisDisplay {
    private HitAnalysisDisplay() {}
    public static String defaultLabel(HitAnalysis.Kind kind) {
        return Component.translatable("overlay.pvp-overlay.hit_analysis."+kind.id).getString();
    }
    private static String label(HitAnalysisSettings s,HitAnalysis.Kind kind){
        String custom=s.style(kind).customLabel;
        return custom.isEmpty()?defaultLabel(kind):custom;
    }
    public static String prefix(HitAnalysisSettings s){
        String standard=Component.translatable("overlay.pvp-overlay.hit_analysis.prefix").getString();
        String value=switch(s.prefixMode){
            case "none" -> "";case "custom" -> s.customPrefix;case "short" -> Component.translatable("overlay.pvp-overlay.hit_analysis.short").getString();
            case "upper" -> standard.toUpperCase(java.util.Locale.ROOT);case "lower" -> standard.toLowerCase(java.util.Locale.ROOT);default -> standard;
        };
        return value.isEmpty()?"":value+TextAppearance.separator(s.separatorMode,s.customSeparator);
    }
    public static Line line(HitAnalysisSettings s,HitAnalysis.Kind kind,double cooldown){
        int pc=PvPOverlayConfig.parseRgb(s.prefixColor,0xFFFFFFFF);
        int color=kind==null?0xFFFFFFFF:PvPOverlayConfig.parseRgb(s.style(kind).color,0xFFFFFFFF);
        String prefix=prefix(s);
        boolean hasCharge=kind!=null&&kind.supportsCooldown()&&s.showCooldown&&Double.isFinite(cooldown)&&cooldown>=0;
        String label=kind==null?s.appearance.idleText():s.showKind?label(s,kind):"";
        if(!hasCharge&&label.isEmpty())label=s.appearance.idleText();
        var parts=new ArrayList<DistanceDisplay.Line>();
        parts.add(new DistanceDisplay.Line(prefix,label,"","",pc,color,color,color,s.shadow));
        String value=label;
        if(hasCharge){
            String join=label.isEmpty()?"":MissAnalysisDisplay.join(s.chargeJoin,s.customChargeJoin);
            String end=!label.isEmpty()&&"parentheses".equals(s.chargeJoin)?")":"";
            String suffix=switch(s.chargeSuffixMode){case "none" -> "";case "custom" -> s.customChargeSuffix.strip();default -> "%";};
            if(s.chargeSpaceBeforeSuffix&&!suffix.isEmpty())suffix=" "+suffix;
            String number=String.format(java.util.Locale.US,"%."+s.cooldownDecimals+"f",Math.min(100,cooldown));
            String last="";
            if(s.chargeHighlight&&s.cooldownDecimals>0){last=number.substring(number.length()-1);number=number.substring(0,number.length()-1);}
            int nc=s.chargeOwnColor?PvPOverlayConfig.parseRgb(s.chargeColor,color):color;
            int sc=s.chargeOwnColor?PvPOverlayConfig.parseRgb(s.chargeSuffixColor,color):color;
            parts.add(new DistanceDisplay.Line(join,number,last,suffix,color,nc,
                    PvPOverlayConfig.parseRgb(s.chargeLastColor,0xFF888888),sc,s.shadow));
            if(!end.isEmpty())parts.add(MissAnalysisDisplay.literal(end,color,s.shadow));
            value+=join+number+last+suffix+end;
        }
        return new Line(prefix,value,pc,color,s.shadow,new MissAnalysisDisplay.RenderLine(List.copyOf(parts)));
    }
    public static int stableWidth(Minecraft mc,HitAnalysisSettings s){
        int digitWidth=0;for(int i=0;i<10;i++)digitWidth=Math.max(digitWidth,mc.font.width(Integer.toString(i)));
        int width=line(s,null,-1).width(mc);
        for(var kind:HitAnalysis.Kind.values()){
            width=Math.max(width,line(s,kind,100).rendered().worstWidth(mc,digitWidth));
            width=Math.max(width,line(s,kind,-1).width(mc));
        }
        return width;
    }
    public record Line(String prefix,String value,int prefixColor,int valueColor,boolean shadow,MissAnalysisDisplay.RenderLine rendered){
        public int width(Minecraft mc){return rendered.width(mc);}
        public void draw(GuiGraphics graphics,Minecraft mc,int x,int y){rendered.draw(graphics,mc,x,y);}
    }
}
