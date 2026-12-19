// Nucleo - a small mod of the Plag Launcher project (GPL-3.0, see the LICENSE file of the repository).
package com.plag.nucleo.fabric.mixin;

import com.plag.nucleo.fabric.NucleoNames;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The name above the head of a player is the display name of the entity, so the pictures are added there. */
@Mixin(Entity.class)
public abstract class EntityMixin {
	@Inject(method = "getDisplayName", at = @At("RETURN"), cancellable = true, require = 0)
	private void plag_nucleo$pictures(CallbackInfoReturnable<Component> cir) {
		Object self = this;
		if (self instanceof AbstractClientPlayer player) {
			cir.setReturnValue(NucleoNames.nameTag(player, cir.getReturnValue()));
		}
	}
}
