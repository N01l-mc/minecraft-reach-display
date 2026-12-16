package com.example.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class MissAnalysisConfigScreen extends OverlaySettingsScreen {
    private String preview="distance";
    @Override protected int headerHeight(){return 54;}
    @Override protected void drawHeader(net.minecraft.client.gui.GuiGraphics g){
        super.drawHeader(g);
        var s=TestModClient.getMissAnalysisSettings();
        g.drawCenteredString(font,Component.translatable("label.pvp-overlay.distance.preview"),width/2,26,0xFFAAAAAA);
        var line="aim".equals(preview)&&s.aimEnabled?MissAnalysisDisplay.renderAim(s,.083,2.37):
                MissAnalysisDisplay.renderDistance(s,"generic".equals(preview)||"idle".equals(preview)?Double.NaN:.142,"generic".equals(preview));
        previewLine(g,line,38,s.appearance.opacityPercent);
    }
    public MissAnalysisConfigScreen(Screen parent) {
        super(parent, Component.translatable("screen.pvp-overlay.miss_analysis_config.title"));
    }

    @Override
    protected void defineRows() {
        MissAnalysisSettings s = TestModClient.getMissAnalysisSettings();
        actionRow(() -> toggleText("button.pvp-overlay.show_miss_analysis", TestModClient.isShowMissAnalysis()),
                TestModClient::toggleShowMissAnalysis);
        actionRow(() -> toggleText("button.pvp-overlay.miss_analysis.players_only", s.playersOnly),
                () -> {s.playersOnly = !s.playersOnly; TestModClient.missAnalysisSettingsChanged();});
        actionRow(() -> toggleText("button.pvp-overlay.miss_analysis.generic", s.showNoTarget),
                () -> {s.showNoTarget = !s.showNoTarget; TestModClient.missAnalysisSettingsChanged();});
        sliderRow("slider.pvp-overlay.miss_analysis.extra_blocks", 1, 3, s.extraBlocks,
                v -> {s.extraBlocks = v; TestModClient.missAnalysisSettingsChanged();},
                MissAnalysisSettings.DEFAULT_EXTRA_BLOCKS,
                Component.translatable("label.pvp-overlay.miss_analysis.extra_blocks"));
        actionRow(() -> toggleText("button.pvp-overlay.miss_analysis.aim", s.aimEnabled),
                () -> {s.aimEnabled = !s.aimEnabled; TestModClient.missAnalysisSettingsChanged();});
        if (s.aimEnabled) {
            sliderRow(v -> Component.translatable("slider.pvp-overlay.miss_analysis.aim_tolerance",
                            String.format(java.util.Locale.ROOT, "%.1f", v / 10.0)), 1, 10, s.aimToleranceTenths,
                    v -> {s.aimToleranceTenths = v; TestModClient.missAnalysisSettingsChanged();},
                    MissAnalysisSettings.DEFAULT_AIM_TENTHS,
                    Component.translatable("label.pvp-overlay.miss_analysis.aim_tolerance"));
            navigationRow(Component.translatable("screen.pvp-overlay.distance_config.aim_miss"),
                    () -> Minecraft.getInstance().setScreen(new DistanceConfigScreen(this, MissAnalysisSettings.AIM_DISPLAY_ID)));
        }
        sliderRow("slider.pvp-overlay.hit_analysis.display_ticks", 1, 20, s.displayTicks,
                v -> {s.displayTicks = v; TestModClient.missAnalysisSettingsChanged();},
                MissAnalysisSettings.DEFAULT_DISPLAY_TICKS,
                Component.translatable("label.pvp-overlay.jump_reset_display_ticks"));
        navigationRow(Component.translatable("screen.pvp-overlay.distance_config.miss_analysis"),
                () -> Minecraft.getInstance().setScreen(new DistanceConfigScreen(this, PvPOverlayConfig.MODULE_MISS_ANALYSIS)));
        choice("button.pvp-overlay.distance.preview_sample",preview,s.aimEnabled?new String[]{"distance","aim","generic","idle"}:new String[]{"distance","generic","idle"},
                v->Component.translatable("option.pvp-overlay.preview."+v).getString(),v->preview=v,()->{});
        if(s.showNoTarget){
            textInput(Component.translatable("button.pvp-overlay.generic_label"),()->s.genericLabel,v->s.genericLabel=v,32,()->{preview="generic";TestModClient.missTextChanged();});
            actionRow(()->toggleText("button.pvp-overlay.generic_own_color",s.genericOwnColor),()->{s.genericOwnColor=!s.genericOwnColor;preview="generic";TestModClient.missTextChanged();});
            if(s.genericOwnColor)textColor(Component.translatable("button.pvp-overlay.generic_color"),()->s.genericColor,v->s.genericColor=v,"#FF5555",()->{preview="generic";TestModClient.missTextChanged();});
        }
        appearanceRows(s.appearance,TestModClient::missTextChanged);
        navigationRow(Component.translatable("button.pvp-overlay.reset_text"),()->confirmReset(Component.translatable("screen.pvp-overlay.confirm_reset.distance"),TestModClient::resetMissText));
        navigationRow(Component.translatable("button.pvp-overlay.reset_module"),()->confirmReset(Component.translatable("screen.pvp-overlay.confirm_reset.module"),TestModClient::resetMissAnalysisSettings));
    }
}
