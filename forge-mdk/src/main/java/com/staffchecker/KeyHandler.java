package com.staffchecker;

import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.InputEvent;
import org.lwjgl.input.Keyboard;

public class KeyHandler {

    public static KeyBinding openStaffGui;
    public static KeyBinding openCheatGui;

    public static void register() {
        openStaffGui = new KeyBinding("Open Staff Checker", Keyboard.KEY_RSHIFT, "Staff Checker");
        openCheatGui = new KeyBinding("Open Cheat Menu", Keyboard.KEY_DELETE, "Staff Checker");
        
        ClientRegistry.registerKeyBinding(openStaffGui);
        ClientRegistry.registerKeyBinding(openCheatGui);
    }

    @SubscribeEvent
    public void onKeyInput(InputEvent.KeyInputEvent event) {
        if (openStaffGui.isPressed()) {
            Minecraft.getMinecraft().displayGuiScreen(new StaffCheckerGui());
        }
        
        if (openCheatGui.isPressed()) {
            Minecraft.getMinecraft().displayGuiScreen(new CheatGui());
        }
    }
}
