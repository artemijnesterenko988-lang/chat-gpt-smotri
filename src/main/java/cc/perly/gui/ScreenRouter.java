package cc.perly.gui;

import cc.perly.gui.screen.PerlyMainMenuScreen;
import cc.perly.gui.screen.PerlyPauseScreen;
import cc.perly.gui.screen.PerlyPlayScreen;
import cc.perly.gui.screen.PerlySettingsScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;

/**
 * Maps the vanilla screens that make up the navigation backbone to their Perly replacements.
 * Only exact vanilla classes are replaced, so subclasses and Perly screens pass through untouched.
 */
public final class ScreenRouter {
    private ScreenRouter() {}

    public static Screen route(Screen screen) {
        if (screen == null) return null;
        Class<?> c = screen.getClass();
        MinecraftClient mc = MinecraftClient.getInstance();
        Screen current = mc.currentScreen;

        if (c == TitleScreen.class) return new PerlyMainMenuScreen();
        if (c == GameMenuScreen.class) return new PerlyPauseScreen();
        if (c == OptionsScreen.class) return new PerlySettingsScreen(current != null ? current : fallbackParent(mc));
        if (c == SelectWorldScreen.class || c == MultiplayerScreen.class) {
            return new PerlyPlayScreen(current instanceof PerlyMainMenuScreen ? current : new PerlyMainMenuScreen());
        }
        return screen;
    }

    private static Screen fallbackParent(MinecraftClient mc) {
        return mc.world != null ? new PerlyPauseScreen() : new PerlyMainMenuScreen();
    }
}
