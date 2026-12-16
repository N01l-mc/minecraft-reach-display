package com.example.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

public final class DistanceConfigScreen extends OverlaySettingsScreen {
    private final String moduleId;
    private String previewMode="sample";

    public DistanceConfigScreen(Screen parent, String moduleId) {
        super(parent, Component.translatable("screen.pvp-overlay.distance_config." + moduleId));
        this.moduleId = moduleId;
    }

    private DistanceDisplaySettings settings() { return TestModClient.getDistanceDisplaySettings(moduleId); }
    private void changed() { TestModClient.distanceDisplayChanged(moduleId); }

    @Override protected int headerHeight() { return 54; }

    @Override
    protected void defineRows() {
        DistanceDisplaySettings s = settings();
        boolean aim = MissAnalysisSettings.AIM_DISPLAY_ID.equals(moduleId);
        MissAnalysisSettings miss = TestModClient.getMissAnalysisSettings();
        boolean hit=PvPOverlayConfig.MODULE_HIT.equals(moduleId),taken=PvPOverlayConfig.MODULE_TAKEN.equals(moduleId);
        if(hit||taken){
            actionRow(()->toggleText(hit?"button.pvp-overlay.show_hit":"button.pvp-overlay.show_taken",hit?TestModClient.isShowHit():TestModClient.isShowTaken()),
                    hit?TestModClient::toggleShowHit:TestModClient::toggleShowTaken);
            sliderRow(v->v==0?Component.translatable("slider.pvp-overlay.hold_value"):Component.translatable("slider.pvp-overlay.hit_analysis.display_ticks",v),
                    0,20,s.expireTicks,v->{s.expireTicks=v;changed();},0,Component.translatable("label.pvp-overlay.jump_reset_display_ticks"));
        }
        dropdown("preview_sample",previewMode,aim?new String[]{"sample","large"}:PvPOverlayConfig.MODULE_MISS_ANALYSIS.equals(moduleId)?
                new String[]{"sample","large","generic","idle"}:new String[]{"sample","large","idle"},
                v->Component.translatable("option.pvp-overlay.preview."+v).getString(),v->previewMode=v);
        if(PvPOverlayConfig.MODULE_MISS_ANALYSIS.equals(moduleId)){
            actionRow(()->toggleText("button.pvp-overlay.show_sign",miss.distanceShowSign),()->{miss.distanceShowSign=!miss.distanceShowSign;changed();});
        }
        if (aim) {
            dropdown("aim_mode", miss.aimMode, MissAnalysisSettings.AIM_MODES,
                    v -> Component.translatable("option.pvp-overlay.aim_mode."+v).getString(),
                    v -> miss.aimMode=v);
        }
        dropdown("prefix", s.prefixMode, DistanceDisplaySettings.PREFIX_OPTIONS,
                option -> DistanceDisplay.prefixOption(moduleId, option), value -> s.prefixMode = value);
        if ("custom".equals(s.prefixMode)) {
            customField("custom_prefix", () -> s.customPrefix, v -> s.customPrefix=v, DistanceDisplaySettings.PREFIX_LIMIT);
        }
        if(!"none".equals(s.prefixMode)){
            dropdown("separator", s.separatorMode, DistanceDisplaySettings.SEPARATOR_OPTIONS,
                option -> Component.translatable("option.pvp-overlay.separator." + option).getString(),
                value -> s.separatorMode=value);
            if("custom".equals(s.separatorMode))customField("custom_separator",()->s.customSeparator,v->s.customSeparator=v,16);
        }
        if (aim && !"none".equals(s.prefixMode)) displayColor("prefix_color", s.prefixColor, v -> s.prefixColor=v, "#FFFFFF");
        if (!aim || !"degrees".equals(miss.aimMode)) {
            dropdown("suffix", s.suffixMode, DistanceDisplaySettings.SUFFIX_OPTIONS,
                    DistanceDisplay::suffixOption, value -> s.suffixMode=value);
            if ("custom".equals(s.suffixMode)) {
                customField("custom_suffix", () -> s.customSuffix, v -> s.customSuffix=v, DistanceDisplaySettings.SUFFIX_LIMIT);
            }
            if(!"none".equals(s.suffixMode))actionRow(() -> toggleText("button.pvp-overlay.distance.space_suffix", s.spaceBeforeSuffix),
                    () -> {s.spaceBeforeSuffix=!s.spaceBeforeSuffix; changed();});
            dropdown("decimals", String.valueOf(s.decimals), new String[]{"0","1","2","3","4"},
                    Function.identity(), v -> s.decimals=Integer.parseInt(v));
            if (!aim && !"none".equals(s.prefixMode)) displayColor("prefix_color", s.prefixColor, v -> s.prefixColor=v, "#FFFFFF");
            displayColor("value_color", s.valueColor, v -> s.valueColor=v,
                    (PvPOverlayConfig.MODULE_MISS_ANALYSIS.equals(moduleId) || aim) ? "#FF5555" : "#FFFFFF");
            if(!"none".equals(s.suffixMode))displayColor("suffix_color", s.suffixColor, v -> s.suffixColor=v, "#FFFFFF");
            if(s.decimals>0)actionRow(() -> toggleText("button.pvp-overlay.distance.highlight_last_digit", s.highlightLastDigit),
                    () -> {s.highlightLastDigit=!s.highlightLastDigit; changed();});
            if (s.highlightLastDigit && s.decimals>0) {
                displayColor("last_digit_color", s.lastDigitColor, v -> s.lastDigitColor=v, "#888888");
            }
        }
        if (aim && !"blocks".equals(miss.aimMode)) {
            if ("both".equals(miss.aimMode)) {
                actionRow(()->toggleText("button.pvp-overlay.angle_first",miss.angleFirst),()->{miss.angleFirst=!miss.angleFirst;changed();});
                dropdown("aim_join", miss.aimJoin, MissAnalysisSettings.AIM_JOINS,
                        v -> Component.translatable("option.pvp-overlay.aim_join."+v).getString(),
                        v -> miss.aimJoin=v);
                if ("custom".equals(miss.aimJoin)) {
                    customField("aim_custom_join", () -> miss.aimCustomJoin,
                            v -> miss.aimCustomJoin=v, DistanceDisplaySettings.SUFFIX_LIMIT);
                }
                displayColor("aim_join_color",miss.aimJoinColor,v -> miss.aimJoinColor=v,"#FFFFFF");
            }
            DistanceDisplaySettings angle = miss.aimAngleDisplay;
            dropdown("angle_suffix", angle.suffixMode, MissAnalysisSettings.ANGLE_SUFFIXES,
                    MissAnalysisDisplay::angleSuffixOption, v -> angle.suffixMode=v);
            if ("custom".equals(angle.suffixMode)) {
                customField("angle_custom_suffix", () -> angle.customSuffix, v -> angle.customSuffix=v,
                        DistanceDisplaySettings.SUFFIX_LIMIT);
            }
            if(!"none".equals(angle.suffixMode))actionRow(() -> toggleText("button.pvp-overlay.distance.angle_space_suffix", angle.spaceBeforeSuffix),
                    () -> {angle.spaceBeforeSuffix=!angle.spaceBeforeSuffix; changed();});
            dropdown("angle_decimals", String.valueOf(angle.decimals), new String[]{"0","1","2","3","4"},
                    Function.identity(), v -> angle.decimals=Integer.parseInt(v));
            displayColor("angle_value_color",angle.valueColor,v -> angle.valueColor=v,"#FF5555");
            if(!"none".equals(angle.suffixMode))displayColor("angle_suffix_color",angle.suffixColor,v -> angle.suffixColor=v,"#FFFFFF");
            if(angle.decimals>0)actionRow(() -> toggleText("button.pvp-overlay.distance.angle_highlight",angle.highlightLastDigit),
                    () -> {angle.highlightLastDigit=!angle.highlightLastDigit;changed();});
            if (angle.highlightLastDigit && angle.decimals>0) {
                displayColor("angle_last_digit_color",angle.lastDigitColor,v -> angle.lastDigitColor=v,"#888888");
            }
        }
        actionRow(() -> toggleText("button.pvp-overlay.distance.shadow", s.shadow),
                () -> {s.shadow=!s.shadow; changed();});
        if(hit||taken)appearanceRows(s.appearance,this::changed);
        navigationRow(Component.translatable("button.pvp-overlay.reset_text"), () ->
                confirmReset(Component.translatable("screen.pvp-overlay.confirm_reset.distance"),
                        () -> TestModClient.resetDistanceDisplay(moduleId)));
        if(hit||taken)navigationRow(Component.translatable("button.pvp-overlay.reset_module"),()->confirmReset(Component.translatable("screen.pvp-overlay.confirm_reset.module"),()->TestModClient.resetDistanceModule(moduleId)));
    }

    private Component label(String key) { return Component.translatable("button.pvp-overlay.distance."+key); }

    private void dropdown(String key, String selected, String[] choices,
                          Function<String,String> labels, Consumer<String> setter) {
        choice("button.pvp-overlay.distance."+key,selected,choices,v->optionLabel(v,labels),setter,this::changed);
    }

    private String optionLabel(String option, Function<String,String> labels) {
        String name = labels.apply(option);
        return "standard".equals(option)
                ? Component.translatable("option.pvp-overlay.standard",name).getString() : name;
    }

    private void customField(String key, Supplier<String> getter, Consumer<String> setter, int limit) {
        textInput(label(key),getter,setter,limit,this::changed);
    }

    private void displayColor(String key, String hex, Consumer<String> setter, String defaultHex) {
        textColor(label(key),()->hex,setter,defaultHex,this::changed);
    }

    @Override
    protected void drawHeader(GuiGraphics graphics) {
        super.drawHeader(graphics);
        graphics.drawCenteredString(font, Component.translatable("label.pvp-overlay.distance.preview"),
                width/2, 26, 0xFFAAAAAA);
        var miss=TestModClient.getMissAnalysisSettings();
        double value="large".equals(previewMode)?17.9876:moduleId.equals(PvPOverlayConfig.MODULE_HIT)?2.9876:3.0241;
        MissAnalysisDisplay.RenderLine line;
        if(PvPOverlayConfig.MODULE_MISS_ANALYSIS.equals(moduleId)){
            line=MissAnalysisDisplay.renderDistance(miss,"idle".equals(previewMode)||"generic".equals(previewMode)?Double.NaN:"large".equals(previewMode)?2.987:.142,"generic".equals(previewMode));
        }else if(MissAnalysisSettings.AIM_DISPLAY_ID.equals(moduleId)){
            line=MissAnalysisDisplay.renderAim(miss,"large".equals(previewMode)?.987:.083,"large".equals(previewMode)?42.37:2.37);
        }else{
            var l=DistanceDisplay.line(moduleId,settings(),"idle".equals(previewMode)?Double.NaN:value);
            if("idle".equals(previewMode))l=new DistanceDisplay.Line(l.prefix(),settings().appearance.idleText(),"","",l.prefixColor(),l.valueColor(),l.lastColor(),l.suffixColor(),l.shadow());
            line=new MissAnalysisDisplay.RenderLine(java.util.List.of(l));
        }
        previewLine(graphics,line,38,TestModClient.getAppearance(moduleId).opacityPercent);
    }
}
