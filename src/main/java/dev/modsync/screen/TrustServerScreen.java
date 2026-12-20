package dev.modsync.screen;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;

public final class TrustServerScreen extends Screen {
    private final Screen parent;
    private final String serverHost;
    private final String manifestUrl;
    private final List<String> lines;
    private final Runnable onTrust;
    private final Runnable onCancel;

    private List<OrderedText> displayLines = List.of();
    private double scrollOffset;

    public TrustServerScreen(
            Screen parent,
            String serverHost,
            String manifestUrl,
            List<String> lines,
            Runnable onTrust,
            Runnable onCancel
    ) {
        super(Text.literal("Trust Server Mod List?"));
        this.parent = parent;
        this.serverHost = serverHost;
        this.manifestUrl = manifestUrl;
        this.lines = List.copyOf(lines);
        this.onTrust = onTrust;
        this.onCancel = onCancel;
    }

    @Override
    protected void init() {
        int maxTextWidth = Math.min(500, this.width - 48);
        List<OrderedText> wrapped = new ArrayList<>();
        wrapped.addAll(this.textRenderer.wrapLines(
                Text.literal("First time joining " + serverHost + " with ModSync."), maxTextWidth));
        wrapped.addAll(this.textRenderer.wrapLines(
                Text.literal("Source: " + manifestUrl), maxTextWidth));
        wrapped.add(OrderedText.EMPTY);
        for (String line : lines) {
            wrapped.addAll(this.textRenderer.wrapLines(Text.literal(line), maxTextWidth));
        }
        this.displayLines = wrapped;
        this.scrollOffset = 0;

        int btnY = this.height - 32;
        int gap = 8;
        int btnW = 140;
        addDrawableChild(ButtonWidget.builder(Text.literal("Trust & Continue"), btn -> onTrust.run())
                .dimensions(this.width / 2 - btnW - gap / 2, btnY, btnW, 20)
                .build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Cancel"), btn -> onCancel.run())
                .dimensions(this.width / 2 + gap / 2, btnY, btnW, 20)
                .build());
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        int lineHeight = 12;
        int visibleHeight = Math.max(40, this.height - 86);
        int contentHeight = displayLines.size() * lineHeight;
        int maxScroll = Math.max(0, contentHeight - visibleHeight);
        if (maxScroll > 0) {
            scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset - verticalAmount * 20));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(this.textRenderer, this.title, this.width / 2, 16, 0xFFCC55);

        int boxWidth = Math.min(520, this.width - 36);
        int left = (this.width - boxWidth) / 2;
        int top = 36;
        int bottom = this.height - 46;
        context.fill(left, top, left + boxWidth, bottom, 0x80000000);

        context.enableScissor(left + 4, top + 4, left + boxWidth - 4, bottom - 4);
        int y = top + 8 - (int) Math.round(scrollOffset);
        for (OrderedText line : displayLines) {
            context.drawTextWithShadow(this.textRenderer, line, left + 10, y, 0xE8E8E8);
            y += 12;
        }
        context.disableScissor();
    }

    @Override
    public void close() {
        onCancel.run();
    }
}
