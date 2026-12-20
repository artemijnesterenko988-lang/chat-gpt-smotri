package cc.perly.gui;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Tiny mod config stored in config/perly-gui.properties. */
public final class Config {
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("perly-gui.properties");
    private static final Properties P = new Properties();

    /** Value of the "Motion blur" toggle from the reference. Vanilla has no motion blur, so it is only stored. */
    public static boolean motionBlur = true;

    private Config() {}

    public static void load() {
        if (!Files.exists(FILE)) return;
        try (Reader r = Files.newBufferedReader(FILE)) {
            P.load(r);
            motionBlur = Boolean.parseBoolean(P.getProperty("motionBlur", "true"));
        } catch (IOException e) {
            PerlyGuiClient.LOG.warn("Cannot read config", e);
        }
    }

    public static void save() {
        P.setProperty("motionBlur", Boolean.toString(motionBlur));
        try (Writer w = Files.newBufferedWriter(FILE)) {
            P.store(w, "Perly GUI");
        } catch (IOException e) {
            PerlyGuiClient.LOG.warn("Cannot write config", e);
        }
    }
}
