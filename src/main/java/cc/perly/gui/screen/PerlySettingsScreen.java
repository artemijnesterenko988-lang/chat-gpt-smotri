package cc.perly.gui.screen;

import cc.perly.gui.Config;
import cc.perly.gui.PerlyGuiClient;
import cc.perly.gui.ui.Btn;
import cc.perly.gui.ui.PerlyScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.option.KeybindsScreen;
import net.minecraft.client.gui.screen.option.LanguageOptionsScreen;
import net.minecraft.client.gui.screen.pack.PackScreen;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.GraphicsMode;
import net.minecraft.client.option.ParticlesMode;
import net.minecraft.client.option.SimpleOption;
import net.minecraft.resource.ResourcePackManager;
import net.minecraft.resource.ResourcePackProfile;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;
import java.util.function.Supplier;

/**
 * Custom settings screen. Every control reads/writes the real {@link GameOptions}; nothing is stored
 * separately except the "motion blur" toggle (see {@link Config}).
 */
public class PerlySettingsScreen extends PerlyScreen {
    // ---- geometry (reference scaled into 1344x756)
    private static final float PX = 400, PY = 110, PW = 908, PH = 513;
    private static final float ROW_X = 416, ROW_W = 876, ROW_H = 48, ROW_PITCH = 56, ROWS_TOP = 164, ROWS_BOT = 618;

    private enum RT { SLIDER, CYCLE, TOGGLE, ACTION, INFO }

    private static final class Row {
        RT t;
        String label, btnText;
        DoubleSupplier get;
        DoubleConsumer set;
        Supplier<String> val;
        Runnable prev, next, action;
        BooleanSupplier on;
        Consumer<Boolean> setOn;
        float knob = -1f;
    }

    private static final class Section {
        final String name;
        final int iconId;
        final List<Row> rows = new ArrayList<>();
        Runnable reset;
        Section(String name, int iconId) { this.name = name; this.iconId = iconId; }
    }

    private final List<Section> sections = new ArrayList<>();
    private final List<Btn> nav = new ArrayList<>();
    private int active;
    private float scroll, curScroll;
    private Row dragging;
    private GameOptions o;

    public PerlySettingsScreen(Screen parent) {
        super(Text.literal("Настройки"), parent);
    }

    // ---------------------------------------------------------------- rows

    private static Row slider(String label, DoubleSupplier get, DoubleConsumer set, Supplier<String> val) {
        Row r = new Row(); r.t = RT.SLIDER; r.label = label; r.get = get; r.set = set; r.val = val; return r;
    }
    private static Row cycle(String label, Supplier<String> val, Runnable prev, Runnable next) {
        Row r = new Row(); r.t = RT.CYCLE; r.label = label; r.val = val; r.prev = prev; r.next = next; return r;
    }
    private static Row toggle(String label, BooleanSupplier on, Consumer<Boolean> set) {
        Row r = new Row(); r.t = RT.TOGGLE; r.label = label; r.on = on; r.setOn = set; return r;
    }
    private static Row action(String label, String btn, Runnable run) {
        Row r = new Row(); r.t = RT.ACTION; r.label = label; r.btnText = btn; r.action = run; return r;
    }
    private static Row info(String label, String text) {
        Row r = new Row(); r.t = RT.INFO; r.label = label; r.val = () -> text; return r;
    }

    private static Row optSlider(String label, SimpleOption<Double> opt, java.util.function.DoubleFunction<String> fmt) {
        return slider(label, opt::getValue, v -> opt.setValue(v), () -> fmt.apply(opt.getValue()));
    }
    private static Row optToggle(String label, SimpleOption<Boolean> opt) {
        return toggle(label, opt::getValue, opt::setValue);
    }

    private static String pct(double v) { return Math.round(v * 100) + "%"; }

    // ---------------------------------------------------------------- build

    @Override
    protected void build() {
        o = client.options;
        buildSections();

        add(new Btn(50, 36, 73, 70, "", Btn.Kind.SECONDARY, this::done).icon(I_BACK).px(26));
        for (int i = 0; i < sections.size(); i++) {
            final int idx = i;
            Btn b = new Btn(50, 128 + i * 71, 320, 63, sections.get(i).name, Btn.Kind.NAV, () -> select(idx)).px(19);
            b.painter = (p, cx, cy, col, hole) -> navIcon(p, idx, cx, cy, col, hole);
            nav.add(add(b));
        }
        select(0);

        add(new Btn(405, 636, 285, 60, "Применить", Btn.Kind.SECONDARY, () -> o.write()).icon(I_CHECK).px(17));
        add(new Btn(711, 636, 293, 60, "Сбросить", Btn.Kind.SECONDARY, this::resetSection).icon(I_REFRESH).px(17));
        add(new Btn(1027, 636, 262, 60, "Готово", Btn.Kind.SECONDARY, this::done).icon(I_CROSS).px(17));
    }

    private void buildSections() {
        // ---------------- Graphics
        Section gfx = new Section("Графика", 0);
        gfx.rows.add(optSlider("Яркость", o.getGamma(), PerlySettingsScreen::pct));
        SimpleOption<Integer> fov = o.getFov();
        gfx.rows.add(slider("Поле зрения", () -> (fov.getValue() - 30) / 80.0,
                v -> fov.setValue((int) Math.round(30 + v * 80)), () -> fov.getValue() + "°"));
        SimpleOption<GraphicsMode> gm = o.getGraphicsMode();
        GraphicsMode[] modes = {GraphicsMode.FAST, GraphicsMode.FANCY, GraphicsMode.FABULOUS};
        gfx.rows.add(cycle("Графика", () -> gm.getValue() == GraphicsMode.FAST ? "Быстрая" : gm.getValue() == GraphicsMode.FANCY ? "Красивая" : "Потрясающая",
                () -> gm.setValue(modes[(gm.getValue().ordinal() + 2) % 3]),
                () -> gm.setValue(modes[(gm.getValue().ordinal() + 1) % 3])));
        SimpleOption<Integer> fps = o.getMaxFps();
        int[] fpsSteps = {30, 60, 75, 90, 120, 144, 165, 240, 260};
        gfx.rows.add(cycle("Частота кадров", () -> fps.getValue() >= 260 ? "Без ограничений" : fps.getValue() + " FPS",
                () -> fps.setValue(fpsSteps[(nearest(fpsSteps, fps.getValue()) + fpsSteps.length - 1) % fpsSteps.length]),
                () -> fps.setValue(fpsSteps[(nearest(fpsSteps, fps.getValue()) + 1) % fpsSteps.length])));
        gfx.rows.add(optToggle("Вертикальная синхронизация", o.getEnableVsync()));
        gfx.rows.add(toggle("Размытие в движении", () -> Config.motionBlur, v -> { Config.motionBlur = v; Config.save(); }));
        gfx.rows.add(optToggle("Тени", o.getEntityShadows()));
        SimpleOption<ParticlesMode> pm = o.getParticles();
        gfx.rows.add(toggle("Частицы", () -> pm.getValue() == ParticlesMode.ALL,
                v -> pm.setValue(v ? ParticlesMode.ALL : ParticlesMode.MINIMAL)));
        gfx.reset = () -> {
            o.getGamma().setValue(0.5);
            fov.setValue(70);
            gm.setValue(GraphicsMode.FANCY);
            fps.setValue(120);
            o.getEnableVsync().setValue(true);
            Config.motionBlur = true; Config.save();
            o.getEntityShadows().setValue(true);
            pm.setValue(ParticlesMode.ALL);
        };
        sections.add(gfx);

        // ---------------- Sound
        Section snd = new Section("Звук", 1);
        String[] names = {"Общая громкость", "Музыка", "Проигрыватели", "Погода", "Блоки", "Враждебные существа",
                "Дружелюбные существа", "Игроки", "Окружение", "Голос"};
        SoundCategory[] cats = {SoundCategory.MASTER, SoundCategory.MUSIC, SoundCategory.RECORDS, SoundCategory.WEATHER,
                SoundCategory.BLOCKS, SoundCategory.HOSTILE, SoundCategory.NEUTRAL, SoundCategory.PLAYERS,
                SoundCategory.AMBIENT, SoundCategory.VOICE};
        for (int i = 0; i < cats.length; i++) snd.rows.add(optSlider(names[i], o.getSoundVolumeOption(cats[i]), PerlySettingsScreen::pct));
        snd.reset = () -> { for (SoundCategory c : cats) o.getSoundVolumeOption(c).setValue(1.0); };
        sections.add(snd);

        // ---------------- Language
        Section lang = new Section("Язык", 2);
        lang.rows.add(info("Текущий язык", client.getLanguageManager().getLanguage()));
        lang.rows.add(action("Выбор языка", "ВЫБРАТЬ", () -> client.setScreen(new LanguageOptionsScreen(this, o, client.getLanguageManager()))));
        sections.add(lang);

        // ---------------- Controls
        Section ctl = new Section("Управление", 3);
        ctl.rows.add(action("Назначение клавиш", "ОТКРЫТЬ", () -> client.setScreen(new KeybindsScreen(this, o))));
        ctl.rows.add(optToggle("Переключать приседание", o.getSneakToggled()));
        ctl.rows.add(optToggle("Переключать бег", o.getSprintToggled()));
        ctl.rows.add(optToggle("Автопрыжок", o.getAutoJump()));
        ctl.reset = () -> {
            o.getSneakToggled().setValue(false);
            o.getSprintToggled().setValue(false);
            o.getAutoJump().setValue(false);
        };
        sections.add(ctl);

        // ---------------- Mouse & keyboard
        Section mouse = new Section("Мышь и клавиатура", 4);
        mouse.rows.add(optSlider("Чувствительность мыши", o.getMouseSensitivity(), v -> Math.round(v * 200) + "%"));
        mouse.rows.add(optToggle("Инвертировать мышь", o.getInvertYMouse()));
        mouse.rows.add(optToggle("Прямой ввод мыши", o.getRawMouseInput()));
        mouse.rows.add(optToggle("Дискретная прокрутка", o.getDiscreteMouseScroll()));
        mouse.reset = () -> {
            o.getMouseSensitivity().setValue(0.5);
            o.getInvertYMouse().setValue(false);
            o.getRawMouseInput().setValue(true);
            o.getDiscreteMouseScroll().setValue(false);
        };
        sections.add(mouse);

        // ---------------- Resource packs
        Section packs = new Section("Ресурспаки", 5);
        packs.rows.add(action("Ресурспаки", "ОТКРЫТЬ", this::openPacks));
        sections.add(packs);

        // ---------------- Accessibility
        Section acc = new Section("Специальные возможности", 6);
        acc.rows.add(optToggle("Субтитры", o.getShowSubtitles()));
        acc.rows.add(optToggle("Высокая контрастность", o.getHighContrast()));
        acc.rows.add(optToggle("Покачивание камеры", o.getBobView()));
        acc.rows.add(optSlider("Эффекты искажения", o.getDistortionEffectScale(), PerlySettingsScreen::pct));
        acc.rows.add(optSlider("Эффекты поля зрения", o.getFovEffectScale(), PerlySettingsScreen::pct));
        acc.reset = () -> {
            o.getShowSubtitles().setValue(false);
            o.getHighContrast().setValue(false);
            o.getBobView().setValue(true);
            o.getDistortionEffectScale().setValue(1.0);
            o.getFovEffectScale().setValue(1.0);
        };
        sections.add(acc);

        // ---------------- About
        Section about = new Section("О моде", 7);
        about.rows.add(info("Мод", "Perly GUI " + PerlyGuiClient.version()));
        about.rows.add(info("Minecraft", net.minecraft.SharedConstants.getGameVersion().getName()));
        about.rows.add(info("Загрузчик", "Fabric"));
        sections.add(about);
    }

    private static int nearest(int[] steps, int v) {
        int best = 0;
        for (int i = 0; i < steps.length; i++) if (Math.abs(steps[i] - v) < Math.abs(steps[best] - v)) best = i;
        return best;
    }

    private void openPacks() {
        ResourcePackManager mgr = client.getResourcePackManager();
        client.setScreen(new PackScreen(mgr, this::applyPacks, client.getResourcePackDir(), Text.translatable("resourcePack.title")));
    }

    /** Same bookkeeping vanilla's OptionsScreen does after the pack screen closes. */
    private void applyPacks(ResourcePackManager manager) {
        List<String> before = new ArrayList<>(o.resourcePacks);
        o.resourcePacks.clear();
        o.incompatibleResourcePacks.clear();
        for (ResourcePackProfile p : manager.getEnabledProfiles()) {
            if (!p.isPinned()) {
                o.resourcePacks.add(p.getId());
                if (!p.getCompatibility().isCompatible()) o.incompatibleResourcePacks.add(p.getId());
            }
        }
        o.write();
        if (!before.equals(o.resourcePacks)) client.reloadResources();
        client.setScreen(this);
    }

    private void select(int i) {
        active = i;
        scroll = curScroll = 0;
        dragging = null;
        for (int k = 0; k < nav.size(); k++) nav.get(k).selected = k == i;
    }

    private void resetSection() {
        Section s = sections.get(active);
        if (s.reset != null) { s.reset.run(); o.write(); }
    }

    private void done() {
        o.write();
        Config.save();
        client.setScreen(parent != null ? parent : (client.world != null ? new PerlyPauseScreen() : new PerlyMainMenuScreen()));
    }

    @Override
    public void close() { done(); }

    // ---------------------------------------------------------------- drawing

    private float maxScroll() {
        return Math.max(0f, sections.get(active).rows.size() * ROW_PITCH - (ROWS_BOT - ROWS_TOP));
    }

    @Override
    protected void tick(float dt) {
        curScroll += (scroll - curScroll) * Math.min(1f, dt * 14f);
    }

    @Override
    protected void draw() {
        Section sec = sections.get(active);
        textM("Настройки", 149, 71, 29, TEXT, false);

        rrectB(PX, PY, PW, PH, 18, 0xFF141416, BORDER, 1);
        float cy0 = ROWS_TOP - curScroll;
        for (int i = 0; i < sec.rows.size(); i++) {
            float y = cy0 + i * ROW_PITCH;
            // only rows that fit completely inside the list window are drawn (no partial clipping)
            if (y < ROWS_TOP - 8 || y + ROW_H > ROWS_BOT + 6) continue;
            drawRow(sec.rows.get(i), y);
        }
        navIcon(this, active, PX + 44, 141, 0xFFE0E0E4, 0xFF141416);
        textM(sec.name, PX + 86, 141, 25, TEXT, false);

        float max = maxScroll();
        if (max > 0) {
            float view = ROWS_BOT - ROWS_TOP, th = Math.max(28, view * view / (view + max));
            float ty = ROWS_TOP + (view - th) * (curScroll / max);
            rrect(PX + PW - 9, ty, 3, th, 2, 0xFF55361A);
        }
    }

    private void drawRow(Row r, float y) {
        boolean hov = over(ROW_X, Math.max(y, ROWS_TOP), ROW_W, ROW_H) && my >= ROWS_TOP && my <= ROWS_BOT;
        rrectB(ROW_X, y, ROW_W, ROW_H, 12, hov ? 0xFF222227 : 0xFF1D1D21, 0xFF2A2A2F, 1);
        float cy = y + ROW_H / 2f, right = ROW_X + ROW_W - 22;
        textM(r.label, ROW_X + 24, cy, 16, TEXT, false);
        float cx0 = ROW_X + 400;
        switch (r.t) {
            case SLIDER -> {
                float x0 = cx0 + 30, x1 = ROW_X + ROW_W - 120;
                float v = (float) Math.max(0, Math.min(1, r.get.getAsDouble()));
                rrect(x0, cy - 4, x1 - x0, 8, 4, 0xFF2E2E33);
                rrect(x0, cy - 4, Math.max(8, (x1 - x0) * v), 8, 4, ORANGE_L, ORANGE_D);
                circle(x0 + (x1 - x0) * v, cy, 11, alpha(ORANGE, 0.3f));
                circle(x0 + (x1 - x0) * v, cy, 8, ORANGE_L);
                textR(r.val.get(), right, cy, 16, TEXT, false);
            }
            case CYCLE -> {
                float bx = cx0 + 30, bw = right - bx;
                rrectB(bx, y + 6, bw, ROW_H - 12, 9, 0xFF18181B, 0xFF2A2A2F, 1);
                textC("‹", bx + 22, cy, 20, over(bx, y + 6, 44, ROW_H - 12) ? ORANGE_L : 0xFFB8B8C0, true);
                textC("›", bx + bw - 22, cy, 20, over(bx + bw - 44, y + 6, 44, ROW_H - 12) ? ORANGE_L : 0xFFB8B8C0, true);
                textC(r.val.get(), bx + bw / 2f, cy, 16, TEXT, false);
            }
            case TOGGLE -> {
                boolean on = r.on.getAsBoolean();
                if (r.knob < 0) r.knob = on ? 1f : 0f;
                r.knob += ((on ? 1f : 0f) - r.knob) * Math.min(1f, dt * 18f);
                float tx = right - 56, ty = cy - 14;
                rrect(tx, ty, 56, 28, 14, lerp(0xFF34343A, ORANGE, r.knob));
                circle(tx + 14 + 28 * r.knob, cy, 10.5f, 0xFFFFFFFF);
            }
            case ACTION -> {
                float bw = 170, bx = right - bw;
                boolean h = over(bx, y + 6, bw, ROW_H - 12);
                rrectB(bx, y + 6, bw, ROW_H - 12, 9, h ? 0xFF2A2A30 : 0xFF1E1E22, h ? ORANGE : 0xFF303036, 1);
                textC(r.btnText, bx + bw / 2f, cy, 13, TEXT, true);
            }
            case INFO -> textR(r.val.get(), right, cy, 16, MUTED, false);
        }
    }

    private static void navIcon(PerlyScreen p, int i, float cx, float cy, int c, int hole) {
        switch (i) {
            case 0 -> { // monitor
                p.rrect(cx - 13, cy - 11, 26, 18, 3, c);
                p.rrect(cx - 11, cy - 9, 22, 14, 2, hole);
                p.fill(cx - 1.5f, cy + 7, 3, 4, c);
                p.fill(cx - 7, cy + 11, 14, 2, c);
            }
            case 1 -> { // speaker
                p.fill(cx - 12, cy - 5, 7, 10, c);
                for (int k = 0; k < 9; k++) p.fill(cx - 5 + k, cy - 5 - k * 0.9f, 1, 10 + k * 1.8f, c);
                p.rrect(cx + 7, cy - 6, 3, 12, 1, c);
            }
            case 2 -> { // globe
                p.circle(cx, cy, 13, c);
                p.circle(cx, cy, 11, hole);
                p.fill(cx - 11, cy - 1, 22, 2, c);
                p.fill(cx - 1, cy - 11, 2, 22, c);
                p.rrect(cx - 6, cy - 12, 12, 24, 6, c);
                p.rrect(cx - 4.5f, cy - 12, 9, 24, 4.5f, hole);
                p.fill(cx - 11, cy - 1, 22, 2, c);
                p.fill(cx - 1, cy - 11, 2, 22, c);
            }
            case 3 -> { // gamepad
                p.rrect(cx - 14, cy - 8, 28, 17, 8, c);
                p.fill(cx - 9, cy - 1, 7, 2, hole);
                p.fill(cx - 6.5f, cy - 3.5f, 2, 7, hole);
                p.circle(cx + 6, cy - 2, 1.8f, hole);
                p.circle(cx + 9, cy + 2, 1.8f, hole);
            }
            case 4 -> { // mouse
                p.rrect(cx - 9, cy - 13, 18, 26, 9, c);
                p.rrect(cx - 7, cy - 11, 14, 22, 7, hole);
                p.fill(cx - 1, cy - 10, 2, 9, c);
            }
            case 5 -> { // cube
                p.rrect(cx - 11, cy - 11, 22, 22, 3, c);
                p.rrect(cx - 9, cy - 9, 18, 18, 2, hole);
                p.rrect(cx - 4, cy - 4, 14, 14, 2, c);
                p.rrect(cx - 2.5f, cy - 2.5f, 11, 11, 1, hole);
            }
            case 6 -> { // person
                p.circle(cx, cy - 8, 4, c);
                p.fill(cx - 1.5f, cy - 4, 3, 11, c);
                p.fill(cx - 10, cy - 2, 20, 2.5f, c);
                for (int k = 0; k < 9; k++) {
                    p.fill(cx - 1.5f - k * 0.5f, cy + 7 + k, 2.5f, 1, c);
                    p.fill(cx - 1 + k * 0.5f, cy + 7 + k, 2.5f, 1, c);
                }
            }
            default -> { // info
                p.circle(cx, cy, 13, c);
                p.circle(cx, cy, 11, hole);
                p.circle(cx, cy - 6, 1.8f, c);
                p.fill(cx - 1.2f, cy - 2, 2.4f, 9, c);
            }
        }
    }

    // ---------------------------------------------------------------- input

    private float trackX0() { return ROW_X + 430; }
    private float trackX1() { return ROW_X + ROW_W - 120; }

    private int rowAt(double x, double y) {
        if (y < ROWS_TOP || y > ROWS_BOT || x < ROW_X || x > ROW_X + ROW_W) return -1;
        float rel = (float) y - (ROWS_TOP - curScroll);
        int i = (int) Math.floor(rel / ROW_PITCH);
        if (i < 0 || i >= sections.get(active).rows.size()) return -1;
        if (rel - i * ROW_PITCH > ROW_H) return -1;
        float top = ROWS_TOP - curScroll + i * ROW_PITCH;
        return (top < ROWS_TOP - 8 || top + ROW_H > ROWS_BOT + 6) ? -1 : i;
    }

    private void setSlider(Row r, double x) {
        double v = (x - trackX0()) / (trackX1() - trackX0());
        r.set.accept(Math.max(0, Math.min(1, v)));
    }

    @Override
    protected boolean onClick(double x, double y, int button) {
        if (button != 0) return false;
        int i = rowAt(x, y);
        if (i < 0) return false;
        Row r = sections.get(active).rows.get(i);
        float rowY = ROWS_TOP - curScroll + i * ROW_PITCH, right = ROW_X + ROW_W - 22;
        switch (r.t) {
            case SLIDER -> { if (x >= trackX0() - 12 && x <= trackX1() + 12) { dragging = r; setSlider(r, x); click(); return true; } }
            case CYCLE -> {
                float bx = ROW_X + 430, bw = right - bx;
                if (x >= bx && x <= bx + bw) {
                    click();
                    if (x < bx + bw / 3) r.prev.run(); else r.next.run();
                    return true;
                }
            }
            case TOGGLE -> { if (x >= right - 70) { click(); r.setOn.accept(!r.on.getAsBoolean()); return true; } }
            case ACTION -> { if (x >= right - 170 && y >= rowY + 6 && y <= rowY + ROW_H - 6) { click(); r.action.run(); return true; } }
            default -> {}
        }
        return false;
    }

    @Override
    protected boolean onDrag(double x, double y) {
        if (dragging == null) return false;
        setSlider(dragging, x);
        return true;
    }

    @Override
    protected boolean onRelease(double x, double y, int button) {
        if (dragging != null) { dragging = null; o.write(); return true; }
        return false;
    }

    @Override
    protected boolean onScroll(double x, double y, double amount) {
        if (x >= PX && x <= PX + PW) {
            scroll = (float) Math.max(0, Math.min(maxScroll(), scroll - amount * 50));
            return true;
        }
        return false;
    }
}
