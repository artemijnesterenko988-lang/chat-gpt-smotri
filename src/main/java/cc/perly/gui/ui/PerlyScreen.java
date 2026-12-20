package cc.perly.gui.ui;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;

import java.util.ArrayList;
import java.util.List;

/**
 * Base class of all Perly screens. Layout is done in a fixed 1344x756 "design space" (the size of the
 * reference images) which is uniformly scaled and centred, so the UI looks the same at any GUI scale.
 */
public abstract class PerlyScreen extends Screen {
    public static final float DW = 1344f, DH = 756f;
    public static final Identifier FONT = Identifier.of("perly", "inter");

    public static final int ORANGE = 0xFFF58220, ORANGE_L = 0xFFFF9B3D, ORANGE_D = 0xFFE06A0A;
    public static final int FRAME = 0xFF111113, PANEL = 0xFF18181B, CARD = 0xFF202024, CARD_SEL = 0xFF261C12;
    public static final int BORDER = 0xFF2C2C31, TEXT = 0xFFF2F2F4, MUTED = 0xFF8E8E96;
    public static final int GREEN = 0xFF4CD964, RED = 0xFFFF5A52;

    protected final Screen parent;
    protected float s = 1f, ox, oy, dt;
    protected double mx, my; // mouse in design space
    protected DrawContext g;
    protected final List<Btn> buttons = new ArrayList<>();
    protected final List<Field> fields = new ArrayList<>();
    private boolean built;
    private final long openedAt = System.nanoTime();
    private long lastFrame = openedAt;

    protected PerlyScreen(Text title, Screen parent) {
        super(title);
        this.parent = parent;
    }

    /** Create buttons/fields (design coordinates). Called once. */
    protected abstract void build();
    /** Draw screen content in design space. Buttons and fields are drawn afterwards. */
    protected abstract void draw();
    protected void tick(float dt) {}
    protected boolean onClick(double x, double y, int button) { return false; }
    protected boolean onRelease(double x, double y, int button) { return false; }
    protected boolean onDrag(double x, double y) { return false; }
    protected boolean onScroll(double x, double y, double amount) { return false; }

    // ---------------------------------------------------------------- lifecycle

    @Override
    protected void init() {
        recalc();
        if (!built) {
            built = true;
            build();
        }
    }

    private void recalc() {
        s = Math.min(width / DW, height / DH);
        ox = (width - DW * s) / 2f;
        oy = (height - DH * s) / 2f;
    }

    public float age() { return (System.nanoTime() - openedAt) / 1e9f; }

    @Override
    public void close() {
        client.setScreen(parent);
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        g = ctx;
        long now = System.nanoTime();
        dt = Math.min(0.1f, (now - lastFrame) / 1e9f);
        lastFrame = now;
        mx = (mouseX - ox) / s;
        my = (mouseY - oy) / s;
        tick(dt);
        drawBackground(ctx);
        MatrixStack m = ctx.getMatrices();
        m.push();
        m.translate(ox, oy, 0f);
        m.scale(s, s, 1f);
        draw();
        for (Field f : fields) f.draw(this);
        for (Btn b : buttons) b.draw(this);
        m.pop();
        float t = Math.min(1f, age() / 0.22f);
        int a = (int) ((1f - t * t) * 255f);
        if (a > 0) ctx.fill(0, 0, width, height, a << 24);
    }

    // ---------------------------------------------------------------- input

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        double dx = (x - ox) / s, dy = (y - oy) / s;
        boolean hitField = false;
        for (Field f : fields) {
            boolean h = f.visible && f.hit(dx, dy);
            f.focused = h;
            if (h) { f.clickAt(this, dx); hitField = true; }
        }
        if (hitField) return true;
        if (button == 0) {
            for (Btn b : buttons) {
                if (b.visible && b.enabled && b.hit(dx, dy)) {
                    click();
                    b.action.run();
                    return true;
                }
            }
        }
        return onClick(dx, dy, button);
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        return onRelease((x - ox) / s, (y - oy) / s, button) || super.mouseReleased(x, y, button);
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        return onDrag((x - ox) / s, (y - oy) / s) || super.mouseDragged(x, y, button, dx, dy);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        return onScroll((x - ox) / s, (y - oy) / s, vertical) || super.mouseScrolled(x, y, horizontal, vertical);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        for (Field f : fields) {
            if (f.focused && f.keyPressed(client, keyCode)) return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char chr, int modifiers) {
        for (Field f : fields) {
            if (f.focused && f.charTyped(chr)) return true;
        }
        return super.charTyped(chr, modifiers);
    }

    protected void click() {
        client.getSoundManager().play(PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0f));
    }

    protected Btn add(Btn b) { buttons.add(b); return b; }
    protected Field add(Field f) { fields.add(f); return f; }

    // ---------------------------------------------------------------- drawing helpers

    protected void drawBackground(DrawContext c) {
        float t = age();
        boolean inWorld = client != null && client.world != null;
        c.fill(0, 0, width, height, inWorld ? 0xCC08080A : 0xFF0A0A0C);
        MatrixStack m = c.getMatrices();
        float sway = (float) Math.sin(t * 0.35f) * 14f;
        streak(c, m, -width * 0.05f, height * 0.98f + sway, width * 1.3f, height * 0.30f, -33f, 0x58F58220);
        streak(c, m, -width * 0.02f, height * 1.12f - sway, width * 1.3f, height * 0.10f, -33f, 0x30F58220);
        streak(c, m, width * 0.52f, -height * 0.10f + sway, width * 1.0f, height * 0.16f, -33f, 0x30F58220);
        streak(c, m, width * 0.68f, -height * 0.30f - sway, width * 1.0f, height * 0.05f, -33f, 0x40F58220);
        c.fillGradient(0, 0, width, height / 3, 0x66000000, 0x00000000);
    }

    private static void streak(DrawContext c, MatrixStack m, float x, float y, float len, float thick, float deg, int color) {
        int clear = color & 0x00FFFFFF;
        m.push();
        m.translate(x, y, 0f);
        m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(deg));
        int h = Math.round(thick / 2f);
        c.fillGradient(0, -h, Math.round(len), 0, clear, color);
        c.fillGradient(0, 0, Math.round(len), h, color, clear);
        m.pop();
    }

    public void fill(float x, float y, float w, float h, int c) {
        g.fill(Math.round(x), Math.round(y), Math.round(x + w), Math.round(y + h), c);
    }

    public static int lerp(int a, int b, float t) {
        int r = 0;
        for (int sh = 24; sh >= 0; sh -= 8) {
            int ca = (a >> sh) & 255, cb = (b >> sh) & 255;
            r |= (Math.round(ca + (cb - ca) * t) & 255) << sh;
        }
        return r;
    }

    public static int alpha(int color, float f) {
        int a = Math.round(((color >>> 24) & 255) * f);
        return (a << 24) | (color & 0x00FFFFFF);
    }

    private static int corner(int r, int i) {
        double d = r - i - 0.5;
        return (int) Math.round(r - Math.sqrt(Math.max(0, r * r - d * d)));
    }

    /** Rounded rectangle with a vertical gradient (design units). */
    public void rrect(float x, float y, float w, float h, float r, int top, int bottom) {
        int X = Math.round(x), Y = Math.round(y), W = Math.round(w), H = Math.round(h);
        if (W <= 0 || H <= 0) return;
        int R = Math.max(0, Math.min(Math.round(r), Math.min(W, H) / 2));
        if (top == bottom) {
            for (int i = 0; i < R; i++) {
                int in = corner(R, i);
                g.fill(X + in, Y + i, X + W - in, Y + i + 1, top);
                g.fill(X + in, Y + H - 1 - i, X + W - in, Y + H - i, top);
            }
            g.fill(X, Y + R, X + W, Y + H - R, top);
        } else {
            for (int i = 0; i < H; i++) {
                int in = i < R ? corner(R, i) : (i >= H - R ? corner(R, H - 1 - i) : 0);
                g.fill(X + in, Y + i, X + W - in, Y + i + 1, lerp(top, bottom, H <= 1 ? 0 : i / (float) (H - 1)));
            }
        }
    }

    public void rrect(float x, float y, float w, float h, float r, int c) { rrect(x, y, w, h, r, c, c); }

    /** Opaque rounded rectangle with a border of the given thickness. */
    public void rrectB(float x, float y, float w, float h, float r, int fill, int border, float bw) {
        rrect(x, y, w, h, r, border);
        rrect(x + bw, y + bw, w - 2 * bw, h - 2 * bw, Math.max(0, r - bw), fill);
    }

    public void circle(float cx, float cy, float r, int c) { rrect(cx - r, cy - r, r * 2, r * 2, r, c); }

    // ---------------------------------------------------------------- text

    public Text styled(String t, boolean bold) {
        return Text.literal(t).setStyle(Style.EMPTY.withFont(FONT).withBold(bold));
    }

    /** Draw text with its line box top-left at (x, y); px is the nominal font size in design units. */
    public void text(String t, float x, float y, float px, int color, boolean bold) {
        if (t == null || t.isEmpty()) return;
        MatrixStack m = g.getMatrices();
        m.push();
        m.translate(x, y, 0f);
        float k = px / 9f;
        m.scale(k, k, 1f);
        g.drawText(textRenderer, styled(t, bold), 0, 0, color, false);
        m.pop();
    }

    public float tw(String t, float px, boolean bold) {
        return textRenderer.getWidth(styled(t, bold)) * px / 9f;
    }

    /** Text with its capital-letter band vertically centred on cy. */
    public void textM(String t, float x, float cy, float px, int color, boolean bold) {
        text(t, x, cy - px * 0.41f, px, color, bold);
    }

    public void textC(String t, float cx, float cy, float px, int color, boolean bold) {
        textM(t, cx - tw(t, px, bold) / 2f, cy, px, color, bold);
    }

    public void textR(String t, float right, float cy, float px, int color, boolean bold) {
        textM(t, right - tw(t, px, bold), cy, px, color, bold);
    }

    /** Shorten text with an ellipsis so it fits maxW. */
    public String fit(String t, float px, boolean bold, float maxW) {
        if (tw(t, px, bold) <= maxW) return t;
        String e = "…";
        int n = t.length();
        while (n > 0 && tw(t.substring(0, n) + e, px, bold) > maxW) n--;
        return t.substring(0, n) + e;
    }

    // ---------------------------------------------------------------- icons

    public static final int I_PLAY = 1, I_PLUS = 2, I_BACK = 3, I_CHECK = 4, I_CROSS = 5, I_REFRESH = 6;

    public void icon(int kind, float cx, float cy, float sz, int c) {
        int x = Math.round(cx - sz / 2f), y = Math.round(cy - sz / 2f), n = Math.round(sz);
        switch (kind) {
            case I_PLAY -> {
                for (int i = 0; i < n; i++) {
                    float h = n * (1f - i / (float) n);
                    fill(x + i, y + (n - h) / 2f, 1, h, c);
                }
            }
            case I_PLUS -> {
                fill(x, cy - 1, n, 2, c);
                fill(cx - 1, y, 2, n, c);
            }
            case I_BACK -> {
                fill(x, cy - 1, n, 2, c);
                for (int i = 0; i < n / 2; i++) {
                    fill(x + i, cy - i - 1, 2, 2, c);
                    fill(x + i, cy + i - 1, 2, 2, c);
                }
            }
            case I_CHECK -> {
                int a = Math.round(n * 0.38f);
                for (int i = 0; i < a; i++) fill(x + i, y + n * 0.5f + i, 2, 2, c);
                for (int i = 0; i < n - a; i++) fill(x + a + i - 1, y + n * 0.5f + a - 1 - i, 2, 2, c);
            }
            case I_CROSS -> {
                for (int i = 0; i < n; i++) {
                    fill(x + i, y + i, 2, 2, c);
                    fill(x + i, y + n - 2 - i, 2, 2, c);
                }
            }
            case I_REFRESH -> {
                // ring with a gap + arrow head
                float r = sz / 2f;
                rrect(cx - r, cy - r, sz, sz, r, c);
                rrect(cx - r + 2, cy - r + 2, sz - 4, sz - 4, r - 2, 0xFF1E1E22);
                fill(cx, cy - r - 1, r + 2, r * 0.9f, 0xFF1E1E22);
                fill(cx + 1, cy - r - 1, 4, 5, c);
            }
            default -> {}
        }
    }

    /** Draw an image of its natural size scaled to w x h (design units). */
    public void image(Identifier tex, float x, float y, float w, float h, int texW, int texH) {
        MatrixStack m = g.getMatrices();
        m.push();
        m.translate(x, y, 0f);
        m.scale(w / texW, h / texH, 1f);
        g.drawTexture(net.minecraft.client.render.RenderLayer::getGuiTextured, tex, 0, 0, 0f, 0f, texW, texH, texW, texH);
        m.pop();
    }

    public boolean over(float x, float y, float w, float h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    public static float ease(float t) {
        t = Math.max(0f, Math.min(1f, t));
        return 1f - (1f - t) * (1f - t) * (1f - t);
    }
}
