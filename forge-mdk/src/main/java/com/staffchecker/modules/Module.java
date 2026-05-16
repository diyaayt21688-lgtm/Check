package com.staffchecker.modules;

import net.minecraft.client.Minecraft;

public abstract class Module {
    protected Minecraft mc = Minecraft.getMinecraft();
    
    public String name;
    public boolean toggled;
    
    public Module(String name) {
        this.name = name;
        this.toggled = false;
    }
    
    public void toggle() {
        toggled = !toggled;
        if (toggled) onEnable();
        else onDisable();
    }
    
    public boolean isEnabled() {
        return toggled;
    }
    
    public void onEnable() {}
    public void onDisable() {}
    public void onUpdate() {}
}
