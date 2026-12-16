package com.example.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public class PvPOverlayConfigScreen extends OverlaySettingsScreen {
    public PvPOverlayConfigScreen() {
        super(null, Component.translatable("screen.pvp-overlay.config.title"));
    }

    @Override
    protected void defineRows() {
        actionRow(() -> toggleText("button.pvp-overlay.overlay", TestModClient.isOverlayEnabled()),
                TestModClient::toggleOverlayEnabled);
        moduleRow("button.pvp-overlay.show_hit", TestModClient::isShowHit,
                TestModClient::toggleShowHit,
                () -> Minecraft.getInstance().setScreen(new DistanceConfigScreen(this, PvPOverlayConfig.MODULE_HIT)),
                Component.translatable("screen.pvp-overlay.distance_config.hit"), Component.translatable("tooltip.pvp-overlay.hit"));
        moduleRow("button.pvp-overlay.show_taken", TestModClient::isShowTaken,
                TestModClient::toggleShowTaken,
                () -> Minecraft.getInstance().setScreen(new DistanceConfigScreen(this, PvPOverlayConfig.MODULE_TAKEN)),
                Component.translatable("screen.pvp-overlay.distance_config.taken"),
                Component.translatable("tooltip.pvp-overlay.taken"));
        moduleRow("button.pvp-overlay.show_jump_reset", TestModClient::isShowJumpReset,
                TestModClient::toggleShowJumpReset,
                () -> Minecraft.getInstance().setScreen(new JumpResetConfigScreen(this)),
                Component.translatable("screen.pvp-overlay.jump_reset_config.title"), Component.translatable("tooltip.pvp-overlay.jump_reset"));

        moduleRow("button.pvp-overlay.show_hit_analysis", TestModClient::isShowHitAnalysis,
                TestModClient::toggleShowHitAnalysis,
                () -> Minecraft.getInstance().setScreen(new HitAnalysisConfigScreen(this)),
                Component.translatable("screen.pvp-overlay.hit_analysis_config.title"),
                Component.translatable("tooltip.pvp-overlay.hit_analysis"));

        moduleRow("button.pvp-overlay.show_miss_analysis", TestModClient::isShowMissAnalysis,
                TestModClient::toggleShowMissAnalysis,
                () -> Minecraft.getInstance().setScreen(new MissAnalysisConfigScreen(this)),
                Component.translatable("screen.pvp-overlay.miss_analysis_config.title"),
                Component.translatable("tooltip.pvp-overlay.miss_analysis"));

        row((x,y,w) -> {
            Button b = button(mainHandText(), x,y,w-18, () -> {
                TestModClient.cycleForcedOtherPlayerMainHand();
                rebuildWidgets();
            });
            addRenderableWidget(new InfoIconWidget(x+w-14,y+4,12,12,
                    Component.translatable("tooltip.pvp-overlay.force_main_hand")));
        });
        navigationRow(Component.translatable("button.pvp-overlay.change_position"),
                () -> Minecraft.getInstance().setScreen(new PvPOverlayPositionScreen(this)));
        sliderRow("slider.pvp-overlay.opacity",0,100,TestModClient.getConfigMenuOpacityPercent(),
                TestModClient::setConfigMenuOpacityPercent,25,
                Component.translatable("label.pvp-overlay.menu_opacity"));
    }

    private Component mainHandText() {
        return Component.translatable("button.pvp-overlay.force_main_hand").append(": ")
                .append(TestModClient.getForcedOtherPlayerMainHandText().copy()
                        .withStyle(style -> style.withColor(TestModClient.getForcedOtherPlayerMainHand()==0
                                ? 0xFF5555 : 0x55FF55)));
    }

    private void moduleRow(String key, java.util.function.BooleanSupplier enabled, Runnable toggle,
                           Runnable openSettings, Component settingsTitle, Component info) {
        row((x,y,w) -> {
            int gearX = x+w-24;
            int toggleWidth = w-28-(info==null ? 0 : 18);
            button(toggleText(key,enabled.getAsBoolean()),x,y,toggleWidth, () -> {
                toggle.run();
                rebuildWidgets();
            });
            if (info!=null) {
                addRenderableWidget(new InfoIconWidget(gearX-16,y+4,12,12,info));
            }
            Button gear = button(Component.literal(" "),gearX,y,24,openSettings);
            gear.setTooltip(Tooltip.create(settingsTitle));
            icon(gear,GEAR);
        });
    }

    private static class InfoIconWidget extends AbstractWidget {
        public InfoIconWidget(int x, int y, int width, int height, Component tooltip) {
            super(x, y, width, height, Component.translatable("label.pvp-overlay.info"));
            this.setTooltip(Tooltip.create(tooltip));
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
            int x = this.getX();
            int y = this.getY();
            int width = this.getWidth();
            int height = this.getHeight();

            int centerX = x + width / 2;
            int centerY = y + height / 2;

            int fillColor = this.isHoveredOrFocused() ? 0xFF3399FF : 0xFF1E6EDB;
            int outlineColor = 0xFFFFFFFF;

            graphics.fill(centerX - 3, centerY - 5, centerX + 4, centerY + 5, outlineColor);
            graphics.fill(centerX - 5, centerY - 3, centerX + 6, centerY + 3, outlineColor);
            graphics.fill(centerX - 4, centerY - 4, centerX + 5, centerY + 4, outlineColor);

            graphics.fill(centerX - 2, centerY - 4, centerX + 3, centerY + 4, fillColor);
            graphics.fill(centerX - 4, centerY - 2, centerX + 5, centerY + 2, fillColor);
            graphics.fill(centerX - 3, centerY - 3, centerX + 4, centerY + 3, fillColor);

            graphics.fill(centerX, centerY - 3, centerX + 1, centerY - 2, 0xFFFFFFFF);
            graphics.fill(centerX, centerY - 1, centerX + 1, centerY + 3, 0xFFFFFFFF);
        }

        @Override
        public boolean mouseClicked(MouseButtonEvent click, boolean doubleClick) {
            return this.visible && this.active && this.isMouseOver(click.x(), click.y());
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
            this.defaultButtonNarrationText(narrationElementOutput);
        }
    }

}
