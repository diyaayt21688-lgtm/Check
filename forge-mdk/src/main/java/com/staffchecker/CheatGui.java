package com.staffchecker;

import com.staffchecker.modules.Module;
import com.staffchecker.modules.ModuleManager;
import net.minecraft.client.gui.GuiScreen;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;

public class CheatGui extends GuiScreen {
    
    private static final int BG_COLOR = 0xFF141414;
    private static final int MODULE_OFF = 0xFF222222;
    private static final int MODULE_ON = 0xFF2ECC71;
    private static final int TEXT_COLOR = 0xFFFFFFFF;

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        
        drawCenteredString(fontRendererObj, "CHEAT MENU", width / 2, 20, 0xFFFF0000);
        
        int startX = 50;
        int startY = 50;
        int btnWidth = 100;
        int btnHeight = 20;
        int padding = 5;
        
        int x = startX;
        int y = startY;
        
        ModuleManager mm = Client.instance.moduleManager;
        if (mm == null) return;
        
        int count = 0;
        for (Module m : mm.modules) {
            // Background
            int color = m.isEnabled() ? MODULE_ON : MODULE_OFF;
            drawRect(x, y, x + btnWidth, y + btnHeight, color);
            
            // Text
            drawCenteredString(fontRendererObj, m.name, x + btnWidth / 2, y + 6, TEXT_COLOR);
            
            // Grid logic
            y += btnHeight + padding;
            count++;
            if (count % 10 == 0) { // New column every 10 modules
                x += btnWidth + padding + 20;
                y = startY;
            }
        }
        
        super.drawScreen(mouseX, mouseY, partialTicks);
    }
    
    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        int startX = 50;
        int startY = 50;
        int btnWidth = 100;
        int btnHeight = 20;
        int padding = 5;
        
        int x = startX;
        int y = startY;
        
        ModuleManager mm = Client.instance.moduleManager;
        if (mm == null) return;
        
        int count = 0;
        for (Module m : mm.modules) {
            if (mouseX >= x && mouseX <= x + btnWidth && mouseY >= y && mouseY <= y + btnHeight) {
                m.toggle();
                mc.thePlayer.playSound("random.click", 1.0F, 1.0F);
                return;
            }
            
            y += btnHeight + padding;
            count++;
            if (count % 10 == 0) {
                x += btnWidth + padding + 20;
                y = startY;
            }
        }
    }
    
    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }
}
