// Nucleo - a small mod of the Plag Launcher project (GPL-3.0, see the LICENSE file of the repository).
package com.plag.nucleo.fabric.mixin;

import com.plag.nucleo.fabric.NucleoNames;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Every line that arrives in the chat passes here, so the pictures can be put beside the nick. */
@Mixin(ChatComponent.class)
public abstract class ChatComponentMixin {
	@ModifyVariable(
			method = {"addPlayerMessage", "addServerSystemMessage", "addClientSystemMessage"},
			at = @At("HEAD"), argsOnly = true, require = 0)
	private Component plag_nucleo$pictures(Component message) {
		return NucleoNames.chat(message);
	}
}
