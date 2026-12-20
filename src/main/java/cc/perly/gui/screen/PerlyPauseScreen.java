package cc.perly.gui.screen;

import cc.perly.gui.ui.Btn;
import cc.perly.gui.ui.PerlyScreen;
import net.minecraft.client.gui.screen.MessageScreen;
import net.minecraft.client.gui.screen.OpenToLanScreen;
import net.minecraft.client.gui.screen.StatsScreen;
import net.minecraft.client.gui.screen.advancement.AdvancementsScreen;
import net.minecraft.text.Text;

public class PerlyPauseScreen extends PerlyScreen {
    public PerlyPauseScreen() {
        super(Text.literal("Пауза"), null);
    }

    @Override
    protected void build() {
        float x = DW / 2f - 200, y = 196, h = 52, gap = 12;
        boolean single = client.isInSingleplayer();
        add(new Btn(x, y, 400, 58, "ВЕРНУТЬСЯ В ИГРУ", Btn.Kind.PRIMARY, () -> client.setScreen(null)).icon(I_PLAY).px(16));
        y += 58 + gap + 4;
        add(new Btn(x, y, 400, h, "НАСТРОЙКИ", Btn.Kind.SECONDARY, () -> client.setScreen(new PerlySettingsScreen(this))));
        y += h + gap;
        add(new Btn(x, y, 193, h, "ДОСТИЖЕНИЯ", Btn.Kind.SECONDARY, () -> {
            if (client.player != null) {
                client.setScreen(new AdvancementsScreen(client.player.networkHandler.getAdvancementHandler(), this));
            }
        }));
        add(new Btn(x + 207, y, 193, h, "СТАТИСТИКА", Btn.Kind.SECONDARY, () -> {
            if (client.player != null) client.setScreen(new StatsScreen(this, client.player.getStatHandler()));
        }));
        y += h + gap;
        if (single && client.getServer() != null && !client.getServer().isRemote()) {
            add(new Btn(x, y, 400, h, "ОТКРЫТЬ ДЛЯ СЕТИ", Btn.Kind.SECONDARY, () -> client.setScreen(new OpenToLanScreen(this))));
            y += h + gap;
        }
        add(new Btn(x, y, 400, h, single ? "СОХРАНИТЬ И ВЫЙТИ В МЕНЮ" : "ОТКЛЮЧИТЬСЯ", Btn.Kind.DANGER, this::disconnect));
    }

    private void disconnect() {
        boolean local = client.isInSingleplayer();
        if (client.world != null) client.world.disconnect();
        if (local) {
            client.disconnect(new MessageScreen(Text.translatable("menu.savingLevel")));
        } else {
            client.disconnect();
        }
        client.setScreen(new PerlyMainMenuScreen());
    }

    @Override
    protected void draw() {
        textC("ПАУЗА", DW / 2f, 128, 34, TEXT, true);
        textC(client.isInSingleplayer() ? "Одиночная игра" : "Сетевая игра", DW / 2f, 160, 13, MUTED, false);
    }
}
