package com.example.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class OverlayGroupSettingsScreen extends OverlaySettingsScreen {
    private final String groupId;
    public OverlayGroupSettingsScreen(Screen parent, String groupId) {
        super(parent, Component.translatable("screen.pvp-overlay.group_settings.title"));
        this.groupId = groupId;
    }

    @Override
    protected void defineRows() {
        PvPOverlayConfig.OverlayGroupConfig group = TestModClient.findOverlayGroup(groupId);
        if (group == null) return;
        actionRow(() -> toggleText("button.pvp-overlay.group_show_box",group.showBox),
                () -> TestModClient.setGroupShowBox(groupId,!group.showBox));
        actionRow(() -> toggleText("button.pvp-overlay.group_show_border",group.showBorder),
                () -> TestModClient.setGroupShowBorder(groupId,!group.showBorder));
        actionRow(() -> toggleText("button.pvp-overlay.group_hide_on_tab",group.hideWhenPlayerListOpen),
                () -> TestModClient.setGroupHideWhenPlayerListOpen(groupId,!group.hideWhenPlayerListOpen));

        Component background = Component.translatable("button.pvp-overlay.group_background_color");
        colorRow(background,group.backgroundColor,group.backgroundOpacityPercent, () ->
                Minecraft.getInstance().setScreen(new ColorPickerScreen(this,
                        Component.translatable("screen.pvp-overlay.group_background_color"),
                        group.backgroundColor,group.backgroundOpacityPercent,(hex,alpha) -> {
                    TestModClient.setGroupBackgroundColor(groupId,hex);
                    TestModClient.setGroupBackgroundOpacityPercent(groupId,alpha);
                })), () -> {
                    TestModClient.setGroupBackgroundColor(groupId,PvPOverlayConfig.DEFAULT_GROUP_BACKGROUND_COLOR);
                    TestModClient.setGroupBackgroundOpacityPercent(groupId,67);
                });
        Component border = Component.translatable("button.pvp-overlay.group_border_color");
        colorRow(border,group.borderColor,group.borderOpacityPercent, () ->
                Minecraft.getInstance().setScreen(new ColorPickerScreen(this,
                        Component.translatable("screen.pvp-overlay.group_border_color"),
                        group.borderColor,group.borderOpacityPercent,(hex,alpha) -> {
                    TestModClient.setGroupBorderColor(groupId,hex);
                    TestModClient.setGroupBorderOpacityPercent(groupId,alpha);
                })), () -> {
                    TestModClient.setGroupBorderColor(groupId,PvPOverlayConfig.DEFAULT_GROUP_BORDER_COLOR);
                    TestModClient.setGroupBorderOpacityPercent(groupId,100);
                });

        sliderRow("slider.pvp-overlay.group_padding",0,32,group.paddingX,
                v -> TestModClient.setGroupPadding(groupId,v),8,
                Component.translatable("label.pvp-overlay.group_padding"));
        sliderRow("slider.pvp-overlay.group_line_gap",0,20,group.lineGap,
                v -> TestModClient.setGroupLineGap(groupId,v),3,
                Component.translatable("label.pvp-overlay.group_line_gap"));
        sliderRow("slider.pvp-overlay.group_scale",50,200,group.scalePercent,
                v -> TestModClient.setGroupScalePercent(groupId,v),100,
                Component.translatable("label.pvp-overlay.group_scale"));
    }
}
