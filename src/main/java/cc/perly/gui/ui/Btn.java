package cc.perly.gui.ui;

/** Button drawn in design space. */
public class Btn {
    public enum Kind { PRIMARY, SECONDARY, DANGER, GHOST, NAV }

    public float x, y, w, h, px = 13f, offY, hover;
    public String label;
    public Kind kind;
    public int icon;
    public boolean enabled = true, visible = true, selected;
    public Runnable action;
    /** optional custom icon painter for NAV buttons: (screen, cx, cy, color, holeColor) */
    public IconPainter painter;

    public interface IconPainter { void paint(PerlyScreen s, float cx, float cy, int color, int hole); }

    public Btn(float x, float y, float w, float h, String label, Kind kind, Runnable action) {
        this.x = x; this.y = y; this.w = w; this.h = h;
        this.label = label; this.kind = kind; this.action = action;
    }

    public Btn icon(int icon) { this.icon = icon; return this; }
    public Btn px(float px) { this.px = px; return this; }

    public boolean hit(double mx, double my) {
        return mx >= x && mx < x + w && my >= y + offY && my < y + offY + h;
    }

    public void draw(PerlyScreen p) {
        if (!visible) return;
        boolean hit = enabled && hit(p.mx, p.my);
        hover += ((hit ? 1f : 0f) - hover) * Math.min(1f, p.dt * 16f);
        float yy = y + offY, r = Math.min(10f, h / 2.4f);
        int textCol, hole = 0xFF1E1E22;
        switch (kind) {
            case PRIMARY -> {
                int t = PerlyScreen.lerp(PerlyScreen.ORANGE_L, 0xFFFFB066, hover * 0.6f);
                int b = PerlyScreen.lerp(PerlyScreen.ORANGE_D, PerlyScreen.ORANGE, hover * 0.8f);
                if (hover > 0.01f) p.rrect(x - 2, yy - 2, w + 4, h + 4, r + 2, PerlyScreen.alpha(PerlyScreen.ORANGE, 0.28f * hover));
                p.rrect(x, yy, w, h, r, t, b);
                textCol = 0xFFFFFFFF;
            }
            case DANGER -> {
                int f = PerlyScreen.lerp(0xFF221A1B, 0xFF3A1E20, hover);
                p.rrectB(x, yy, w, h, r, f, PerlyScreen.lerp(0xFF3A2A2C, PerlyScreen.RED, hover), 1);
                textCol = PerlyScreen.lerp(0xFFE8B4B0, 0xFFFFD2CE, hover);
            }
            case GHOST -> {
                p.rrectB(x, yy, w, h, r, PerlyScreen.lerp(0xFF1B1B1E, 0xFF26262B, hover), 0xFF2A2A2F, 1);
                textCol = PerlyScreen.lerp(0xFFB4B4BC, 0xFFFFFFFF, hover);
            }
            case NAV -> {
                if (selected) {
                    hole = 0xFFE9740E;
                    p.rrect(x - 1, yy - 1, w + 2, h + 2, r + 1, PerlyScreen.alpha(PerlyScreen.ORANGE, 0.25f));
                    p.rrect(x, yy, w, h, r, 0xFFFF8F2A, 0xFFD9650A);
                    textCol = 0xFFFFFFFF;
                } else {
                    hole = PerlyScreen.lerp(0xFF1E1E22, 0xFF2A2A30, hover);
                    p.rrectB(x, yy, w, h, r, hole, PerlyScreen.lerp(0xFF26262A, 0xFF3A3A40, hover), 1);
                    textCol = PerlyScreen.lerp(0xFFD6D6DA, 0xFFFFFFFF, hover);
                }
            }
            default -> {
                hole = PerlyScreen.lerp(0xFF1E1E22, 0xFF2A2A30, hover);
                p.rrectB(x, yy, w, h, r, hole, PerlyScreen.lerp(0xFF303036, PerlyScreen.ORANGE, hover * 0.7f), 1);
                textCol = PerlyScreen.lerp(0xFFE4E4E8, 0xFFFFFFFF, hover);
            }
        }
        if (!enabled) textCol = PerlyScreen.alpha(textCol, 0.4f);

        if (kind == Kind.NAV) {
            float cy = yy + h / 2f;
            if (painter != null) painter.paint(p, x + 38, cy, enabled ? textCol : PerlyScreen.alpha(textCol, 0.4f), hole);
            p.textM(label, x + 76, cy, px, textCol, false);
            return;
        }
        float tw = p.tw(label, px, true);
        float iconW = icon != 0 ? px * 0.9f + 8 : 0;
        float sx = x + (w - tw - iconW) / 2f;
        float cy = yy + h / 2f;
        if (icon != 0) p.icon(icon, sx + px * 0.45f, cy, px * 0.9f, textCol);
        p.textM(label, sx + iconW, cy, px, textCol, true);
        if (!enabled) p.rrect(x, yy, w, h, r, 0x55101012);
    }
}
