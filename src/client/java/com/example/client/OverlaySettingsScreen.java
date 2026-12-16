package com.example.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import java.util.ArrayList;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import java.util.function.Consumer;
import java.util.function.Function;

/** A single responsive settings column; only visible rows are registered as widgets. */
public abstract class OverlaySettingsScreen extends Screen {
    protected final Screen parent;
    protected int firstRow;
    private final ArrayList<Row> rows = new ArrayList<>();
    private final ArrayList<Decoration> decorations = new ArrayList<>();
    private final ArrayList<Runnable> beforeRender = new ArrayList<>();
    private String commonDropdown;
    private int shownRows;
    private int contentX;
    private int contentWidth;
    private static final int ROW_HEIGHT = 24;
    private static final int FOOTER_HEIGHT = 28;
    protected static final Identifier GEAR = Identifier.fromNamespaceAndPath(
            "pvp-overlay", "textures/gui/config-button-gear.png");
    protected static final Identifier PALETTE = Identifier.fromNamespaceAndPath(
            "pvp-overlay", "textures/gui/config-button-color-palette.png");

    protected OverlaySettingsScreen(Screen parent, Component title) {
        super(title);
        this.parent = parent;
    }

    protected int headerHeight() { return 32; }
    protected int preferredWidth() { return 280; }
    protected abstract void defineRows();

    @Override
    protected void init() {
        rows.clear();
        decorations.clear();
        beforeRender.clear();
        defineRows();
        contentWidth = Math.max(1, Math.min(preferredWidth(), width - 16));
        contentX = (width - contentWidth) / 2;
        shownRows = Math.max(1, (height - headerHeight() - FOOTER_HEIGHT) / ROW_HEIGHT);
        firstRow = Math.max(0, Math.min(firstRow, maxFirstRow()));
        for (int i = firstRow; i < Math.min(rows.size(), firstRow + shownRows); i++) {
            rows.get(i).build(contentX, headerHeight() + (i - firstRow) * ROW_HEIGHT, contentWidth);
        }

        int navWidth = Math.min(24, Math.max(12, contentWidth / 6));
        int footerY = height - 24;
        Button previous = button(Component.literal("▲"), contentX, footerY, navWidth, () -> scroll(-1));
        previous.active = firstRow > 0;
        previous.setTooltip(Tooltip.create(Component.translatable("button.pvp-overlay.scroll_up")));
        Button next = button(Component.literal("▼"), contentX + contentWidth - navWidth, footerY, navWidth, () -> scroll(1));
        next.active = firstRow < maxFirstRow();
        next.setTooltip(Tooltip.create(Component.translatable("button.pvp-overlay.scroll_down")));
        button(Component.translatable("button.pvp-overlay.done"), contentX + navWidth + 4,
                footerY, Math.max(1, contentWidth - 2 * navWidth - 8), this::onClose);
    }

    protected final void choice(String key, String selected, String[] choices,
                                Function<String,String> labels, Consumer<String> setter, Runnable changed) {
        int headerRow=rowCount();
        row((x,y,w)->button(Component.translatable(key).append(": ").append(labels.apply(selected))
                .append(key.equals(commonDropdown)?" ▲":" ▼"),x,y,w,()->{
            commonDropdown=key.equals(commonDropdown)?null:key;
            firstRow=headerRow;rebuildWidgets();
        }));
        if(key.equals(commonDropdown))for(String option:choices)
            row((x,y,w)->button(Component.literal((option.equals(selected)?"✓ ":"    ")+labels.apply(option)),
                    x+10,y,Math.max(1,w-10),()->{
                setter.accept(option);changed.run();commonDropdown=null;firstRow=headerRow;rebuildWidgets();
            }));
    }

    protected final void textInput(Component label,Supplier<String> getter,Consumer<String> setter,int limit,Runnable changed){
        row((x,y,w)->{
            EditBox box=new EditBox(font,x,y,w,20,label);
            box.setMaxLength(limit*2);box.setHint(label);box.setTooltip(Tooltip.create(label));box.setValue(getter.get());
            box.setResponder(raw->{
                String cleaned=DistanceDisplaySettings.sanitize(raw,limit);
                if(!raw.equals(cleaned)){box.setValue(cleaned);return;}
                setter.accept(cleaned);changed.run();
            });
            addRenderableWidget(box);
        });
    }

    protected final void textColor(Component title,Supplier<String> get,Consumer<String> set,String fallback,Runnable changed) {
        colorRow(()->title.copy().withStyle(st->st.withColor(PvPOverlayConfig.parseRgb(get.get(),0xFFFFFFFF)&0xFFFFFF)),
                get,100,()->Minecraft.getInstance().setScreen(new ColorPickerScreen(this,title,get.get(),v->{set.accept(v);changed.run();})),
                ()->{set.accept(fallback);changed.run();});
    }

    protected final void appearanceRows(TextAppearance a,Runnable changed){
        choice("button.pvp-overlay.idle_mode",a.idleMode,TextAppearance.IDLE_MODES,
                v->Component.translatable("option.pvp-overlay.idle."+v).getString(),v->a.idleMode=v,changed);
        if("custom".equals(a.idleMode))textInput(Component.translatable("button.pvp-overlay.idle_custom"),()->a.customIdle,v->a.customIdle=v,32,changed);
        actionRow(()->toggleText("button.pvp-overlay.stable_width",a.stableWidth),()->{a.stableWidth=!a.stableWidth;changed.run();});
        sliderRow("slider.pvp-overlay.text_opacity",0,100,a.opacityPercent,v->{a.opacityPercent=v;changed.run();},100,
                Component.translatable("label.pvp-overlay.text_opacity"));
    }

    protected final void previewLine(GuiGraphics graphics,MissAnalysisDisplay.RenderLine line,int y,int opacity){
        Minecraft mc=Minecraft.getInstance();
        float scale=Math.max(.01f,Math.min(1f,(width-20f)/Math.max(1,line.width(mc))));
        int w=(int)Math.ceil(line.width(mc)*scale),x=(width-w)/2;
        graphics.fill(x-4,y-2,x+w+4,y+12,0xAA000000);
        graphics.pose().pushMatrix();graphics.pose().translate(x,y);graphics.pose().scale(scale,scale);
        line.draw(graphics,mc,0,0,opacity);graphics.pose().popMatrix();
    }

    protected final int rowCount() { return rows.size(); }
    protected final void row(Row row) { rows.add(row); }

    protected final Button button(Component text, int x, int y, int w, Runnable action) {
        Button b = Button.builder(text, ignored -> action.run()).bounds(x, y, w, 20).build();
        addRenderableWidget(b);
        return b;
    }

    protected final void actionRow(Supplier<Component> message, Runnable action) {
        row((x, y, w) -> button(message.get(), x, y, w, () -> {
            action.run();
            rebuildWidgets();
        }));
    }

    protected final void navigationRow(Component message, Runnable action) {
        row((x, y, w) -> button(message, x, y, w, action));
    }

    protected final Component toggleText(String key, boolean on) {
        return Component.translatable(key).append(": ").append(
                Component.translatable(on ? "state.pvp-overlay.on" : "state.pvp-overlay.off")
                        .withStyle(style -> style.withColor(on ? 0x55FF55 : 0xFF5555)));
    }

    protected final void confirmReset(Component message, Runnable action) {
        Minecraft.getInstance().setScreen(new ConfirmActionScreen(
                this, Component.translatable("screen.pvp-overlay.confirm_reset.title"), message, action));
    }

    protected final Component resetMessage(Component setting) {
        return Component.translatable("screen.pvp-overlay.confirm_reset.setting", setting);
    }

    protected final void resetButton(int x, int y, int w, Component setting, Runnable action) {
        button(Component.translatable("button.pvp-overlay.reset"), x, y, w,
                () -> confirmReset(resetMessage(setting), action));
    }

    protected final int resetWidth(int w) {
        return Math.min(w / 3, Math.max(52, font.width(Component.translatable("button.pvp-overlay.reset")) + 10));
    }

    protected final void sliderRow(String textKey, int min, int max, int current, IntConsumer change,
                                   int defaultValue, Component resetLabel) {
        sliderRow(v -> Component.translatable(textKey, v), min, max, current, change, defaultValue, resetLabel);
    }

    protected final void sliderRow(IntFunction<Component> label, int min, int max, int current, IntConsumer change,
                                   int defaultValue, Component resetLabel) {
        row((x, y, w) -> {
            int rw = resetWidth(w);
            addRenderableWidget(new IntegerSlider(x, y, Math.max(1, w-rw-4), min, max, current,
                    label, change));
            resetButton(x+w-rw, y, rw, resetLabel, () -> change.accept(defaultValue));
        });
    }

    protected final void icon(Button b, Identifier texture) {
        decorations.add(graphics -> {
            int size = 14;
            graphics.blit(RenderPipelines.GUI_TEXTURED, texture,
                    b.getX() + (b.getWidth()-size)/2, b.getY() + (b.getHeight()-size)/2,
                    0.0F, 0.0F, size, size, size, size,
                    b.isHoveredOrFocused() ? 0xFFFFFFFF : 0xFFE0E0E0);
        });
    }

    protected final void swatch(int x, int y, IntSupplier color) {
        decorations.add(graphics -> {
            for (int dx = 0; dx < 16; dx += 4) {
                for (int dy = 0; dy < 16; dy += 4) {
                    int c = ((dx+dy)/4)%2 == 0 ? 0xFFCCCCCC : 0xFF777777;
                    graphics.fill(x+dx, y+dy, x+dx+4, y+dy+4, c);
                }
            }
            int argb = color.getAsInt();
            if ((argb >>> 24) > 0) graphics.fill(x, y, x+16, y+16, argb);
            graphics.renderOutline(x, y, 16, 16, 0xFFFFFFFF);
        });
    }

    protected final void colorRow(Component label, String hex, int opacity, Runnable picker, Runnable reset) {
        colorRow(() -> label, () -> hex, opacity, picker, reset);
    }

    protected final void colorRow(Supplier<Component> label, Supplier<String> hex, int opacity,
                                  Runnable picker, Runnable reset) {
        row((x, y, w) -> {
            int rw = resetWidth(w);
            int paletteX = x+w-rw-28;
            int colorX = paletteX-20;
            Button textButton = button(label.get(), x, y, Math.max(1, colorX-x-4), picker);
            beforeRender.add(() -> {
                Component updated = label.get();
                if (!updated.equals(textButton.getMessage())) textButton.setMessage(updated);
            });
            swatch(colorX, y+2, () -> PvPOverlayConfig.colorWithOpacity(hex.get(), opacity, 0xFFFFFFFF));
            Button b = button(Component.literal(" "), paletteX, y, 24, picker);
            b.setTooltip(Tooltip.create(label.get()));
            icon(b, PALETTE);
            resetButton(x+w-rw, y, rw, label.get(), reset);
        });
    }

    private int maxFirstRow() { return Math.max(0, rows.size() - shownRows); }

    protected final void scroll(int amount) {
        int next = Math.max(0, Math.min(maxFirstRow(), firstRow + amount));
        if (next != firstRow) {
            firstRow = next;
            rebuildWidgets();
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (verticalAmount != 0 && maxFirstRow() > 0) {
            scroll(verticalAmount > 0 ? -1 : 1);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (TestModClient.isOpenConfigKey(event) && !(getFocused() instanceof EditBox)) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void onClose() { Minecraft.getInstance().setScreen(parent); }

    protected void drawHeader(GuiGraphics graphics) {
        graphics.drawCenteredString(font, title, width/2, 12, 0xFFFFFFFF);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        TestModClient.drawConfigMenuBackdrop(graphics, width, height);
        drawHeader(graphics);
        for (Runnable update : beforeRender) update.run();
        super.render(graphics, mouseX, mouseY, delta);
        for (Decoration decoration : decorations) decoration.draw(graphics);
        if (maxFirstRow() > 0) {
            int top = headerHeight();
            int track = Math.max(1, height-FOOTER_HEIGHT-top);
            int thumb = Math.max(4, track * Math.min(shownRows, rows.size()) / rows.size());
            int y = top + (track-thumb)*firstRow/maxFirstRow();
            int x = Math.min(width-4, contentX+contentWidth+3);
            graphics.fill(x, top, x+3, top+track, 0x55333333);
            graphics.fill(x, y, x+3, y+thumb, 0xFFAAAAAA);
        }
    }

    @FunctionalInterface protected interface Row { void build(int x, int y, int w); }
    @FunctionalInterface private interface Decoration { void draw(GuiGraphics graphics); }

    private static final class IntegerSlider extends AbstractSliderButton {
        private final int min, max;
        private final IntFunction<Component> label;
        private final IntConsumer change;
        IntegerSlider(int x, int y, int width, int min, int max, int current,
                      IntFunction<Component> label, IntConsumer change) {
            super(x, y, width, 20, label.apply(current), (current-min)/(double)(max-min));
            this.min = min;
            this.max = max;
            this.label = label;
            this.change = change;
        }
        private int raw() { return min + (int)Math.round(value*(max-min)); }
        @Override protected void updateMessage() { setMessage(label.apply(raw())); }
        @Override protected void applyValue() { change.accept(raw()); }
    }
}
