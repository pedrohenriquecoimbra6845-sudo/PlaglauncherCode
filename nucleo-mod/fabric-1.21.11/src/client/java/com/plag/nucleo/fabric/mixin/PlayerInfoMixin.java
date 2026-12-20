// Nucleo - a small mod of the Plag Launcher project (GPL-3.0, see the LICENSE file of the repository).
package com.plag.nucleo.fabric.mixin;

import com.plag.nucleo.fabric.NucleoNames;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Adds the badge at read time, even when a server plugin replaces the tab-list display component. */
@Mixin(PlayerInfo.class)
public abstract class PlayerInfoMixin {
	@Inject(method = "getTabListDisplayName", at = @At("RETURN"), cancellable = true, require = 0)
	private void plag_nucleo$decoratePluginTab(CallbackInfoReturnable<Component> cir) {
		cir.setReturnValue(NucleoNames.tabList((PlayerInfo) (Object) this, cir.getReturnValue()));
	}
}
