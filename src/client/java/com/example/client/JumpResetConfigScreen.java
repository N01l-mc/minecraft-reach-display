package com.example.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import java.util.function.Consumer;
import java.util.function.Supplier;

public class JumpResetConfigScreen extends OverlaySettingsScreen {
    public JumpResetConfigScreen(Screen parent) {
        super(parent, Component.translatable("screen.pvp-overlay.jump_reset_config.title"));
    }

    @Override
    protected void defineRows() {
        actionRow(() -> toggleText("button.pvp-overlay.show_jump_reset", TestModClient.isShowJumpReset()),
                TestModClient::toggleShowJumpReset);
        actionRow(() -> toggleText("button.pvp-overlay.jump_reset_require_sprint", TestModClient.isJumpResetRequireSprint()),
                TestModClient::toggleJumpResetRequireSprint);
        actionRow(() -> toggleText("button.pvp-overlay.jump_reset_show_timing_labels", TestModClient.isJumpResetShowTimingLabels()),
                TestModClient::toggleJumpResetShowTimingLabels);
        actionRow(() -> Component.translatable("button.pvp-overlay.jump_reset_unit").append(": ")
                        .append(TestModClient.getJumpResetUnitText()),
                TestModClient::cycleJumpResetUnitMode);

        sliderRow("slider.pvp-overlay.jump_reset_pair_window",
                PvPOverlayConfig.MIN_JUMP_RESET_PAIR_WINDOW_TICKS, PvPOverlayConfig.MAX_JUMP_RESET_PAIR_WINDOW_TICKS,
                TestModClient.getJumpResetPairWindowTicks(), TestModClient::setJumpResetPairWindowTicks,
                PvPOverlayConfig.DEFAULT_JUMP_RESET_PAIR_WINDOW_TICKS,
                Component.translatable("label.pvp-overlay.jump_reset_pair_window"));
        sliderRow("slider.pvp-overlay.jump_reset_display_ticks",
                PvPOverlayConfig.MIN_JUMP_RESET_DISPLAY_TICKS, PvPOverlayConfig.MAX_JUMP_RESET_DISPLAY_TICKS,
                TestModClient.getJumpResetDisplayTicks(), TestModClient::setJumpResetDisplayTicks,
                PvPOverlayConfig.DEFAULT_JUMP_RESET_DISPLAY_TICKS,
                Component.translatable("label.pvp-overlay.jump_reset_display_ticks"));

        jumpColor("perfect", TestModClient::getJumpResetPerfectColorHex,
                TestModClient::setJumpResetPerfectColorHex, TestModClient::resetJumpResetPerfectColor);
        jumpColor("early", TestModClient::getJumpResetEarlyColorHex,
                TestModClient::setJumpResetEarlyColorHex, TestModClient::resetJumpResetEarlyColor);
        jumpColor("late", TestModClient::getJumpResetLateColorHex,
                TestModClient::setJumpResetLateColorHex, TestModClient::resetJumpResetLateColor);
    }

    private void jumpColor(String phase, Supplier<String> getter, Consumer<String> setter, Runnable reset) {
        Component title = Component.translatable("screen.pvp-overlay.color_picker."+phase);
        Supplier<Component> label = () -> Component.translatable("overlay.pvp-overlay.jump_reset."+phase)
                .withStyle(style -> style.withColor(PvPOverlayConfig.parseRgb(getter.get(),0xFFFFFFFF)&0xFFFFFF))
                .append(Component.translatable("label.pvp-overlay.color_suffix").withStyle(style -> style.withColor(0xFFFFFF)));
        colorRow(label,getter,100, () ->
                Minecraft.getInstance().setScreen(new ColorPickerScreen(this,title,getter.get(),setter::accept)),reset);
        row((x,y,w) -> {
            EditBox box = new EditBox(font,x,y,w,20,title);
            box.setMaxLength(7);
            box.setHint(title);
            box.setValue(getter.get());
            box.setTooltip(Tooltip.create(title));
            box.setResponder(raw -> {
                if (PvPOverlayConfig.isValidColorHex(raw)) setter.accept(raw);
            });
            addRenderableWidget(box);
        });
    }
}
