package com.example.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

public final class DistanceConfigScreen extends OverlaySettingsScreen {
    private final String moduleId;
    private String openDropdown;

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
        dropdown("separator", s.separatorMode, DistanceDisplaySettings.SEPARATOR_OPTIONS,
                option -> Component.translatable("option.pvp-overlay.separator." + option).getString(),
                value -> s.separatorMode=value);
        if (aim) displayColor("prefix_color", s.prefixColor, v -> s.prefixColor=v, "#FFFFFF");
        if (!aim || !"degrees".equals(miss.aimMode)) {
            dropdown("suffix", s.suffixMode, DistanceDisplaySettings.SUFFIX_OPTIONS,
                    DistanceDisplay::suffixOption, value -> s.suffixMode=value);
            if ("custom".equals(s.suffixMode)) {
                customField("custom_suffix", () -> s.customSuffix, v -> s.customSuffix=v, DistanceDisplaySettings.SUFFIX_LIMIT);
            }
            actionRow(() -> toggleText("button.pvp-overlay.distance.space_suffix", s.spaceBeforeSuffix),
                    () -> {s.spaceBeforeSuffix=!s.spaceBeforeSuffix; changed();});
            dropdown("decimals", String.valueOf(s.decimals), new String[]{"0","1","2","3","4"},
                    Function.identity(), v -> s.decimals=Integer.parseInt(v));
            if (!aim) displayColor("prefix_color", s.prefixColor, v -> s.prefixColor=v, "#FFFFFF");
            displayColor("value_color", s.valueColor, v -> s.valueColor=v,
                    (PvPOverlayConfig.MODULE_MISS_ANALYSIS.equals(moduleId) || aim) ? "#FF5555" : "#FFFFFF");
            displayColor("suffix_color", s.suffixColor, v -> s.suffixColor=v, "#FFFFFF");
            actionRow(() -> toggleText("button.pvp-overlay.distance.highlight_last_digit", s.highlightLastDigit),
                    () -> {s.highlightLastDigit=!s.highlightLastDigit; changed();});
            if (s.highlightLastDigit) {
                displayColor("last_digit_color", s.lastDigitColor, v -> s.lastDigitColor=v, "#888888");
            }
        }
        if (aim && !"blocks".equals(miss.aimMode)) {
            if ("both".equals(miss.aimMode)) {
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
            actionRow(() -> toggleText("button.pvp-overlay.distance.angle_space_suffix", angle.spaceBeforeSuffix),
                    () -> {angle.spaceBeforeSuffix=!angle.spaceBeforeSuffix; changed();});
            dropdown("angle_decimals", String.valueOf(angle.decimals), new String[]{"0","1","2","3","4"},
                    Function.identity(), v -> angle.decimals=Integer.parseInt(v));
            displayColor("angle_value_color",angle.valueColor,v -> angle.valueColor=v,"#FF5555");
            displayColor("angle_suffix_color",angle.suffixColor,v -> angle.suffixColor=v,"#FFFFFF");
            actionRow(() -> toggleText("button.pvp-overlay.distance.angle_highlight",angle.highlightLastDigit),
                    () -> {angle.highlightLastDigit=!angle.highlightLastDigit;changed();});
            if (angle.highlightLastDigit) {
                displayColor("angle_last_digit_color",angle.lastDigitColor,v -> angle.lastDigitColor=v,"#888888");
            }
        }
        actionRow(() -> toggleText("button.pvp-overlay.distance.shadow", s.shadow),
                () -> {s.shadow=!s.shadow; changed();});
        navigationRow(Component.translatable("button.pvp-overlay.distance.reset_all"), () ->
                confirmReset(Component.translatable("screen.pvp-overlay.confirm_reset.distance"),
                        () -> {openDropdown=null; TestModClient.resetDistanceDisplay(moduleId);}));
    }

    private Component label(String key) { return Component.translatable("button.pvp-overlay.distance."+key); }

    private void dropdown(String key, String selected, String[] choices,
                          Function<String,String> labels, Consumer<String> setter) {
        int headerRow = rowCount();
        row((x,y,w) -> button(label(key).copy().append(": ").append(optionLabel(selected, labels))
                .append(key.equals(openDropdown) ? " ▲" : " ▼"), x,y,w, () -> {
            if (key.equals(openDropdown)) {
                openDropdown = null;
            } else {
                openDropdown = key;
                firstRow = headerRow;
            }
            rebuildWidgets();
        }));
        if (key.equals(openDropdown)) {
            for (String option : choices) {
                row((x,y,w) -> button(Component.literal((option.equals(selected) ? "✓ " : "    ") + optionLabel(option, labels)),
                        x+10,y,Math.max(1,w-10), () -> {
                            setter.accept(option);
                            changed();
                            openDropdown=null;
                            firstRow=headerRow;
                            rebuildWidgets();
                        }));
            }
        }
    }

    private String optionLabel(String option, Function<String,String> labels) {
        String name = labels.apply(option);
        return "standard".equals(option)
                ? Component.translatable("option.pvp-overlay.standard",name).getString() : name;
    }

    private void customField(String key, Supplier<String> getter, Consumer<String> setter, int limit) {
        row((x,y,w) -> {
            // The input itself is given a localized narration label and tooltip.
            EditBox box = new EditBox(font,x,y,w,20,label(key));
            box.setMaxLength(limit*2);
            box.setHint(label(key));
            box.setValue(getter.get());
            box.setTooltip(net.minecraft.client.gui.components.Tooltip.create(label(key)));
            box.setResponder(raw -> {
                String cleaned = DistanceDisplaySettings.sanitize(raw, limit);
                if (!cleaned.equals(raw)) {
                    // setValue invokes the responder again; the sanitized value is idempotent.
                    box.setValue(cleaned);
                    return;
                }
                setter.accept(cleaned);
                changed();
            });
            addRenderableWidget(box);
        });
    }

    private void displayColor(String key, String hex, Consumer<String> setter, String defaultHex) {
        Component title = label(key);
        colorRow(title, hex, 100, () -> {
            Minecraft.getInstance().setScreen(new ColorPickerScreen(this,title,hex,
                    value -> {setter.accept(value);changed();}));
        }, () -> {setter.accept(defaultHex);changed();});
    }

    @Override
    protected void drawHeader(GuiGraphics graphics) {
        super.drawHeader(graphics);
        graphics.drawCenteredString(font, Component.translatable("label.pvp-overlay.distance.preview"),
                width/2, 26, 0xFFAAAAAA);
        double value = moduleId.equals(PvPOverlayConfig.MODULE_HIT) ? 2.9876 : 3.0241;
        Minecraft mc = Minecraft.getInstance();
        MissAnalysisDisplay.RenderLine line = PvPOverlayConfig.MODULE_MISS_ANALYSIS.equals(moduleId)
                ? MissAnalysisDisplay.renderDistance(TestModClient.getMissAnalysisSettings(), 0.142, false)
                : MissAnalysisSettings.AIM_DISPLAY_ID.equals(moduleId)
                ? MissAnalysisDisplay.renderAim(TestModClient.getMissAnalysisSettings(), 0.083, 2.37)
                : new MissAnalysisDisplay.RenderLine(java.util.List.of(DistanceDisplay.line(moduleId, settings(), value)));
        float scale = Math.min(1f, (width-20f)/Math.max(1,line.width(mc)));
        scale = Math.max(0.01f, scale);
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
