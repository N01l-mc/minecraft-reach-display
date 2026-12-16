package com.example.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class MissAnalysisConfigScreen extends OverlaySettingsScreen {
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
        navigationRow(Component.translatable("button.pvp-overlay.distance.reset_all"), () ->
                confirmReset(Component.translatable("screen.pvp-overlay.confirm_reset.distance"),
                        TestModClient::resetMissAnalysisSettings));
    }
}
