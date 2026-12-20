// Nucleo - a small mod of the Plag Launcher project (GPL-3.0, see the LICENSE file of the repository).
package com.plag.nucleo.fabric.mixin;

import com.plag.nucleo.fabric.NucleoNames;
import net.minecraft.client.multiplayer.chat.ChatListener;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * The two ways a line reaches the chat: a signed message of a player, and a "system" message. Servers with a chat
 * plugin (like BawMC) usually send their formatted chat as system messages, so both ways are covered here.
 */
@Mixin(ChatListener.class)
public abstract class ChatListenerMixin {
	@ModifyVariable(method = "showMessageToPlayer", at = @At("HEAD"), argsOnly = true, require = 0)
	private Component plag_nucleo$player(Component decorated) {
		return NucleoNames.chat(decorated);
	}

	@ModifyVariable(method = "handleSystemMessage", at = @At("HEAD"), argsOnly = true, require = 0)
	private Component plag_nucleo$system(Component message) {
		return NucleoNames.chat(message);
	}
}
