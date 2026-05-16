package com.staffchecker.modules;

import com.staffchecker.modules.impl.CombatModules;
import com.staffchecker.modules.impl.Fly;
import com.staffchecker.modules.impl.Fullbright;
import com.staffchecker.modules.impl.MovementModules;
import com.staffchecker.modules.impl.RenderModules;
import com.staffchecker.modules.impl.Sprint;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.util.ArrayList;

public class ModuleManager {
    public ArrayList<Module> modules = new ArrayList<Module>();
    
    public ModuleManager() {
        // Movement
        modules.add(new Sprint());
        modules.add(new Fly());
        modules.add(new MovementModules.JumpReset());
        
        // Combat
        modules.add(new CombatModules.AimAssist());
        modules.add(new CombatModules.AutoClicker());
        modules.add(new CombatModules.BlockHit());
        modules.add(new CombatModules.HitSelect());
        modules.add(new CombatModules.Reach());
        modules.add(new CombatModules.RightClicker());
        modules.add(new CombatModules.SilentAura());
        modules.add(new CombatModules.WTap());
        modules.add(new CombatModules.Triggerbot());
        
        // Render
        modules.add(new Fullbright());
        modules.add(new RenderModules.AntiDebuff());
        modules.add(new RenderModules.Arrows());
        modules.add(new RenderModules.Chams());
        modules.add(new RenderModules.ESP());
        modules.add(new RenderModules.Explosions());
        modules.add(new RenderModules.Health());
        modules.add(new RenderModules.Indicators());
        modules.add(new RenderModules.ItemESP());
        modules.add(new RenderModules.NameTags());
        
        MinecraftForge.EVENT_BUS.register(this);
    }
    
    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.START) return;
        
        for (Module m : modules) {
            if (m.isEnabled()) {
                m.onUpdate();
            }
        }
    }
    
    public Module getModule(String name) {
        for (Module m : modules) {
            if (m.name.equalsIgnoreCase(name)) return m;
        }
        return null;
    }
}
