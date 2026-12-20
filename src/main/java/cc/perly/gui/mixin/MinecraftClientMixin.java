package cc.perly.gui.mixin;

import cc.perly.gui.ScreenRouter;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(MinecraftClient.class)
public abstract class MinecraftClientMixin {
    /** Single choke point: every vanilla title/pause/options/world/server screen is swapped here. */
    @ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
    private Screen perly$route(Screen screen) {
        return ScreenRouter.route(screen);
    }
}
