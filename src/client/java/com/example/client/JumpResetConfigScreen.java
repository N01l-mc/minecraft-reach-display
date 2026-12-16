package com.example.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import java.util.List;

public final class JumpResetConfigScreen extends OverlaySettingsScreen {
    public JumpResetConfigScreen(Screen parent){super(parent,Component.translatable("screen.pvp-overlay.jump_reset_config.title"));}
    @Override protected int headerHeight(){return "custom".equals(TestModClient.getJumpResetSettings().appearance.idleMode)?95:80;}
    private static String tr(String key){return Component.translatable(key).getString();}
    private static Component label(String key){return Component.translatable("button.pvp-overlay.distance."+key);}
    private static final String[] UNITS={"3","0","4","2","1","5"};
    private String unitLabel(String index){
        return switch(index){case "3"->tr("option.pvp-overlay.none");case "0"->"T";case "4"->"t";case "2"->"Ticks";case "1"->"ticks";default->tr("option.pvp-overlay.custom");};
    }
    private void changed(){TestModClient.jumpTextChanged();}
    @Override protected void defineRows(){
        var c=TestModClient.getConfig();var s=c.jumpText;
        actionRow(()->toggleText("button.pvp-overlay.show_jump_reset",c.showJumpReset),TestModClient::toggleShowJumpReset);
        actionRow(()->toggleText("button.pvp-overlay.jump_reset_require_sprint",c.jumpResetRequireSprint),TestModClient::toggleJumpResetRequireSprint);
        sliderRow("slider.pvp-overlay.jump_reset_pair_window",0,10,c.jumpResetPairWindowTicks,TestModClient::setJumpResetPairWindowTicks,6,
                Component.translatable("label.pvp-overlay.jump_reset_pair_window"));
        sliderRow("slider.pvp-overlay.jump_reset_display_ticks",1,20,c.jumpResetDisplayTicks,TestModClient::setJumpResetDisplayTicks,10,
                Component.translatable("label.pvp-overlay.jump_reset_display_ticks"));
        choice("button.pvp-overlay.distance.prefix",s.prefixMode,DistanceDisplaySettings.PREFIX_OPTIONS,
                v->DistanceDisplay.prefixOption(PvPOverlayConfig.MODULE_JUMP_RESET,v),v->s.prefixMode=v,this::changed);
        if("custom".equals(s.prefixMode))textInput(label("custom_prefix"),()->s.customPrefix,v->s.customPrefix=v,32,this::changed);
        if(!"none".equals(s.prefixMode)){
            choice("button.pvp-overlay.distance.separator",s.separatorMode,DistanceDisplaySettings.SEPARATOR_OPTIONS,
                    v->tr("option.pvp-overlay.separator."+v),v->s.separatorMode=v,this::changed);
            if("custom".equals(s.separatorMode))textInput(label("custom_separator"),()->s.customSeparator,v->s.customSeparator=v,16,this::changed);
            textColor(label("prefix_color"),()->s.prefixColor,v->s.prefixColor=v,"#FFFFFF",this::changed);
        }
        actionRow(()->toggleText("button.pvp-overlay.jump_reset_show_timing_labels",c.jumpResetShowTimingLabels),TestModClient::toggleJumpResetShowTimingLabels);
        actionRow(()->toggleText("button.pvp-overlay.show_sign",s.showSign),()->{s.showSign=!s.showSign;changed();});
        choice("button.pvp-overlay.jump_reset_unit",""+c.jumpResetUnitMode,UNITS,this::unitLabel,v->c.jumpResetUnitMode=Integer.parseInt(v),this::changed);
        if(c.jumpResetUnitMode==5)textInput(label("custom_suffix"),()->s.customUnit,v->s.customUnit=v,16,this::changed);
        if(c.jumpResetUnitMode!=3)actionRow(()->toggleText("button.pvp-overlay.distance.space_suffix",s.spaceBeforeUnit),()->{s.spaceBeforeUnit=!s.spaceBeforeUnit;changed();});
        textInput(Component.translatable("label.pvp-overlay.hit_analysis.custom_label",Component.translatable("overlay.pvp-overlay.jump_reset.perfect")),()->s.perfectLabel,v->s.perfectLabel=v,32,this::changed);
        textColor(Component.translatable("overlay.pvp-overlay.jump_reset.perfect"),()->c.jumpResetPerfectColor,v->c.jumpResetPerfectColor=v,PvPOverlayConfig.DEFAULT_JUMP_RESET_PERFECT_COLOR,this::changed);
        if(c.jumpResetShowTimingLabels){
            textInput(Component.translatable("label.pvp-overlay.hit_analysis.custom_label",Component.translatable("overlay.pvp-overlay.jump_reset.early")),()->s.earlyLabel,v->s.earlyLabel=v,32,this::changed);
            textInput(Component.translatable("label.pvp-overlay.hit_analysis.custom_label",Component.translatable("overlay.pvp-overlay.jump_reset.late")),()->s.lateLabel,v->s.lateLabel=v,32,this::changed);
        }
        textColor(Component.translatable("overlay.pvp-overlay.jump_reset.early"),()->c.jumpResetEarlyColor,v->c.jumpResetEarlyColor=v,PvPOverlayConfig.DEFAULT_JUMP_RESET_EARLY_COLOR,this::changed);
        textColor(Component.translatable("overlay.pvp-overlay.jump_reset.late"),()->c.jumpResetLateColor,v->c.jumpResetLateColor=v,PvPOverlayConfig.DEFAULT_JUMP_RESET_LATE_COLOR,this::changed);
        actionRow(()->toggleText("button.pvp-overlay.separate_colors",s.separateValueColors),()->{s.separateValueColors=!s.separateValueColors;changed();});
        if(s.separateValueColors){
            textColor(label("value_color"),()->s.numberColor,v->s.numberColor=v,"#FFFFFF",this::changed);
            if(c.jumpResetUnitMode!=3)textColor(label("suffix_color"),()->s.unitColor,v->s.unitColor=v,"#FFFFFF",this::changed);
        }
        actionRow(()->toggleText("button.pvp-overlay.distance.shadow",s.shadow),()->{s.shadow=!s.shadow;changed();});
        appearanceRows(s.appearance,this::changed);
        navigationRow(Component.translatable("button.pvp-overlay.reset_text"),()->confirmReset(Component.translatable("screen.pvp-overlay.confirm_reset.distance"),TestModClient::resetJumpText));
        navigationRow(Component.translatable("button.pvp-overlay.reset_module"),()->confirmReset(Component.translatable("screen.pvp-overlay.confirm_reset.module"),TestModClient::resetJumpSettings));
    }
    @Override protected void drawHeader(GuiGraphics g){
        super.drawHeader(g);
        var c=TestModClient.getConfig();
        g.drawCenteredString(font,Component.translatable("label.pvp-overlay.distance.preview"),width/2,24,0xFFAAAAAA);
        previewLine(g,new MissAnalysisDisplay.RenderLine(List.of(JumpResetDisplay.line(c,0L))),34,c.jumpText.appearance.opacityPercent);
        previewLine(g,new MissAnalysisDisplay.RenderLine(List.of(JumpResetDisplay.line(c,-2L))),49,c.jumpText.appearance.opacityPercent);
        previewLine(g,new MissAnalysisDisplay.RenderLine(List.of(JumpResetDisplay.line(c,2L))),64,c.jumpText.appearance.opacityPercent);
        if("custom".equals(c.jumpText.appearance.idleMode))previewLine(g,new MissAnalysisDisplay.RenderLine(List.of(JumpResetDisplay.line(c,null))),79,c.jumpText.appearance.opacityPercent);
    }
}
