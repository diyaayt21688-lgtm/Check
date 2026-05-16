package com.staffchecker.modules.impl;

import com.staffchecker.modules.Module;

public class Fly extends Module {
    public Fly() {
        super("Fly");
    }
    
    @Override
    public void onUpdate() {
        if (mc.thePlayer != null) {
            mc.thePlayer.capabilities.isFlying = true;
        }
    }
    
    @Override
    public void onDisable() {
        if (mc.thePlayer != null) {
            mc.thePlayer.capabilities.isFlying = false;
        }
    }
}
