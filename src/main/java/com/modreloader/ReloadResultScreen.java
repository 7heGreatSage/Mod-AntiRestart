package com.modreloader;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

public class ReloadResultScreen extends Screen {
    private final Screen parent;
    private final ModHotReloader.ReloadResult result;
    private final List<String> lines = new ArrayList<>();

    public ReloadResultScreen(Screen parent, ModHotReloader.ReloadResult result) {
        super(Text.translatable("mod-reloader.screen.title"));
        this.parent = parent;
        this.result = result;
        buildSummaryLines();
    }

    private void buildSummaryLines() {
        lines.add("Already active: " + result.alreadyLoadedCount() + " mod(s)");
        lines.add("");

        if (!result.loaded().isEmpty()) {
            lines.add("Hot-loaded (" + result.loaded().size() + "):");
            for (ModHotReloader.ModEntryStatus entry : result.loaded()) {
                lines.add("  + " + entry.displayName() + " [" + entry.modId() + "] - " + entry.detail());
            }
            lines.add("");
        }

        if (!result.restartRequired().isEmpty()) {
            lines.add("Restart required (" + result.restartRequired().size() + "):");
            for (ModHotReloader.ModEntryStatus entry : result.restartRequired()) {
                lines.add("  ! " + entry.displayName() + " [" + entry.modId() + "] - " + entry.detail());
            }
            lines.add("");
        }

        if (!result.failed().isEmpty()) {
            lines.add("Failed at runtime (" + result.failed().size() + "):");
            for (ModHotReloader.ModEntryStatus entry : result.failed()) {
                lines.add("  x " + entry.displayName() + " - " + entry.detail());
            }
        }

        if (result.loaded().isEmpty() && result.restartRequired().isEmpty() && result.failed().isEmpty()) {
            lines.add("No new mod JARs found in your mods folder.");
        }
    }

    @Override
    protected void init() {
        this.addDrawableChild(ButtonWidget.builder(
                Text.translatable("mod-reloader.screen.done"),
                button -> {
                    if (this.client != null) {
                        this.client.setScreen(this.parent);
                    }
                }
        ).dimensions(this.width / 2 - 100, this.height - 36, 200, 20).build());
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(this.textRenderer, this.title, this.width / 2, 18, 0xFFFFFFFF);

        int y = 44;
        int maxLines = Math.max(1, (this.height - 90) / 12);
        for (int i = 0; i < Math.min(lines.size(), maxLines); i++) {
            String line = lines.get(i);
            int color = 0xFFE0E0E0;
            if (line.startsWith("  +")) {
                color = 0xFF55FF55;
            } else if (line.startsWith("  !")) {
                color = 0xFFFFAA00;
            } else if (line.startsWith("  x")) {
                color = 0xFFFF5555;
            }
            context.drawTextWithShadow(this.textRenderer, Text.literal(line), 24, y, color);
            y += 12;
        }
    }

    @Override
    public void close() {
        if (this.client != null) {
            this.client.setScreen(this.parent);
        }
    }
}
