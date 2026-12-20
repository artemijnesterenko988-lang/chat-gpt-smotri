package cc.perly.gui.screen;

import cc.perly.gui.PerlyGuiClient;
import cc.perly.gui.ui.Btn;
import cc.perly.gui.ui.PerlyScreen;
import net.minecraft.SharedConstants;
import net.minecraft.text.Text;

public class PerlyMainMenuScreen extends PerlyScreen {
    private Btn play, settings, quit;

    public PerlyMainMenuScreen() {
        super(Text.literal("Perly Pearly"), null);
    }

    @Override
    protected void build() {
        float x = DW / 2f - 200;
        play = add(new Btn(x, 360, 400, 64, "ИГРАТЬ", Btn.Kind.PRIMARY, () -> client.setScreen(new PerlyPlayScreen(this)))
                .icon(I_PLAY).px(18));
        settings = add(new Btn(x, 442, 400, 52, "НАСТРОЙКИ", Btn.Kind.SECONDARY,
                () -> client.setScreen(new PerlySettingsScreen(this))).px(14));
        quit = add(new Btn(x, 506, 400, 52, "ВЫЙТИ ИЗ ИГРЫ", Btn.Kind.SECONDARY, () -> client.scheduleStop()).px(14));
    }

    @Override
    public boolean shouldCloseOnEsc() { return false; }

    @Override
    protected void draw() {
        float t = age();
        // staggered entrance of the three buttons
        Btn[] bs = {play, settings, quit};
        for (int i = 0; i < bs.length; i++) bs[i].offY = (1f - ease((t - 0.10f - i * 0.08f) / 0.45f)) * 36f;

        float lift = (1f - ease(t / 0.6f)) * 24f;
        float cx = DW / 2f;
        // logo mark
        rrect(cx - 52, 112 + lift, 104, 104, 26, alpha(ORANGE, 0.18f));
        rrect(cx - 46, 118 + lift, 92, 92, 22, 0xFFFF8F2A, 0xFFD9650A);
        textC("P", cx, 164 + lift, 64, 0xFFFFFFFF, true);
        textC("PERLY PEARLY", cx, 262 + lift, 42, TEXT, true);
        textC("Minecraft " + SharedConstants.getGameVersion().getName(), cx, 304 + lift, 14, MUTED, false);

        String name = client.getSession().getUsername();
        textM("Perly GUI v" + PerlyGuiClient.version(), 28, DH - 30, 12, MUTED, false);
        textR(name, DW - 28, DH - 30, 12, MUTED, false);
    }
}
