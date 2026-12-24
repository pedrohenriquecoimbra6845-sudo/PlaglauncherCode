// Plag Client - part of the Plag Launcher project (GPL-3.0, see the LICENSE file of the repository).
package com.plag.nucleo.fabric.mixin;

import com.plag.nucleo.fabric.PlagClient262;
import net.minecraft.client.multiplayer.ClientPacketListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The time of the server, used to estimate its TPS. */
@Mixin(ClientPacketListener.class)
public class SetTimeMixin {
	@Inject(method = "handleSetTime", at = @At("HEAD"), require = 0)
	private void plag$serverTime(CallbackInfo ci) {
		PlagClient262.serverTime();
	}
}
