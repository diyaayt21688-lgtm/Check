package com.staffchecker.modules.impl;

import com.staffchecker.modules.Module;

public class Sprint extends Module {
    public Sprint() {
        super("Sprint");
    }
    
    @Override
    public void onUpdate() {
        if (mc.thePlayer != null && mc.thePlayer.moveForward > 0 && !mc.thePlayer.isSneaking() && !mc.thePlayer.isCollidedHorizontally) {
            mc.thePlayer.setSprinting(true);
        }
    }
}
