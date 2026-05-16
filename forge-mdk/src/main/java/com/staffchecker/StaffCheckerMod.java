package com.staffchecker;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.Mod.EventHandler;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;

import java.util.LinkedHashMap;
import java.util.Map;
import java.io.File;

@Mod(modid = StaffCheckerMod.MODID, version = StaffCheckerMod.VERSION, clientSideOnly = true, acceptableRemoteVersions = "*")
public class StaffCheckerMod {

    public static final String MODID = "staffchecker";
    public static final String VERSION = "1.0.0";

    /**
     * Staff list - name -> rank
     * Same data as PLAYER_DATA from bot4.js
     */
    public static final Map<String, String> STAFF_MAP = new LinkedHashMap<>();

    static {
        STAFF_MAP.put("Sackboiii", "Owner");
        STAFF_MAP.put("Kyllian", "Manager");
        STAFF_MAP.put("Squirrelyy", "Manager");
        STAFF_MAP.put("Maverick_8622", "Administrator");
        STAFF_MAP.put("PorkPro", "Sr. Moderator");
        STAFF_MAP.put("xPhalanxed_", "Sr. Moderator");
        STAFF_MAP.put("ArtificialGoat", "Moderator");
        STAFF_MAP.put("ID888", "Moderator");
        STAFF_MAP.put("Keninet", "Moderator");
        STAFF_MAP.put("hype999", "Moderator");
        STAFF_MAP.put("timewatch", "Moderator");
        STAFF_MAP.put("CapnSammeh", "Helper");
        STAFF_MAP.put("VerifiedArtist", "Helper");
        STAFF_MAP.put("KubusHeld", "Helper");
        STAFF_MAP.put("Headed", "SS Verified");
    }

    private static StaffTracker tracker;

    @EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        KeyHandler.register();
    }

    @EventHandler
    public void init(FMLInitializationEvent event) {
        tracker = new StaffTracker();
        MinecraftForge.EVENT_BUS.register(tracker);
        MinecraftForge.EVENT_BUS.register(new KeyHandler());
        
        // Auto-launch Discord Bot
        launchBot();
        
        // Start Cheat Client
        Client.instance.start();
    } // End init

    private void launchBot() {
        new Thread(() -> {
            try {
                System.out.println("[StaffChecker] Attempting to launch Discord Bot...");
                String botDir = "C:\\Users\\Dimi\\Desktop\\mc-tracker\\BOT";
                File dir = new File(botDir);
                
                if (!dir.exists()) {
                    System.err.println("[StaffChecker] Bot directory not found: " + botDir);
                    return;
                }
                
                ProcessBuilder pb = new ProcessBuilder("cmd", "/c", "start", "node", "bot4.js");
                pb.directory(dir);
                pb.start();
                
                System.out.println("[StaffChecker] Bot launch command sent.");
            } catch (Exception e) {
                e.printStackTrace();
            }
        }).start();
    }

    public static StaffTracker getTracker() {
        return tracker;
    }
}
