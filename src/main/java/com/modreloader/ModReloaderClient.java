package com.modreloader;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.toast.SystemToast;
import net.minecraft.text.Text;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ModReloaderClient implements ClientModInitializer {
    public static final String MOD_ID = "mod-reloader";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitializeClient() {
        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (screen instanceof TitleScreen titleScreen) {
                int buttonWidth = 98;
                int buttonHeight = 20;
                int x = 10;
                int y = scaledHeight - 44;

                ButtonWidget reloadButton = ButtonWidget.builder(
                        Text.translatable("mod-reloader.button.reload"),
                        button -> handleReloadClick(client, titleScreen)
                ).dimensions(x, y, buttonWidth, buttonHeight).build();

                Screens.getButtons(titleScreen).add(reloadButton);
            }
        });
    }

    private static void handleReloadClick(MinecraftClient client, TitleScreen titleScreen) {
        ModHotReloader.ReloadResult result = ModHotReloader.reloadNewMods();

        // Reload resource packs so newly added assets/translations are picked up
        client.reloadResources();

        SystemToast.add(
                client.getToastManager(),
                SystemToast.Type.PERIODIC_NOTIFICATION,
                Text.translatable("mod-reloader.toast.title"),
                Text.translatable(
                        "mod-reloader.toast.summary",
                        result.loaded().size(),
                        result.restartRequired().size()
                )
        );

        client.setScreen(new ReloadResultScreen(titleScreen, result));
    }
}
