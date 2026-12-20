package dev.modsync.screen;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;

public final class MessageScreen extends Screen {
    private final Screen parent;
    private final List<String> lines;
    private final Text actionLabel;
    private final Runnable onAction;
    private List<OrderedText> wrapped = List.of();

    public MessageScreen(Screen parent, Text title, List<String> lines) {
        this(parent, title, lines, null, null);
    }

    public MessageScreen(Screen parent, Text title, List<String> lines, Text actionLabel, Runnable onAction) {
        super(title);
        this.parent = parent;
        this.lines = List.copyOf(lines);
        this.actionLabel = actionLabel;
        this.onAction = onAction;
    }

    @Override
    protected void init() {
        int maxTextWidth = Math.min(420, this.width - 48);
        List<OrderedText> out = new ArrayList<>();
        for (String line : lines) {
            out.addAll(this.textRenderer.wrapLines(Text.literal(line), maxTextWidth));
        }
        this.wrapped = out;

        int buttonY = Math.min(this.height - 40, this.height / 2 + Math.max(40, (out.size() * 12) / 2 + 24));
        if (actionLabel != null && onAction != null) {
            int gap = 8;
            int btnWidth = 140;
            int leftX = this.width / 2 - btnWidth - gap / 2;
            int rightX = this.width / 2 + gap / 2;
            addDrawableChild(ButtonWidget.builder(actionLabel, btn -> onAction.run())
                    .dimensions(leftX, buttonY, btnWidth, 20)
                    .build());
            addDrawableChild(ButtonWidget.builder(Text.literal("Back"), btn -> close())
                    .dimensions(rightX, buttonY, btnWidth, 20)
                    .build());
        } else {
            addDrawableChild(ButtonWidget.builder(Text.literal("Back"), btn -> close())
                    .dimensions(this.width / 2 - 100, buttonY, 200, 20)
                    .build());
        }
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        int topY = Math.max(28, this.height / 2 - (wrapped.size() * 12) / 2 - 32);
        context.drawCenteredTextWithShadow(this.textRenderer, this.title, this.width / 2, topY, 0xFFFFFF);
        int y = topY + 24;
        for (OrderedText line : wrapped) {
            context.drawCenteredTextWithShadow(this.textRenderer, line, this.width / 2, y, 0xE0E0E0);
            y += 12;
        }
    }

    @Override
    public void close() {
        if (this.client != null) {
            this.client.setScreen(parent);
        }
    }
}
