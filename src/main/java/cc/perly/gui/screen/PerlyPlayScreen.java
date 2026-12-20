package cc.perly.gui.screen;

import cc.perly.gui.PerlyGuiClient;
import cc.perly.gui.ui.Btn;
import cc.perly.gui.ui.Field;
import cc.perly.gui.ui.PerlyScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.client.gui.screen.world.CreateWorldScreen;
import net.minecraft.client.network.MultiplayerServerListPinger;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.client.option.ServerList;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.world.level.storage.LevelStorage;
import net.minecraft.world.level.storage.LevelStorageException;
import net.minecraft.world.level.storage.LevelSummary;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Stream;

/**
 * Unified Play screen: saved multiplayer servers (left) and real singleplayer worlds (right).
 * Layout follows the supplied reference image (design space 1344x756).
 */
public class PerlyPlayScreen extends PerlyScreen {
    // ---- geometry taken from the reference
    private static final float FX = 112, FY = 56, FW = 1120, FH = 644;
    private static final float LX = 132, RX = 683, PY = 142, PW = 530, PH = 481;
    private static final float LIST_TOP = 206, LIST_BOT = 568, CARD_H = 96, PITCH = 108;

    private static class ServerRow {
        final ServerInfo info;
        long pingStart;
        volatile boolean failed;
        Identifier icon;
        String iconB64;
        ServerRow(ServerInfo i) { info = i; }
        boolean online() { return info.ping >= 0; }
    }

    private static class WorldRow {
        final LevelSummary sum;
        String size = "…";
        Identifier icon;
        boolean iconTried;
        WorldRow(LevelSummary s) { sum = s; }
    }

    private ServerList serverList;
    private final List<ServerRow> servers = new ArrayList<>();
    private final List<WorldRow> worlds = new ArrayList<>();
    /** Server address resolution can block, so pings are started off the render thread (as vanilla does). */
    private static final ExecutorService PING_POOL = Executors.newFixedThreadPool(4, r -> {
        Thread t = new Thread(r, "perly-server-ping");
        t.setDaemon(true);
        return t;
    });

    private volatile MultiplayerServerListPinger pinger = new MultiplayerServerListPinger();
    private volatile boolean stopped;
    private boolean reopened;
    private ServerRow selServer;
    private WorldRow selWorld;
    private boolean worldsLoading = true;
    private String worldError;
    private Field searchServers, searchWorlds;
    private Btn connect, editServer, delServer, playWorld, editWorld, delWorld;
    private float scrollL, scrollR, curL, curR;
    private long lastClickAt;
    private Object lastClicked;
    private int iconCounter;
    private final List<Identifier> textures = new ArrayList<>();

    public PerlyPlayScreen(Screen parent) {
        super(Text.literal("Играть"), parent);
    }

    // ---------------------------------------------------------------- build

    @Override
    protected void build() {
        add(new Btn(131, 77, 83, 26, "НАЗАД", Btn.Kind.GHOST, this::close).icon(I_BACK).px(11));
        add(new Btn(131, 659, 193, 26, "НАЗАД В ГЛАВНОЕ МЕНЮ", Btn.Kind.GHOST, () -> client.setScreen(new PerlyMainMenuScreen())).icon(I_BACK).px(11));

        searchServers = add(new Field(444, 157, 199, 27, "Поиск серверов…"));
        searchWorlds = add(new Field(996, 157, 199, 27, "Поиск миров…"));

        float x = 148, y = 582, h = 27;
        connect = add(new Btn(x, y, 132, h, "ПОДКЛЮЧИТЬСЯ", Btn.Kind.PRIMARY, this::connectSelected).icon(I_PLAY).px(11));
        x += 132 + 6;
        add(new Btn(x, y, 98, h, "ДОБАВИТЬ", Btn.Kind.SECONDARY, this::addServer).icon(I_PLUS).px(11));
        x += 98 + 6;
        editServer = add(new Btn(x, y, 70, h, "Изменить", Btn.Kind.GHOST, this::editSelectedServer).px(11));
        x += 70 + 6;
        delServer = add(new Btn(x, y, 66, h, "Удалить", Btn.Kind.GHOST, this::deleteSelectedServer).px(11));
        x += 66 + 6;
        add(new Btn(x, y, 80, h, "Обновить", Btn.Kind.GHOST, this::refreshServers).px(11));

        playWorld = add(new Btn(700, y, 133, h, "ИГРАТЬ В МИРЕ", Btn.Kind.PRIMARY, this::playSelectedWorld).icon(I_PLAY).px(11));
        add(new Btn(845, y, 127, h, "СОЗДАТЬ МИР", Btn.Kind.SECONDARY, this::createWorld).icon(I_PLUS).px(11));
        editWorld = add(new Btn(1016, y, 89, h, "Изменить", Btn.Kind.GHOST, this::renameSelectedWorld).px(11));
        delWorld = add(new Btn(1114, y, 81, h, "Удалить", Btn.Kind.GHOST, this::deleteSelectedWorld).px(11));

        loadServers();
        loadWorlds();
    }

    @Override
    public void removed() {
        stopped = true;
        pinger.cancel();
        for (Identifier id : textures) client.getTextureManager().destroyTexture(id);
        textures.clear();
        // removed() also runs when a dialog is opened on top of this screen: forget the destroyed textures
        // so that they are recreated lazily when the screen is shown again.
        for (ServerRow r : servers) { r.icon = null; r.iconB64 = null; }
        for (WorldRow r : worlds) { r.icon = null; r.iconTried = false; }
        reopened = true;
    }

    @Override
    protected void init() {
        super.init();
        if (reopened) {
            reopened = false;
            stopped = false;
            pingAll();
        }
    }

    // ---------------------------------------------------------------- servers

    private void loadServers() {
        serverList = new ServerList(client);
        serverList.loadFile();
        servers.clear();
        for (int i = 0; i < serverList.size(); i++) servers.add(new ServerRow(serverList.get(i)));
        selServer = null;
        pingAll();
    }

    private void pingAll() {
        pinger.cancel();
        final MultiplayerServerListPinger current = new MultiplayerServerListPinger();
        pinger = current;
        for (ServerRow r : servers) {
            r.failed = false;
            r.pingStart = System.currentTimeMillis();
            PING_POOL.execute(() -> {
                if (stopped || current != pinger) return;
                try {
                    current.add(r.info, () -> {}, () -> {});
                } catch (Exception e) {
                    r.failed = true;
                }
            });
        }
    }

    private void refreshServers() {
        loadServers();
    }

    private void saveServers() {
        serverList.saveFile();
    }

    private void addServer() {
        client.setScreen(new PerlyServerEditScreen(this, false, "", "", (name, addr) -> {
            ServerInfo info = new ServerInfo(name, addr, ServerInfo.ServerType.OTHER);
            serverList.add(info, false);
            saveServers();
            loadServers();
            for (ServerRow r : servers) if (r.info == info || r.info.address.equals(addr)) selServer = r;
        }));
    }

    private void editSelectedServer() {
        if (selServer == null) return;
        ServerInfo info = selServer.info;
        client.setScreen(new PerlyServerEditScreen(this, true, info.name, info.address, (name, addr) -> {
            info.name = name;
            info.address = addr;
            saveServers();
            loadServers();
        }));
    }

    private void deleteSelectedServer() {
        if (selServer == null) return;
        ServerInfo info = selServer.info;
        client.setScreen(new PerlyConfirmScreen(this, "Удалить сервер?",
                "«" + info.name + "» будет удалён из списка серверов. Это действие нельзя отменить.",
                "УДАЛИТЬ", true, () -> {
            serverList.remove(info);
            saveServers();
            loadServers();
        }));
    }

    private void connectSelected() {
        if (selServer == null) return;
        ServerInfo info = selServer.info;
        ConnectScreen.connect(this, client, ServerAddress.parse(info.address), info, false, null);
    }

    // ---------------------------------------------------------------- worlds

    private void loadWorlds() {
        worldsLoading = true;
        worldError = null;
        try {
            LevelStorage storage = client.getLevelStorage();
            storage.loadSummaries(storage.getLevelList()).thenAcceptAsync(list -> {
                worlds.clear();
                for (LevelSummary sum : list) worlds.add(new WorldRow(sum));
                worlds.sort((a, b) -> Long.compare(b.sum.getLastPlayed(), a.sum.getLastPlayed()));
                worldsLoading = false;
                selWorld = null;
                computeSizes();
            }, client).exceptionally(e -> {
                client.execute(() -> { worldsLoading = false; worldError = "Не удалось прочитать миры"; });
                PerlyGuiClient.LOG.warn("World list failed", e);
                return null;
            });
        } catch (LevelStorageException e) {
            worldsLoading = false;
            worldError = "Не удалось прочитать миры";
            PerlyGuiClient.LOG.warn("World list failed", e);
        }
    }

    private void computeSizes() {
        Path saves = client.getLevelStorage().getSavesDirectory();
        List<WorldRow> snapshot = new ArrayList<>(worlds);
        Thread t = new Thread(() -> {
            for (WorldRow r : snapshot) {
                long bytes = 0;
                try (Stream<Path> st = Files.walk(saves.resolve(r.sum.getName()))) {
                    bytes = st.filter(Files::isRegularFile).mapToLong(p -> {
                        try { return Files.size(p); } catch (IOException e) { return 0; }
                    }).sum();
                } catch (IOException ignored) {}
                String txt = bytes >= 1024L * 1024 * 1024
                        ? String.format(Locale.ROOT, "%.1f GB", bytes / 1073741824.0)
                        : Math.max(1, bytes / (1024 * 1024)) + " MB";
                client.execute(() -> r.size = txt);
            }
        }, "perly-world-size");
        t.setDaemon(true);
        t.start();
    }

    private void playSelectedWorld() {
        if (selWorld == null || !selWorld.sum.isSelectable()) return;
        client.createIntegratedServerLoader().start(selWorld.sum.getName(), () -> client.setScreen(this));
    }

    private void createWorld() {
        CreateWorldScreen.show(client, this);
    }

    private void renameSelectedWorld() {
        if (selWorld == null) return;
        String id = selWorld.sum.getName();
        client.setScreen(new PerlyWorldRenameScreen(this, selWorld.sum.getDisplayName(), newName -> {
            try (LevelStorage.Session session = client.getLevelStorage().createSession(id)) {
                session.save(newName);
            } catch (IOException | net.minecraft.util.path.SymlinkValidationException e) {
                PerlyGuiClient.LOG.warn("Rename failed", e);
            }
            loadWorlds();
        }));
    }

    private void deleteSelectedWorld() {
        if (selWorld == null) return;
        String id = selWorld.sum.getName();
        client.setScreen(new PerlyConfirmScreen(this, "Удалить мир?",
                "«" + selWorld.sum.getDisplayName() + "» будет удалён навсегда вместе со всеми постройками. Это действие нельзя отменить.",
                "УДАЛИТЬ НАВСЕГДА", true, () -> {
            try (LevelStorage.Session session = client.getLevelStorage().createSession(id)) {
                session.deleteSessionLock();
            } catch (IOException | net.minecraft.util.path.SymlinkValidationException e) {
                PerlyGuiClient.LOG.warn("Delete failed", e);
            }
            loadWorlds();
        }));
    }

    // ---------------------------------------------------------------- filtering / helpers

    private List<ServerRow> shownServers() {
        String q = searchServers.text.trim().toLowerCase(Locale.ROOT);
        if (q.isEmpty()) return servers;
        List<ServerRow> out = new ArrayList<>();
        for (ServerRow r : servers) {
            if (r.info.name.toLowerCase(Locale.ROOT).contains(q) || r.info.address.toLowerCase(Locale.ROOT).contains(q)) out.add(r);
        }
        return out;
    }

    private List<WorldRow> shownWorlds() {
        String q = searchWorlds.text.trim().toLowerCase(Locale.ROOT);
        if (q.isEmpty()) return worlds;
        List<WorldRow> out = new ArrayList<>();
        for (WorldRow r : worlds) {
            if (r.sum.getDisplayName().toLowerCase(Locale.ROOT).contains(q) || r.sum.getName().toLowerCase(Locale.ROOT).contains(q)) out.add(r);
        }
        return out;
    }

    private Identifier makeTexture(NativeImage img) {
        Identifier id = Identifier.of("perly", "dyn/" + (iconCounter++));
        client.getTextureManager().registerTexture(id, new NativeImageBackedTexture(img));
        textures.add(id);
        return id;
    }

    private void ensureServerIcon(ServerRow r) {
        byte[] fav = r.info.getFavicon();
        if (fav == null) return;
        String key = Base64.getEncoder().encodeToString(fav);
        if (key.equals(r.iconB64)) return;
        r.iconB64 = key;
        try {
            r.icon = makeTexture(NativeImage.read(fav));
        } catch (IOException e) {
            r.icon = null;
        }
    }

    private void ensureWorldIcon(WorldRow r) {
        if (r.iconTried) return;
        r.iconTried = true;
        Path p = r.sum.getIconPath();
        if (p == null || !Files.isRegularFile(p)) return;
        try (InputStream in = Files.newInputStream(p)) {
            NativeImage img = NativeImage.read(in);
            if (img.getWidth() == 64 && img.getHeight() == 64) r.icon = makeTexture(img);
            else img.close();
        } catch (IOException ignored) {}
    }

    private static String gameMode(LevelSummary s) {
        if (s.isHardcore()) return "Хардкор";
        return switch (s.getGameMode()) {
            case SURVIVAL -> "Выживание";
            case CREATIVE -> "Творчество";
            case ADVENTURE -> "Приключение";
            case SPECTATOR -> "Наблюдатель";
        };
    }

    private static String playedAgo(long ms) {
        if (ms <= 0) return "Не играли";
        LocalDateTime dt = LocalDateTime.ofInstant(Instant.ofEpochMilli(ms), ZoneId.systemDefault());
        long days = java.time.temporal.ChronoUnit.DAYS.between(dt.toLocalDate(), LocalDate.now());
        String time = dt.format(DateTimeFormatter.ofPattern("HH:mm"));
        if (days <= 0) return "Сегодня, " + time;
        if (days == 1) return "Вчера, " + time;
        if (days < 7) {
            long m10 = days % 10;
            return days + (m10 >= 2 && m10 <= 4 ? " дня назад" : " дней назад");
        }
        return dt.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"));
    }

    // ---------------------------------------------------------------- draw

    @Override
    protected void tick(float dt) {
        pinger.tick();
        curL += (scrollL - curL) * Math.min(1f, dt * 14f);
        curR += (scrollR - curR) * Math.min(1f, dt * 14f);
        long now = System.currentTimeMillis();
        for (ServerRow r : servers) {
            if (!r.online() && !r.failed && now - r.pingStart > 7000) r.failed = true;
        }
    }

    private float maxScroll(int n) { return Math.max(0f, n * PITCH - (LIST_BOT - LIST_TOP - 6)); }

    @Override
    protected void draw() {
        List<ServerRow> sv = shownServers();
        List<WorldRow> wd = shownWorlds();
        scrollL = Math.max(0, Math.min(scrollL, maxScroll(sv.size())));
        scrollR = Math.max(0, Math.min(scrollR, maxScroll(wd.size())));
        if (selServer != null && !servers.contains(selServer)) selServer = null;

        // frame + panels
        rrectB(FX, FY, FW, FH, 24, FRAME, BORDER, 1);
        rrectB(LX, PY, PW, PH, 16, PANEL, BORDER, 1);
        rrectB(RX, PY, PW, PH, 16, PANEL, BORDER, 1);

        // lists (scrolled cards may overflow; everything outside the list window is painted over below)
        drawServerList(sv);
        drawWorldList(wd);

        for (float px : new float[]{LX, RX}) {
            // cards that overflow above/below the panel land on the frame: cover them with the frame colour
            fill(px - 1, 104, PW + 2, PY - 104, FRAME);
            fill(px - 1, PY + PH, PW + 2, 52, FRAME);
        }
        // frame header / footer content (drawn after the covers)
        textC("ИГРАТЬ", DW / 2f, 81, 22, TEXT, true);
        textC("ВЫБОР РЕЖИМА ИГРЫ", DW / 2f, 103, 10.5f, MUTED, false);
        fill(FX + 1, 124, FW - 2, 1, 0xFF232327);
        fill(FX + 1, 645, FW - 2, 1, 0xFF232327);
        textR("Perly GUI v" + PerlyGuiClient.version(), FX + FW - 20, 672, 12, MUTED, false);
        // panel frames again (the covers touched their outer border)
        for (float px : new float[]{LX, RX}) {
            rrect(px, PY, PW, 16, 16, BORDER);
            rrect(px, PY + PH - 16, PW, 16, 16, BORDER);
        }
        for (float px : new float[]{LX, RX}) {
            rrect(px + 1, PY + 1, PW - 2, 56, 15, PANEL);
            fill(px + 1, PY + 20, PW - 2, 37, PANEL);
            fill(px + 1, 198, PW - 2, 1, 0xFF26262A);
            fill(px + 1, 199, PW - 2, 7, PANEL);
            fill(px + 1, LIST_BOT, PW - 2, 1, 0xFF26262A);
            fill(px + 1, LIST_BOT + 1, PW - 2, PY + PH - LIST_BOT - 16, PANEL);
            rrect(px + 1, PY + PH - 40, PW - 2, 39, 15, PANEL);
        }
        // header content
        textM("СЕТЕВАЯ ИГРА", 148, 171, 18, TEXT, true);
        int onl = 0;
        for (ServerRow r : servers) if (r.online()) onl++;
        badge("Онлайн: " + onl, 148 + tw("СЕТЕВАЯ ИГРА", 18, true) + 14, 171);
        textM("ОДИНОЧНАЯ ИГРА", 700, 171, 18, TEXT, true);
        badge("Миров: " + worlds.size(), 700 + tw("ОДИНОЧНАЯ ИГРА", 18, true) + 14, 171);

        // button states
        connect.enabled = selServer != null;
        editServer.enabled = selServer != null;
        delServer.enabled = selServer != null;
        playWorld.enabled = selWorld != null && selWorld.sum.isSelectable();
        editWorld.enabled = selWorld != null;
        delWorld.enabled = selWorld != null;
    }

    private void badge(String t, float x, float cy) {
        float w = tw(t, 11, false) + 20;
        rrect(x, cy - 11, w, 22, 8, 0xFF26262B);
        textM(t, x + 10, cy, 11, 0xFFB4B4BC, false);
    }

    private void drawServerList(List<ServerRow> list) {
        float x = 148, w = 496;
        if (list.isEmpty()) {
            textC(servers.isEmpty() ? "Список серверов пуст" : "Ничего не найдено", LX + PW / 2f, 360, 15, TEXT, true);
            if (servers.isEmpty()) textC("Нажмите «Добавить», чтобы сохранить сервер", LX + PW / 2f, 386, 12, MUTED, false);
            return;
        }
        for (int i = 0; i < list.size(); i++) {
            float y = 216 + i * PITCH - curL;
            if (y + CARD_H < LIST_TOP - 10 || y > LIST_BOT + 10) continue;
            ServerRow r = list.get(i);
            boolean sel = r == selServer;
            boolean hov = over(x, Math.max(y, LIST_TOP), w, CARD_H) && my > LIST_TOP && my < LIST_BOT && mx < LX + PW;
            rrectB(x, y, w, CARD_H, 12, sel ? CARD_SEL : (hov ? 0xFF25252A : CARD), sel ? ORANGE : BORDER, sel ? 2 : 1);
            ensureServerIcon(r);
            if (r.icon != null) image(r.icon, x + 15, y + 16, 44, 44, 64, 64);
            else {
                rrect(x + 15, y + 16, 44, 44, 10, 0xFF2D2D33);
                textC(r.info.name.isEmpty() ? "?" : r.info.name.substring(0, 1).toUpperCase(), x + 37, y + 38, 20, ORANGE_L, true);
            }
            float tx = x + 72;
            textM(fit(r.info.name, 17, true, 230), tx, y + 24, 17, TEXT, true);
            textM(fit(r.info.address, 13, false, 230), tx, y + 47, 13, MUTED, false);
            String motd = firstLine(r.info.label.getString());
            if (!motd.isEmpty()) textM(fit(motd, 12.5f, false, 320), tx, y + 74, 12.5f, 0xFFD4D4D8, false);

            float right = x + w - 16;
            if (r.online()) {
                textR("Онлайн", right, y + 24, 13, GREEN, false);
                circle(right - tw("Онлайн", 13, false) - 10, y + 24, 3.5f, GREEN);
                textR(r.info.playerCountLabel.getString(), right - 74, y + 47, 12.5f, 0xFFB4B4BC, false);
                pingBars(right, y + 47, r.info.ping);
                String ver = r.info.version.getString();
                if (!ver.isEmpty()) {
                    float vw = tw(fit(ver, 11, false, 120), 11, false) + 16;
                    rrect(right - vw, y + 64, vw, 20, 7, 0xFF2A2A2F);
                    textC(fit(ver, 11, false, 120), right - vw / 2f, y + 74, 11, 0xFFB4B4BC, false);
                }
            } else if (r.failed) {
                textR("Недоступен", right, y + 24, 13, RED, false);
                circle(right - tw("Недоступен", 13, false) - 10, y + 24, 3.5f, RED);
            } else {
                textR("Проверка…", right, y + 24, 13, MUTED, false);
                circle(right - tw("Проверка…", 13, false) - 10, y + 24, 3.5f, MUTED);
            }
        }
        scrollbar(LX + PW - 10, curL, maxScroll(list.size()));
    }

    private void pingBars(float right, float cy, long ping) {
        int lit = ping < 60 ? 4 : ping < 120 ? 3 : ping < 250 ? 2 : 1;
        int col = ping < 120 ? GREEN : ping < 250 ? ORANGE : RED;
        String t = ping + " ms";
        float tw = tw(t, 12.5f, false);
        textR(t, right, cy, 12.5f, 0xFFB4B4BC, false);
        float bx = right - tw - 24;
        for (int i = 0; i < 4; i++) fill(bx + i * 5, cy + 6 - (3 + i * 3), 3, 3 + i * 3, i < lit ? col : 0xFF3A3A40);
    }

    private static String firstLine(String s) {
        int n = s.indexOf('\n');
        return (n >= 0 ? s.substring(0, n) : s).trim();
    }

    private void drawWorldList(List<WorldRow> list) {
        float x = 700, w = 495;
        if (worldsLoading || list.isEmpty()) {
            String msg = worldsLoading ? "Загрузка миров…" : worldError != null ? worldError : worlds.isEmpty() ? "Миров пока нет" : "Ничего не найдено";
            textC(msg, RX + PW / 2f, 360, 15, TEXT, true);
            if (!worldsLoading && worlds.isEmpty() && worldError == null)
                textC("Нажмите «Создать мир», чтобы начать", RX + PW / 2f, 386, 12, MUTED, false);
            return;
        }
        for (int i = 0; i < list.size(); i++) {
            float y = 216 + i * PITCH - curR;
            if (y + CARD_H < LIST_TOP - 10 || y > LIST_BOT + 10) continue;
            WorldRow r = list.get(i);
            boolean sel = r == selWorld;
            boolean hov = over(x, Math.max(y, LIST_TOP), w, CARD_H) && my > LIST_TOP && my < LIST_BOT && mx > RX;
            rrectB(x, y, w, CARD_H, 12, sel ? CARD_SEL : (hov ? 0xFF25252A : CARD), sel ? ORANGE : BORDER, sel ? 2 : 1);
            // thumbnail frame 130x76
            float ix = x + 12, iy = y + 10;
            rrect(ix, iy, 130, 76, 8, 0xFF16161A, 0xFF2A2018);
            ensureWorldIcon(r);
            if (r.icon != null) image(r.icon, ix + 27, iy, 76, 76, 64, 64);
            else textC(r.sum.getDisplayName().isEmpty() ? "?" : r.sum.getDisplayName().substring(0, 1).toUpperCase(), ix + 65, iy + 38, 28, 0xFF5A4A3A, true);

            float tx = x + 156;
            textM(fit(r.sum.getDisplayName(), 17, true, 320), tx, y + 28, 17, !r.sum.isSelectable() ? MUTED : TEXT, true);
            String ver = r.sum.getVersion().getString();
            String l2 = gameMode(r.sum) + "  •  " + (ver.isEmpty() ? "?" : "Версия " + ver);
            textM(fit(l2, 13, false, 320), tx, y + 50, 13, MUTED, false);
            String l3 = !r.sum.isSelectable() ? "Недоступен (заблокирован или несовместим)"
                    : "Играл: " + playedAgo(r.sum.getLastPlayed()) + "  •  " + r.size;
            textM(fit(l3, 13, false, 320), tx, y + 72, 13, !r.sum.isSelectable() ? RED : MUTED, false);
        }
        scrollbar(RX + PW - 10, curR, maxScroll(list.size()));
    }

    private void scrollbar(float x, float cur, float max) {
        if (max <= 0) return;
        float view = LIST_BOT - LIST_TOP - 10;
        float total = view + max;
        float th = Math.max(30, view * view / total);
        float ty = LIST_TOP + 5 + (view - th) * (cur / max);
        rrect(x, ty, 3, th, 2, 0xFF55361A);
    }

    // ---------------------------------------------------------------- input

    private boolean inList(double x, double y, float px) {
        return y >= LIST_TOP && y <= LIST_BOT && x >= px && x <= px + PW;
    }

    @Override
    protected boolean onClick(double x, double y, int button) {
        if (button != 0) return false;
        if (inList(x, y, LX)) {
            List<ServerRow> list = shownServers();
            for (int i = 0; i < list.size(); i++) {
                float cy = 216 + i * PITCH - curL;
                if (y >= cy && y <= cy + CARD_H && x >= 148 && x <= 644) {
                    ServerRow r = list.get(i);
                    boolean dbl = lastClicked == r && System.currentTimeMillis() - lastClickAt < 400;
                    selServer = r; lastClicked = r; lastClickAt = System.currentTimeMillis();
                    if (dbl) connectSelected();
                    return true;
                }
            }
        } else if (inList(x, y, RX)) {
            List<WorldRow> list = shownWorlds();
            for (int i = 0; i < list.size(); i++) {
                float cy = 216 + i * PITCH - curR;
                if (y >= cy && y <= cy + CARD_H && x >= 700 && x <= 1195) {
                    WorldRow r = list.get(i);
                    boolean dbl = lastClicked == r && System.currentTimeMillis() - lastClickAt < 400;
                    selWorld = r; lastClicked = r; lastClickAt = System.currentTimeMillis();
                    if (dbl) playSelectedWorld();
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    protected boolean onScroll(double x, double y, double amount) {
        if (inList(x, y, LX)) { scrollL = (float) Math.max(0, Math.min(maxScroll(shownServers().size()), scrollL - amount * 60)); return true; }
        if (inList(x, y, RX)) { scrollR = (float) Math.max(0, Math.min(maxScroll(shownWorlds().size()), scrollR - amount * 60)); return true; }
        return false;
    }
}
