package cc.perly.gui.ui;

import net.minecraft.client.MinecraftClient;
import org.lwjgl.glfw.GLFW;

/** Minimal single-line text input drawn in design space. */
public class Field {
    public float x, y, w, h;
    public String text = "", placeholder;
    public boolean focused, visible = true;
    public int maxLen = 128;
    private int cursor;

    public Field(float x, float y, float w, float h, String placeholder) {
        this.x = x; this.y = y; this.w = w; this.h = h; this.placeholder = placeholder;
    }

    public Field text(String t) { text = t == null ? "" : t; cursor = text.length(); return this; }
    public boolean hit(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + h; }

    public void clickAt(PerlyScreen p, double dx) {
        float rel = (float) dx - (x + 10);
        int best = text.length();
        for (int i = 0; i <= text.length(); i++) {
            if (p.tw(text.substring(0, i), 13f, false) >= rel) { best = i; break; }
        }
        cursor = best;
    }

    public void draw(PerlyScreen p) {
        if (!visible) return;
        float cy = y + h / 2f;
        p.rrectB(x, y, w, h, Math.min(8, h / 3), 0xFF161619, focused ? PerlyScreen.ORANGE : 0xFF2E2E33, 1);
        if (text.isEmpty() && !focused) {
            p.textM(placeholder, x + 10, cy, 13f, 0xFF7A7A82, false);
            return;
        }
        String shown = p.fit(text, 13f, false, w - 20);
        float room = w - 20;
        String before = text.substring(0, Math.min(cursor, text.length()));
        // keep the caret visible by scrolling the text left when it is too long
        float caretX = p.tw(before, 13f, false);
        float shift = Math.max(0, caretX - room + 4);
        if (p.tw(text, 13f, false) <= room) {
            p.textM(shown, x + 10, cy, 13f, PerlyScreen.TEXT, false);
        } else {
            int start = 0;
            while (start < text.length() && p.tw(text.substring(start, Math.min(cursor, text.length())), 13f, false) > room - 4) start++;
            String vis = text.substring(start);
            p.textM(p.fit(vis, 13f, false, room), x + 10, cy, 13f, PerlyScreen.TEXT, false);
            caretX = p.tw(text.substring(start, Math.min(cursor, text.length())), 13f, false);
            shift = 0;
        }
        if (focused && (System.currentTimeMillis() / 500) % 2 == 0) {
            p.fill(x + 10 + caretX - shift, y + 6, 1, h - 12, PerlyScreen.ORANGE_L);
        }
    }

    public boolean charTyped(char c) {
        if (c < 32 || c == 127 || text.length() >= maxLen) return false;
        text = text.substring(0, cursor) + c + text.substring(cursor);
        cursor++;
        return true;
    }

    public boolean keyPressed(MinecraftClient mc, int key) {
        boolean ctrl = net.minecraft.client.gui.screen.Screen.hasControlDown();
        switch (key) {
            case GLFW.GLFW_KEY_BACKSPACE -> {
                if (cursor > 0) { text = text.substring(0, cursor - 1) + text.substring(cursor); cursor--; }
                return true;
            }
            case GLFW.GLFW_KEY_DELETE -> {
                if (cursor < text.length()) text = text.substring(0, cursor) + text.substring(cursor + 1);
                return true;
            }
            case GLFW.GLFW_KEY_LEFT -> { cursor = Math.max(0, cursor - 1); return true; }
            case GLFW.GLFW_KEY_RIGHT -> { cursor = Math.min(text.length(), cursor + 1); return true; }
            case GLFW.GLFW_KEY_HOME -> { cursor = 0; return true; }
            case GLFW.GLFW_KEY_END -> { cursor = text.length(); return true; }
            default -> {}
        }
        if (ctrl && key == GLFW.GLFW_KEY_V) {
            String clip = mc.keyboard.getClipboard();
            if (clip != null) {
                for (char c : clip.toCharArray()) if (c >= 32 && c != 127) charTyped(c);
            }
            return true;
        }
        if (ctrl && key == GLFW.GLFW_KEY_A) { cursor = text.length(); return true; }
        return false;
    }
}
