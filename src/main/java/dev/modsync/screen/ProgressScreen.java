package dev.modsync.screen;

import java.util.function.Supplier;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

public final class ProgressScreen extends Screen {
    private final Screen parent;
    private final Supplier<String> statusSupplier;
    private final Supplier<Float> progressSupplier;
    private volatile boolean cancelled;
    private boolean cancelable = true;
    private ButtonWidget cancelButton;

    public ProgressScreen(
            Screen parent,
            Text title,
            Supplier<String> statusSupplier,
            Supplier<Float> progressSupplier
    ) {
        super(title);
        this.parent = parent;
        this.statusSupplier = statusSupplier;
        this.progressSupplier = progressSupplier;
    }

    public boolean isCancelled() {
        return cancelled;
    }

    public void setCancelable(boolean cancelable) {
        this.cancelable = cancelable;
        if (cancelButton != null) {
            cancelButton.active = cancelable;
        }
    }

    @Override
    protected void init() {
        this.cancelButton = addDrawableChild(ButtonWidget.builder(Text.literal("Cancel"), btn -> close())
                .dimensions(this.width / 2 - 75, this.height / 2 + 40, 150, 20)
                .build());
        this.cancelButton.active = cancelable;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        int centerX = this.width / 2;
        int centerY = this.height / 2;

        context.drawCenteredTextWithShadow(this.textRenderer, this.title, centerX, centerY - 38, 0xFFFFFF);

        String status = statusSupplier.get();
        if (status == null || status.isBlank()) {
            status = "Working...";
        }
        context.drawCenteredTextWithShadow(this.textRenderer, Text.literal(status), centerX, centerY - 18, 0xCFCFCF);

        float frac = progressSupplier.get();
        if (Float.isNaN(frac) || frac < 0.0f) {
            frac = 0.0f;
        } else if (frac > 1.0f) {
            frac = 1.0f;
        }

        int barWidth = Math.min(260, this.width - 60);
        int barHeight = 8;
        int left = centerX - barWidth / 2;
        int top = centerY + 6;
        context.fill(left - 1, top - 1, left + barWidth + 1, top + barHeight + 1, 0xFF404040);
        context.fill(left, top, left + barWidth, top + barHeight, 0xFF1A1A1A);
        int fillWidth = Math.round(barWidth * frac);
        if (fillWidth > 0) {
            context.fill(left, top, left + fillWidth, top + barHeight, 0xFF55AA55);
        }
    }

    @Override
    public void close() {
        if (!cancelable) {
            return;
        }
        this.cancelled = true;
        if (this.client != null) {
            this.client.setScreen(parent);
        }
    }
}
