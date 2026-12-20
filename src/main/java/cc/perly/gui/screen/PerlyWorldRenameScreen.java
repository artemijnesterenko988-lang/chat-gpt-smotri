package cc.perly.gui.screen;

import cc.perly.gui.ui.Btn;
import cc.perly.gui.ui.Field;
import cc.perly.gui.ui.PerlyScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.function.Consumer;

/** Rename a world (writes the new display name into level.dat). */
public class PerlyWorldRenameScreen extends PerlyScreen {
    private final String initial;
    private final Consumer<String> onSave;
    private Field name;
    private Btn save;

    public PerlyWorldRenameScreen(Screen parent, String initial, Consumer<String> onSave) {
        super(Text.literal("Изменить мир"), parent);
        this.initial = initial; this.onSave = onSave;
    }

    @Override
    protected void build() {
        name = add(new Field(452, 346, 440, 40, "Название мира").text(initial));
        name.focused = true;
        name.maxLen = 64;
        save = add(new Btn(452, 430, 214, 46, "СОХРАНИТЬ", Btn.Kind.PRIMARY, this::submit).icon(I_CHECK));
        add(new Btn(678, 430, 214, 46, "ОТМЕНА", Btn.Kind.SECONDARY, this::close).icon(I_CROSS));
    }

    private void submit() {
        if (name.text.trim().isEmpty()) return;
        onSave.accept(name.text.trim());
        client.setScreen(parent);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) { submit(); return true; }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    protected void draw() {
        save.enabled = !name.text.trim().isEmpty();
        rrectB(412, 250, 520, 260, 20, FRAME, BORDER, 1);
        textC("ИЗМЕНИТЬ МИР", DW / 2f, 288, 20, TEXT, true);
        textM("Название мира", 452, 330, 12, MUTED, false);
    }
}
