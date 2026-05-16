package com.staffchecker.modules.impl;

import com.staffchecker.modules.Module;

public class Fullbright extends Module {
    private float oldGamma;
    
    public Fullbright() {
        super("Fullbright");
    }
    
    @Override
    public void onEnable() {
        if (mc.gameSettings != null) {
            oldGamma = mc.gameSettings.gammaSetting;
            mc.gameSettings.gammaSetting = 100.0f;
        }
    }
    
    @Override
    public void onDisable() {
        if (mc.gameSettings != null) {
            mc.gameSettings.gammaSetting = oldGamma;
        }
    }
}
