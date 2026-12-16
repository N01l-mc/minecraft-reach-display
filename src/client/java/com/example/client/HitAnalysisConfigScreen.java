package com.example.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class HitAnalysisConfigScreen extends OverlaySettingsScreen {
    private HitAnalysis.Kind previewKind=HitAnalysis.Kind.SPRINT;
    private int previewCharge=10000;
    public HitAnalysisConfigScreen(Screen parent){super(parent,Component.translatable("screen.pvp-overlay.hit_analysis_config.title"));}
    private static String tr(String key){return Component.translatable(key).getString();}
    private static Component label(String key){return Component.translatable("button.pvp-overlay.distance."+key);}
    private void changed(){TestModClient.hitAnalysisSettingsChanged();}
    @Override protected int headerHeight(){return 54;}
    @Override protected void defineRows(){
        var s=TestModClient.getHitAnalysisSettings();
        actionRow(()->toggleText("button.pvp-overlay.show_hit_analysis",TestModClient.isShowHitAnalysis()),TestModClient::toggleShowHitAnalysis);
        sliderRow("slider.pvp-overlay.hit_analysis.display_ticks",1,20,s.displayTicks,v->{s.displayTicks=v;changed();},10,Component.translatable("label.pvp-overlay.jump_reset_display_ticks"));
        choice("button.pvp-overlay.preview_kind",previewKind==null?"idle":previewKind.id,
                java.util.stream.Stream.concat(java.util.Arrays.stream(HitAnalysis.Kind.values()).map(k->k.id),java.util.stream.Stream.of("idle")).toArray(String[]::new),
                v->"idle".equals(v)?tr("option.pvp-overlay.preview.idle"):tr("overlay.pvp-overlay.hit_analysis."+v),
                v->{previewKind=null;for(var k:HitAnalysis.Kind.values())if(k.id.equals(v))previewKind=k;},()->{});
        if(previewKind!=null&&previewKind.supportsCooldown())sliderRow(v->Component.translatable("slider.pvp-overlay.preview_charge",String.format(java.util.Locale.ROOT,"%.2f",v/100.0)),0,10000,previewCharge,v->previewCharge=v,10000,Component.translatable("label.pvp-overlay.preview_charge"));
        actionRow(()->toggleText("button.pvp-overlay.show_kind",s.showKind),()->{s.showKind=!s.showKind;changed();});
        if(s.showKind)actionRow(()->toggleText("button.pvp-overlay.hit_analysis.cooldown",s.showCooldown),()->{s.showCooldown=!s.showCooldown;changed();});
        choice("button.pvp-overlay.distance.prefix",s.prefixMode,DistanceDisplaySettings.PREFIX_OPTIONS,
                v->switch(v){case "short"->tr("overlay.pvp-overlay.hit_analysis.short");case "upper"->tr("overlay.pvp-overlay.hit_analysis.prefix").toUpperCase(java.util.Locale.ROOT);case "lower"->tr("overlay.pvp-overlay.hit_analysis.prefix").toLowerCase(java.util.Locale.ROOT);case "standard"->tr("overlay.pvp-overlay.hit_analysis.prefix");default->tr("option.pvp-overlay."+v);},
                v->s.prefixMode=v,this::changed);
        if("custom".equals(s.prefixMode))textInput(label("custom_prefix"),()->s.customPrefix,v->s.customPrefix=v,32,this::changed);
        if(!"none".equals(s.prefixMode)){
            choice("button.pvp-overlay.distance.separator",s.separatorMode,DistanceDisplaySettings.SEPARATOR_OPTIONS,
                    v->tr("option.pvp-overlay.separator."+v),v->s.separatorMode=v,this::changed);
            if("custom".equals(s.separatorMode))textInput(label("custom_separator"),()->s.customSeparator,v->s.customSeparator=v,16,this::changed);
            textColor(label("prefix_color"),()->s.prefixColor,v->s.prefixColor=v,"#FFFFFF",this::changed);
        }
        if(s.showCooldown){
            choice("button.pvp-overlay.hit_analysis.cooldown_decimals",""+s.cooldownDecimals,new String[]{"0","1","2","3","4"},v->v,v->s.cooldownDecimals=Integer.parseInt(v),this::changed);
            if(s.showKind){
                choice("button.pvp-overlay.distance.aim_join",s.chargeJoin,MissAnalysisSettings.AIM_JOINS,
                        v->tr("option.pvp-overlay.aim_join."+v),v->s.chargeJoin=v,this::changed);
                if("custom".equals(s.chargeJoin))textInput(label("aim_custom_join"),()->s.customChargeJoin,v->s.customChargeJoin=v,16,this::changed);
            }
            choice("button.pvp-overlay.charge_unit",s.chargeSuffixMode,new String[]{"standard","none","custom"},
                    v->"standard".equals(v)?"%":tr("option.pvp-overlay."+v),v->s.chargeSuffixMode=v,this::changed);
            if("custom".equals(s.chargeSuffixMode))textInput(label("custom_suffix"),()->s.customChargeSuffix,v->s.customChargeSuffix=v,16,this::changed);
            if(!"none".equals(s.chargeSuffixMode))actionRow(()->toggleText("button.pvp-overlay.distance.space_suffix",s.chargeSpaceBeforeSuffix),()->{s.chargeSpaceBeforeSuffix=!s.chargeSpaceBeforeSuffix;changed();});
            actionRow(()->toggleText("button.pvp-overlay.separate_colors",s.chargeOwnColor),()->{s.chargeOwnColor=!s.chargeOwnColor;changed();});
            if(s.chargeOwnColor){
                textColor(Component.translatable("button.pvp-overlay.charge_color"),()->s.chargeColor,v->s.chargeColor=v,"#FFFFFF",this::changed);
                textColor(Component.translatable("button.pvp-overlay.charge_unit_color"),()->s.chargeSuffixColor,v->s.chargeSuffixColor=v,"#FFFFFF",this::changed);
            }
            if(s.cooldownDecimals>0)actionRow(()->toggleText("button.pvp-overlay.distance.highlight_last_digit",s.chargeHighlight),()->{s.chargeHighlight=!s.chargeHighlight;changed();});
            if(s.chargeHighlight&&s.cooldownDecimals>0)textColor(label("last_digit_color"),()->s.chargeLastColor,v->s.chargeLastColor=v,"#888888",this::changed);
        }
        for(var kind:HitAnalysis.Kind.values()){
            var style=s.style(kind);
            var title=Component.translatable("overlay.pvp-overlay.hit_analysis."+kind.id);
            if(s.showKind)textInput(Component.translatable("label.pvp-overlay.hit_analysis.custom_label",title),()->style.customLabel,v->style.customLabel=v,32,()->{previewKind=kind;changed();});
            textColor(title,()->style.color,v->style.color=v,kind.defaultColor,()->{previewKind=kind;changed();});
        }
        actionRow(()->toggleText("button.pvp-overlay.distance.shadow",s.shadow),()->{s.shadow=!s.shadow;changed();});
        appearanceRows(s.appearance,this::changed);
        navigationRow(Component.translatable("button.pvp-overlay.reset_text"),()->confirmReset(Component.translatable("screen.pvp-overlay.confirm_reset.distance"),TestModClient::resetHitText));
        navigationRow(Component.translatable("button.pvp-overlay.reset_module"),()->confirmReset(Component.translatable("screen.pvp-overlay.confirm_reset.module"),TestModClient::resetHitAnalysisSettings));
    }
    @Override protected void drawHeader(GuiGraphics g){
        super.drawHeader(g);g.drawCenteredString(font,Component.translatable("label.pvp-overlay.distance.preview"),width/2,26,0xFFAAAAAA);
        var s=TestModClient.getHitAnalysisSettings();
        previewLine(g,HitAnalysisDisplay.line(s,previewKind,previewCharge/100.0).rendered(),38,s.appearance.opacityPercent);
    }
}
