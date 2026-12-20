package cc.perly.gui.screen;

import cc.perly.gui.ui.Btn;
import cc.perly.gui.ui.Field;
import cc.perly.gui.ui.PerlyScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.function.BiConsumer;

/** Add / edit server dialog. The callback receives (name, address) when the user saves. */
public class PerlyServerEditScreen extends PerlyScreen {
    private final boolean editing;
    private final BiConsumer<String, String> onSave;
    private Field name, address;
    private Btn save;
    private final String initName, initAddress;

    public PerlyServerEditScreen(Screen parent, boolean editing, String name, String address, BiConsumer<String, String> onSave) {
        super(Text.literal(editing ? "Изменить сервер" : "Добавить сервер"), parent);
        this.editing = editing; this.onSave = onSave; this.initName = name; this.initAddress = address;
    }

    @Override
    protected void build() {
        name = add(new Field(452, 330, 440, 40, "Minecraft Server").text(initName));
        address = add(new Field(452, 408, 440, 40, "play.example.com"));
        address.text(initAddress);
        name.focused = true;
        save = add(new Btn(452, 480, 214, 46, editing ? "СОХРАНИТЬ" : "ДОБАВИТЬ", Btn.Kind.PRIMARY, this::submit).icon(I_CHECK));
        add(new Btn(678, 480, 214, 46, "ОТМЕНА", Btn.Kind.SECONDARY, this::close).icon(I_CROSS));
    }

    private boolean valid() {
        String a = address.text.trim();
        return !a.isEmpty() && ServerAddress.isValid(a);
    }

    private void submit() {
        if (!valid()) return;
        String n = name.text.trim();
        if (n.isEmpty()) n = "Minecraft Server";
        onSave.accept(n, address.text.trim());
        client.setScreen(parent);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_TAB) {
            boolean toAddr = name.focused;
            name.focused = !toAddr;
            address.focused = toAddr;
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) { submit(); return true; }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    protected void draw() {
        save.enabled = valid();
        rrectB(412, 250, 520, 320, 20, FRAME, BORDER, 1);
        textC(getTitle().getString().toUpperCase(), DW / 2f, 288, 20, TEXT, true);
        textM("Название сервера", 452, 322, 12, MUTED, false);
        textM("Адрес сервера", 452, 400, 12, MUTED, false);
        if (!address.text.trim().isEmpty() && !valid()) textR("Некорректный адрес", 892, 400, 12, RED, false);
    }
}
