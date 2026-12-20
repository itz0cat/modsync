package dev.modsync.screen;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;

public final class WarningScreen extends Screen {
    private final Screen parent;
    private final List<String> lines;
    private final String acceptText;
    private final Runnable onAccept;
    private final Runnable onDecline;
    private final long unlockAtMillis;
    private List<OrderedText> wrapped = List.of();
    private ButtonWidget acceptButton;

    public WarningScreen(
            Screen parent,
            String title,
            List<String> lines,
            int waitSeconds,
            String acceptText,
            Runnable onAccept,
            Runnable onDecline
    ) {
        super(Text.literal(title != null && !title.isBlank() ? title : "Download Warning"));
        this.parent = parent;
        this.lines = List.copyOf(lines);
        this.acceptText = acceptText != null && !acceptText.isBlank() ? acceptText : "Accept";
        this.onAccept = onAccept;
        this.onDecline = onDecline;
        this.unlockAtMillis = System.currentTimeMillis() + Math.max(0, waitSeconds) * 1000L;
    }

    @Override
    protected void init() {
        int maxTextWidth = Math.min(460, this.width - 48);
        List<OrderedText> out = new ArrayList<>();
        for (String line : lines) {
            out.addAll(this.textRenderer.wrapLines(Text.literal(line), maxTextWidth));
        }
        this.wrapped = out;

        int btnY = this.height - 34;
        int btnW = 140;
        int gap = 8;
        this.acceptButton = addDrawableChild(ButtonWidget.builder(getAcceptLabel(), btn -> onAccept.run())
                .dimensions(this.width / 2 - btnW - gap / 2, btnY, btnW, 20)
                .build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Decline"), btn -> onDecline.run())
                .dimensions(this.width / 2 + gap / 2, btnY, btnW, 20)
                .build());
        updateAcceptButton();
    }

    @Override
    public void tick() {
        updateAcceptButton();
    }

    private void updateAcceptButton() {
        if (acceptButton == null) {
            return;
        }
        long remainingMs = unlockAtMillis - System.currentTimeMillis();
        if (remainingMs > 0) {
            acceptButton.active = false;
            long secs = (remainingMs + 999L) / 1000L;
            acceptButton.setMessage(Text.literal(acceptText + " (" + secs + "s)"));
        } else {
            acceptButton.active = true;
            acceptButton.setMessage(getAcceptLabel());
        }
    }

    private Text getAcceptLabel() {
        return Text.literal(acceptText);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        updateAcceptButton();
        super.render(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(this.textRenderer, this.title, this.width / 2, 24, 0xFFCC55);
        int y = 48;
        int maxY = this.height - 48;
        for (OrderedText line : wrapped) {
            if (y > maxY) {
                break;
            }
            context.drawTextWithShadow(this.textRenderer, line, Math.max(24, (this.width - Math.min(460, this.width - 48)) / 2), y, 0xE0E0E0);
            y += 11;
        }
    }

    @Override
    public void close() {
        onDecline.run();
    }
}
