package cc.perly.gui.screen;

import cc.perly.gui.ui.Btn;
import cc.perly.gui.ui.PerlyScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

/** Generic confirmation dialog (used for deleting servers and worlds). */
public class PerlyConfirmScreen extends PerlyScreen {
    private final String heading, message, confirmLabel;
    private final boolean danger;
    private final Runnable onConfirm;

    public PerlyConfirmScreen(Screen parent, String heading, String message, String confirmLabel, boolean danger, Runnable onConfirm) {
        super(Text.literal(heading), parent);
        this.heading = heading; this.message = message; this.confirmLabel = confirmLabel;
        this.danger = danger; this.onConfirm = onConfirm;
    }

    @Override
    protected void build() {
        add(new Btn(472, 440, 190, 46, confirmLabel, danger ? Btn.Kind.DANGER : Btn.Kind.PRIMARY, () -> {
            onConfirm.run();
            client.setScreen(parent);
        }).px(13));
        add(new Btn(682, 440, 190, 46, "ОТМЕНА", Btn.Kind.SECONDARY, this::close).px(13));
    }

    @Override
    protected void draw() {
        rrectB(432, 270, 480, 240, 20, FRAME, BORDER, 1);
        textC(heading, DW / 2f, 316, 22, TEXT, true);
        // naive word wrap of the message
        String[] words = message.split(" ");
        StringBuilder line = new StringBuilder();
        float y = 364;
        for (String w : words) {
            String test = line.length() == 0 ? w : line + " " + w;
            if (tw(test, 14, false) > 420 && line.length() > 0) {
                textC(line.toString(), DW / 2f, y, 14, MUTED, false);
                y += 22;
                line = new StringBuilder(w);
            } else {
                line = new StringBuilder(test);
            }
        }
        textC(line.toString(), DW / 2f, y, 14, MUTED, false);
    }
}
