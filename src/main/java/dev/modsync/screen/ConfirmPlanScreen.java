package dev.modsync.screen;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;

public final class ConfirmPlanScreen extends Screen {
    private final Screen parent;
    private final List<String> lines;
    private final List<String> blockers;
    private final boolean canApply;
    private final boolean canWaitForNextStart;
    private final Runnable onInstall;
    private final Runnable onInstallNextStart;
    private final Runnable onCancel;

    private List<OrderedText> displayLines = List.of();
    private List<Boolean> isBlockerLine = List.of();
    private double scrollOffset;

    public ConfirmPlanScreen(
            Screen parent,
            List<String> lines,
            List<String> blockers,
            boolean canApply,
            boolean canWaitForNextStart,
            Runnable onInstall,
            Runnable onInstallNextStart,
            Runnable onCancel
    ) {
        super(Text.literal("Confirm Mod Changes"));
        this.parent = parent;
        this.lines = List.copyOf(lines);
        this.blockers = List.copyOf(blockers);
        this.canApply = canApply;
        this.canWaitForNextStart = canWaitForNextStart;
        this.onInstall = onInstall;
        this.onInstallNextStart = onInstallNextStart;
        this.onCancel = onCancel;
    }

    @Override
    protected void init() {
        int maxTextWidth = Math.min(500, this.width - 48);
        List<OrderedText> wrapped = new ArrayList<>();
        List<Boolean> blockerFlags = new ArrayList<>();

        for (String line : lines) {
            List<OrderedText> parts = this.textRenderer.wrapLines(Text.literal(line), maxTextWidth);
            for (OrderedText part : parts) {
                wrapped.add(part);
                blockerFlags.add(false);
            }
        }

        if (!blockers.isEmpty()) {
            wrapped.add(OrderedText.EMPTY);
            blockerFlags.add(false);
            String heading = canApply ? "Version Mismatches / Warnings:" : "Blockers / Version Mismatches:";
            for (OrderedText part : this.textRenderer.wrapLines(Text.literal(heading), maxTextWidth)) {
                wrapped.add(part);
                blockerFlags.add(true);
            }
            for (String blocker : blockers) {
                for (OrderedText part : this.textRenderer.wrapLines(Text.literal(blocker), maxTextWidth)) {
                    wrapped.add(part);
                    blockerFlags.add(true);
                }
            }
        }

        this.displayLines = wrapped;
        this.isBlockerLine = blockerFlags;
        this.scrollOffset = 0;

        int btnY = this.height - 32;
        if (canWaitForNextStart) {
            int gap = 6;
            int wInstall = 100;
            int wLater = 160;
            int wCancel = 100;
            int total = wInstall + wLater + wCancel + gap * 2;
            int x = this.width / 2 - total / 2;

            ButtonWidget installBtn = addDrawableChild(ButtonWidget.builder(Text.literal("Install"), btn -> onInstall.run())
                    .dimensions(x, btnY, wInstall, 20)
                    .build());
            installBtn.active = canApply;

            addDrawableChild(ButtonWidget.builder(Text.literal("Install and restart later"), btn -> onInstallNextStart.run())
                    .dimensions(x + wInstall + gap, btnY, wLater, 20)
                    .build());

            addDrawableChild(ButtonWidget.builder(Text.literal("Cancel"), btn -> onCancel.run())
                    .dimensions(x + wInstall + gap + wLater + gap, btnY, wCancel, 20)
                    .build());
        } else {
            int gap = 8;
            int btnW = 130;
            ButtonWidget installBtn = addDrawableChild(ButtonWidget.builder(Text.literal("Install"), btn -> onInstall.run())
                    .dimensions(this.width / 2 - btnW - gap / 2, btnY, btnW, 20)
                    .build());
            installBtn.active = canApply;

            addDrawableChild(ButtonWidget.builder(Text.literal("Cancel"), btn -> onCancel.run())
                    .dimensions(this.width / 2 + gap / 2, btnY, btnW, 20)
                    .build());
        }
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
        context.drawCenteredTextWithShadow(this.textRenderer, this.title, this.width / 2, 16, 0xFFFFFF);

        int boxWidth = Math.min(520, this.width - 36);
        int left = (this.width - boxWidth) / 2;
        int top = 36;
        int bottom = this.height - 46;
        context.fill(left, top, left + boxWidth, bottom, 0x80000000);

        context.enableScissor(left + 4, top + 4, left + boxWidth - 4, bottom - 4);
        int y = top + 8 - (int) Math.round(scrollOffset);
        for (int i = 0; i < displayLines.size(); i++) {
            int color = isBlockerLine.get(i) ? 0xFF7777 : 0xE8E8E8;
            context.drawTextWithShadow(this.textRenderer, displayLines.get(i), left + 10, y, color);
            y += 12;
        }
        context.disableScissor();
    }

    @Override
    public void close() {
        onCancel.run();
    }
}
