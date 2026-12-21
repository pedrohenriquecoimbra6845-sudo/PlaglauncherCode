// Nucleo - a small mod of the Plag Launcher project (GPL-3.0, see the LICENSE file of the repository).
package com.plag.nucleo.fabric.mixin;

import com.plag.nucleo.fabric.PreloadHook;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The "loading terrain" screen closes itself in its tick. While the chunks around the player are still arriving or
 * being built (only with the launcher option {@code nucleo.preload}), the tick is skipped, so the screen stays.
 */
@Mixin(LevelLoadingScreen.class)
public abstract class LevelLoadingScreenMixin {
	@Inject(method = "tick", at = @At("HEAD"), cancellable = true, require = 0)
	private void plag_nucleo$waitForChunks(CallbackInfo ci) {
		if (PreloadHook.hold(this)) {
			ci.cancel();
		}
	}
}
