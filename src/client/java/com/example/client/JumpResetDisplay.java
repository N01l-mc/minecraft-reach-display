package com.example.client;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

public final class JumpResetDisplay {
    private JumpResetDisplay(){}
    public static DistanceDisplay.Line line(PvPOverlayConfig cfg,Long ticks){
        JumpResetSettings s=cfg.jumpText;
        String prefix=switch(s.prefixMode){
            case "none" -> "";case "custom" -> s.customPrefix.strip();
            default -> DistanceDisplay.prefixOption(PvPOverlayConfig.MODULE_JUMP_RESET,s.prefixMode);
        };
        if(!prefix.isEmpty())prefix+=TextAppearance.separator(s.separatorMode,s.customSeparator);
        int prefixColor=PvPOverlayConfig.parseRgb(s.prefixColor,0xFFFFFFFF);
        if(ticks==null)return new DistanceDisplay.Line(prefix,s.appearance.idleText(),"","",prefixColor,0xFFFFFFFF,0xFFFFFFFF,0xFFFFFFFF,s.shadow);
        String phase=ticks==0?"perfect":ticks<0?"early":"late";
        String label=ticks==0?s.perfectLabel:ticks<0?s.earlyLabel:s.lateLabel;
        if(label.isBlank())label=Component.translatable("overlay.pvp-overlay.jump_reset."+phase).getString();
        int phaseColor=PvPOverlayConfig.parseRgb(ticks==0?cfg.jumpResetPerfectColor:ticks<0?cfg.jumpResetEarlyColor:cfg.jumpResetLateColor,0xFFFFFFFF);
        if(ticks==0)return new DistanceDisplay.Line(prefix,label,"","",prefixColor,phaseColor,phaseColor,phaseColor,s.shadow);
        long amount=Math.abs(ticks);
        String unit=switch(cfg.jumpResetUnitMode){
            case 1 -> amount==1?"tick":"ticks";case 2 -> amount==1?"Tick":"Ticks";
            case 3 -> "";case 4 -> "t";case 5 -> s.customUnit.strip();default -> "T";
        };
        if(!unit.isEmpty()&&s.spaceBeforeUnit)unit=" "+unit;
        String number=(s.showSign?(ticks<0?"-":"+"):"")+amount;
        // The middle slot is the phase label and the next slot is the signed number.
        return new DistanceDisplay.Line(prefix,cfg.jumpResetShowTimingLabels?label+" ":"",number,unit,prefixColor,
                phaseColor,s.separateValueColors?PvPOverlayConfig.parseRgb(s.numberColor,0xFFFFFFFF):phaseColor,
                s.separateValueColors?PvPOverlayConfig.parseRgb(s.unitColor,0xFFFFFFFF):phaseColor,s.shadow);
    }
    public static int stableWidth(Minecraft mc,PvPOverlayConfig cfg){
        int width=line(cfg,null).width(mc);
        for(long i=-cfg.jumpResetPairWindowTicks;i<=cfg.jumpResetPairWindowTicks;i++)
            width=Math.max(width,line(cfg,i).width(mc));
        return width;
    }
}
