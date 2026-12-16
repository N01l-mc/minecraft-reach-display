package com.example.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import java.util.function.Consumer;
import java.util.function.Supplier;

public final class HitAnalysisConfigScreen extends OverlaySettingsScreen {
    public HitAnalysisConfigScreen(Screen parent) {
        super(parent, Component.translatable("screen.pvp-overlay.hit_analysis_config.title"));
    }

    private HitAnalysisSettings settings() { return TestModClient.getHitAnalysisSettings(); }
    private void changed() { TestModClient.hitAnalysisSettingsChanged(); }

    @Override protected int headerHeight() { return 54; }

    @Override
    protected void defineRows() {
        HitAnalysisSettings s = settings();
        actionRow(() -> toggleText("button.pvp-overlay.show_hit_analysis", TestModClient.isShowHitAnalysis()),
                TestModClient::toggleShowHitAnalysis);
        actionRow(() -> toggleText("button.pvp-overlay.hit_analysis.cooldown", s.showCooldown),
                () -> {s.showCooldown = !s.showCooldown; changed();});
        if (s.showCooldown) {
            actionRow(() -> Component.translatable("button.pvp-overlay.hit_analysis.cooldown_decimals")
                    .append(": " + s.cooldownDecimals),
                    () -> {s.cooldownDecimals = (s.cooldownDecimals + 1) % 5; changed();});
        }
        actionRow(() -> toggleText("button.pvp-overlay.distance.shadow", s.shadow),
                () -> {s.shadow = !s.shadow; changed();});
        sliderRow("slider.pvp-overlay.hit_analysis.display_ticks",
                HitAnalysisSettings.MIN_DISPLAY_TICKS, HitAnalysisSettings.MAX_DISPLAY_TICKS,
                s.displayTicks, v -> {s.displayTicks = v; changed();},
                HitAnalysisSettings.DEFAULT_DISPLAY_TICKS,
                Component.translatable("label.pvp-overlay.jump_reset_display_ticks"));

        actionRow(() -> Component.translatable("button.pvp-overlay.distance.prefix").append(": ")
                .append(Component.translatable("option.pvp-overlay.hit_analysis.prefix." + s.prefixMode)),
                () -> {
                    s.prefixMode = switch (s.prefixMode) {
                        case "standard" -> "none";
                        case "none" -> "custom";
                        default -> "standard";
                    };
                    changed();
                });
        if ("custom".equals(s.prefixMode)) {
            textField(Component.translatable("button.pvp-overlay.distance.custom_prefix"),
                    () -> s.customPrefix, v -> s.customPrefix = v);
        }
        if (!"none".equals(s.prefixMode)) {
            Component label = Component.translatable("button.pvp-overlay.distance.prefix_color");
            colorRow(label, s.prefixColor, 100,
                    () -> Minecraft.getInstance().setScreen(new ColorPickerScreen(this, label,
                            s.prefixColor, value -> {s.prefixColor = value; changed();})),
                    () -> {s.prefixColor = "#FFFFFF"; changed();});
        }

        for (HitAnalysis.Kind kind : HitAnalysis.Kind.values()) {
            HitAnalysisSettings.Style style = s.style(kind);
            Component title = Component.translatable("overlay.pvp-overlay.hit_analysis." + kind.id);
            Supplier<Component> colorLabel = () -> title.copy()
                    .withStyle(st -> st.withColor(PvPOverlayConfig.parseRgb(style.color, 0xFFFFFFFF) & 0xFFFFFF));
            colorRow(colorLabel, () -> style.color, 100,
                    () -> Minecraft.getInstance().setScreen(new ColorPickerScreen(this, title,
                            style.color, value -> {style.color = value; changed();})),
                    () -> {style.color = kind.defaultColor; changed();});
            textField(Component.translatable("label.pvp-overlay.hit_analysis.custom_label", title),
                    () -> style.customLabel, value -> style.customLabel = value);
        }

        navigationRow(Component.translatable("button.pvp-overlay.distance.reset_all"), () ->
                confirmReset(Component.translatable("screen.pvp-overlay.confirm_reset.distance"),
                        TestModClient::resetHitAnalysisSettings));
    }

    private void textField(Component label, Supplier<String> getter, Consumer<String> setter) {
        row((x, y, w) -> {
            EditBox box = new EditBox(font, x, y, w, 20, label);
            box.setMaxLength(HitAnalysisSettings.LABEL_LIMIT * 2);
            box.setHint(label);
            box.setTooltip(Tooltip.create(label));
            box.setValue(getter.get());
            box.setResponder(raw -> {
                String cleaned = DistanceDisplaySettings.sanitize(raw, HitAnalysisSettings.LABEL_LIMIT);
                if (!raw.equals(cleaned)) {
                    box.setValue(cleaned);
                    return;
                }
                setter.accept(cleaned);
                changed();
            });
            addRenderableWidget(box);
        });
    }

    @Override
    protected void drawHeader(GuiGraphics graphics) {
        super.drawHeader(graphics);
        graphics.drawCenteredString(font, Component.translatable("label.pvp-overlay.distance.preview"),
                width/2, 26, 0xFFAAAAAA);
        Minecraft mc = Minecraft.getInstance();
        HitAnalysisDisplay.Line line = HitAnalysisDisplay.line(settings(), HitAnalysis.Kind.SPRINT, 100);
        float scale = Math.max(0.01f, Math.min(1f, (width - 20f) / Math.max(1, line.width(mc))));
        int previewWidth = (int)Math.ceil(line.width(mc)*scale);
        int x = (width-previewWidth)/2;
        graphics.fill(x-4, 36, x+previewWidth+4, 50, 0xAA000000);
        graphics.pose().pushMatrix();
        graphics.pose().translate(x,38);
        graphics.pose().scale(scale,scale);
        line.draw(graphics,mc,0,0);
        graphics.pose().popMatrix();
    }
}
