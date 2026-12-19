// Nucleo - a small mod of the Plag Launcher project (GPL-3.0, see the LICENSE file of the repository).
package com.plag.nucleo.forge;

import com.plag.nucleo.NucleoBadges;
import com.plag.nucleo.NucleoEdition;
import com.plag.nucleo.NucleoIcons;
import com.plag.nucleo.NucleoPanel;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.multiplayer.NetHandlerPlayClient;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.scoreboard.ScorePlayerTeam;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/**
 * The Nucleo (Minecraft 1.8.9, Forge): the panel on the title screen, the "PLAG EDITION" banner and the pictures
 * beside the names (tab list, chat, name above the head). There is no custom loading screen in this version.
 */
@Mod(modid = "plagnucleo", name = "Nucleo (Plag Launcher)", version = "0.1.0", clientSideOnly = true,
        acceptedMinecraftVersions = "[1.8.9]")
public class NucleoForge {
    private DynamicTexture banner;
    private ResourceLocation bannerLocation;
    private String bannerName;
    private boolean bannerBroken;
    private boolean namesBroken;
    private int tickCount;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        MinecraftForge.EVENT_BUS.register(this);
    }

    // ------------------------------------------------------------------ title screen

    @SubscribeEvent
    public void onDrawScreen(GuiScreenEvent.DrawScreenEvent.Post event) {
        if (event.gui instanceof GuiMainMenu) {
            drawBanner(event.gui.width);
            NucleoPanel.safeDraw(new ForgePainter(event.gui.width, event.gui.height));
        }
    }

    /** "PLAG EDITION" (or the name of the launcher in use) under the logo; this version has no such banner. */
    private void drawBanner(int screenWidth) {
        if (bannerBroken) {
            return;
        }
        try {
            String name = NucleoEdition.name(NucleoPanel.result());
            if (name == null) {
                return;
            }
            if (banner == null || !name.equals(bannerName)) {
                int[] argb = NucleoEdition.pixels(name);
                DynamicTexture texture = new DynamicTexture(NucleoEdition.WIDTH, NucleoEdition.HEIGHT);
                System.arraycopy(argb, 0, texture.getTextureData(), 0, argb.length);
                texture.updateDynamicTexture();
                banner = texture;
                bannerName = name;
                bannerLocation = Minecraft.getMinecraft().getTextureManager()
                        .getDynamicTextureLocation("plag_nucleo_edition", texture);
            }
            Minecraft.getMinecraft().getTextureManager().bindTexture(bannerLocation);
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            Gui.drawScaledCustomSizeModalRect(screenWidth / 2 - NucleoEdition.GUI_WIDTH / 2 + 1, 67, 0, 0,
                    NucleoEdition.WIDTH, NucleoEdition.HEIGHT, NucleoEdition.GUI_WIDTH, NucleoEdition.GUI_HEIGHT,
                    NucleoEdition.WIDTH, NucleoEdition.HEIGHT);
        } catch (RuntimeException e) {
            bannerBroken = true;
            System.err.println("[Nucleo] edition banner stopped: " + e);
        }
    }

    // ------------------------------------------------------------------ names

    private boolean namesOff() {
        return namesBroken || "true".equals(System.getProperty("nucleo.hide"));
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || namesOff()) {
            return;
        }
        try {
            // the font may be rebuilt when the resources reload, so the widths are set again now and then
            if (tickCount++ % 40 == 0) {
                ForgeIcons.ensureGlyphs();
            }
            Minecraft mc = Minecraft.getMinecraft();
            NetHandlerPlayClient connection = mc.getNetHandler();
            if (connection == null || mc.theWorld == null) {
                return;
            }
            boolean pt = NucleoBadges.portuguese();
            for (NetworkPlayerInfo info : connection.getPlayerInfoMap()) {
                String name = info.getGameProfile().getName();
                String prefix = ForgeIcons.prefix(name);
                if (prefix == null) {
                    continue;
                }
                IChatComponent current = info.getDisplayName();
                if (current != null && current.getUnformattedText().startsWith(prefix)) {
                    continue; // already done
                }
                String shown = current != null ? current.getFormattedText()
                        : ScorePlayerTeam.formatPlayerName(info.getPlayerTeam(), name);
                String role = NucleoBadges.role(name, pt);
                String text = prefix + shown + (role == null ? "" : "  " + EnumChatFormatting.GRAY + role);
                info.setDisplayName(new ChatComponentText(text));
            }
        } catch (RuntimeException e) {
            namesBroken = true;
            System.err.println("[Nucleo] tab list pictures stopped: " + e);
        }
    }

    /** The name above the head (and the name in other places that use the display name of the player). */
    @SubscribeEvent
    public void onNameFormat(PlayerEvent.NameFormat event) {
        if (namesOff()) {
            return;
        }
        try {
            String prefix = ForgeIcons.prefix(event.username);
            if (prefix != null && !event.displayname.startsWith(prefix)) {
                event.displayname = prefix + event.displayname;
            }
        } catch (RuntimeException e) {
            namesBroken = true;
            System.err.println("[Nucleo] name tag pictures stopped: " + e);
        }
    }

    /** A line of chat: the pictures are put at the start of the line when the nick of interest is in it. */
    @SubscribeEvent
    public void onChat(ClientChatReceivedEvent event) {
        if (namesOff() || event.type == 2 || event.message == null) {
            return;
        }
        try {
            String line = event.message.getUnformattedText();
            if (line.length() == 0) {
                return;
            }
            String own = Minecraft.getMinecraft().getSession().getUsername();
            List<String> names = new ArrayList<String>();
            names.add(own);
            for (String nick : NucleoBadges.creatorNicks()) {
                names.add(nick);
            }
            int[] hit = NucleoBadges.findInLine(line, names.toArray(new String[0]));
            if (hit == null) {
                return;
            }
            String prefix = ForgeIcons.prefix(names.get(hit[2]));
            if (prefix == null || containsPicture(line)) {
                return;
            }
            IChatComponent joined = new ChatComponentText(prefix);
            joined.appendSibling(event.message);
            event.message = joined;
        } catch (RuntimeException e) {
            namesBroken = true;
            System.err.println("[Nucleo] chat pictures stopped: " + e);
        }
    }

    private static boolean containsPicture(String text) {
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c >= 0xE000 && c < 0xE000 + NucleoIcons.count()) {
                return true;
            }
        }
        return false;
    }
}
