package cc.perly.gui;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Client entrypoint. Screen replacement itself happens in
 * {@link cc.perly.gui.mixin.MinecraftClientMixin} through {@link ScreenRouter}, so there is no
 * event registration here that could be duplicated.
 */
public class PerlyGuiClient implements ClientModInitializer {
    public static final String ID = "perly-gui";
    public static final Logger LOG = LoggerFactory.getLogger("PerlyGui");

    public static String version() {
        return FabricLoader.getInstance().getModContainer(ID)
                .map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("dev");
    }

    @Override
    public void onInitializeClient() {
        Config.load();
        LOG.info("Perly GUI {} initialised", version());
    }
}
