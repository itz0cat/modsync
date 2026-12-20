package dev.modsync.screen;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;

public final class FaultsWarningScreen extends Screen {
    private final Screen parent;
    private final List<String> lines;
    private final Runnable onConnectAnyway;
    private final Runnable onBack;
    private List<OrderedText> wrapped = List.of();

    public FaultsWarningScreen(Screen parent, List<String> lines, Runnable onConnectAnyway, Runnable onBack) {
        super(Text.literal("Applied With Faults"));
        this.parent = parent;
        this.lines = List.copyOf(lines);
        this.onConnectAnyway = onConnectAnyway;
        this.onBack = onBack;
    }

    @Override
    protected void init() {
        int maxTextWidth = Math.min(440, this.width - 48);
        List<OrderedText> out = new ArrayList<>();
        for (String line : lines) {
            out.addAll(this.textRenderer.wrapLines(Text.literal(line), maxTextWidth));
        }
        this.wrapped = out;

        int btnY = Math.min(this.height - 36, this.height / 2 + Math.max(40, (out.size() * 12) / 2 + 24));
        int btnW = 140;
        int gap = 8;
        addDrawableChild(ButtonWidget.builder(Text.literal("Connect Anyway"), btn -> onConnectAnyway.run())
                .dimensions(this.width / 2 - btnW - gap / 2, btnY, btnW, 20)
                .build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Back"), btn -> onBack.run())
                .dimensions(this.width / 2 + gap / 2, btnY, btnW, 20)
                .build());
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        int topY = Math.max(28, this.height / 2 - (wrapped.size() * 12) / 2 - 32);
        context.drawCenteredTextWithShadow(this.textRenderer, this.title, this.width / 2, topY, 0xFFAA44);
        int y = topY + 24;
        for (OrderedText line : wrapped) {
            context.drawCenteredTextWithShadow(this.textRenderer, line, this.width / 2, y, 0xE8E8E8);
            y += 12;
        }
    }

    @Override
    public void close() {
        onBack.run();
    }
}
