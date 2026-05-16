package com.staffchecker;

import net.minecraft.client.Minecraft;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.EnumChatFormatting;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Core staff tracking logic - mirrors bot4.js behavior.
 *
 * Monitors the tab list for staff joins/leaves, detects vanish via /msg probing,
 * and maintains online/vanished/offline status for each tracked staff member.
 */
public class StaffTracker {

    // Status sets (thread-safe)
    private final Set<String> onlinePlayers = Collections.newSetFromMap(new ConcurrentHashMap<>());
    private final Set<String> vanishedPlayers = Collections.newSetFromMap(new ConcurrentHashMap<>());

    // Track previously seen tab list to detect joins/leaves
    private final Set<String> previousTabList = new HashSet<>();

    // Probe cooldown tracking
    private final Map<String, Long> lastProbeTime = new ConcurrentHashMap<>();

    // Tick counter for periodic tasks
    private int tickCounter = 0;

    // Cooldown: don't probe same player more than once every 30 seconds
    private static final long PROBE_COOLDOWN_MS = 30000;

    // Probe interval: check vanished players every ~60 seconds (1200 ticks)
    private static final int PROBE_INTERVAL_TICKS = 1200;

    // Tab list scan interval: check every 1 second (20 ticks)
    private static final int TAB_SCAN_INTERVAL_TICKS = 20;

    // Join confirmation delay: wait 3 seconds (60 ticks) before confirming join
    private final Map<String, Integer> pendingJoins = new ConcurrentHashMap<>();

    /**
     * Called every client tick - handles tab list scanning and periodic probing.
     */
    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;

        Minecraft mc = Minecraft.getMinecraft();
        if (mc.theWorld == null || mc.thePlayer == null) return;

        tickCounter++;

        // Process pending joins (3 second delay confirmation like bot4.js)
        processPendingJoins(mc);

        // Scan tab list every second
        if (tickCounter % TAB_SCAN_INTERVAL_TICKS == 0) {
            scanTabList(mc);
        }

        // Probe vanished players periodically
        if (tickCounter % PROBE_INTERVAL_TICKS == 0) {
            probeVanishedPlayers(mc);
        }
    }

    /**
     * Scans the tab list for staff joins and leaves.
     * Mirrors playerJoined/playerLeft events from bot4.js.
     */
    private void scanTabList(Minecraft mc) {
        if (mc.getNetHandler() == null) return;

        Collection<NetworkPlayerInfo> playerInfoList = mc.getNetHandler().getPlayerInfoMap();
        Set<String> currentTab = new HashSet<>();

        for (NetworkPlayerInfo info : playerInfoList) {
            String name = info.getGameProfile().getName();
            if (name != null) {
                currentTab.add(name.toLowerCase());
            }
        }

        // Check for new appearances (playerJoined)
        for (Map.Entry<String, String> entry : StaffCheckerMod.STAFF_MAP.entrySet()) {
            String staffName = entry.getKey();
            String lower = staffName.toLowerCase();

            boolean inTabNow = currentTab.contains(lower);
            boolean wasInTab = previousTabList.contains(lower);

            if (inTabNow && !wasInTab) {
                // Player appeared in tab list - schedule join confirmation
                if (!pendingJoins.containsKey(lower)) {
                    pendingJoins.put(lower, 60); // 60 ticks = 3 seconds
                    chatMessage(EnumChatFormatting.GRAY + "[StaffChecker] " +
                            EnumChatFormatting.YELLOW + staffName + " appeared in tab list...");
                }
            } else if (!inTabNow && wasInTab) {
                // Player left tab list - assume vanished (like bot4.js)
                pendingJoins.remove(lower); // Cancel any pending join
                if (!vanishedPlayers.contains(lower)) {
                    onlinePlayers.remove(lower);
                    vanishedPlayers.add(lower);
                    chatMessage(EnumChatFormatting.GRAY + "[StaffChecker] " +
                            EnumChatFormatting.LIGHT_PURPLE + staffName +
                            " [" + entry.getValue() + "]" +
                            EnumChatFormatting.LIGHT_PURPLE + " VANISHED");

                    // Probe immediately after 2 seconds (40 ticks)
                    scheduleProbe(staffName, lower, 2000);
                }
            }
        }

        previousTabList.clear();
        previousTabList.addAll(currentTab);
    }

    /**
     * Process pending join confirmations.
     * Mirrors the 3-second setTimeout in bot4.js playerJoined handler.
     */
    private void processPendingJoins(Minecraft mc) {
        Iterator<Map.Entry<String, Integer>> it = pendingJoins.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, Integer> entry = it.next();
            String lower = entry.getKey();
            int ticksRemaining = entry.getValue() - 1;

            if (ticksRemaining <= 0) {
                it.remove();

                // Check if still in tab list after 3 seconds
                boolean stillVisible = false;
                if (mc.getNetHandler() != null) {
                    for (NetworkPlayerInfo info : mc.getNetHandler().getPlayerInfoMap()) {
                        if (info.getGameProfile().getName() != null &&
                                info.getGameProfile().getName().toLowerCase().equals(lower)) {
                            stillVisible = true;
                            break;
                        }
                    }
                }

                String realName = getRealName(lower);

                if (stillVisible) {
                    // Confirmed online
                    boolean wasVanished = vanishedPlayers.remove(lower);
                    onlinePlayers.add(lower);
                    if (wasVanished) {
                        chatMessage(EnumChatFormatting.GRAY + "[StaffChecker] " +
                                EnumChatFormatting.GREEN + realName +
                                " [" + StaffCheckerMod.STAFF_MAP.get(realName) + "]" +
                                EnumChatFormatting.GREEN + " JOINED");
                    }
                } else {
                    // Auto-vanished on join
                    onlinePlayers.remove(lower);
                    if (!vanishedPlayers.contains(lower)) {
                        vanishedPlayers.add(lower);
                        chatMessage(EnumChatFormatting.GRAY + "[StaffChecker] " +
                                EnumChatFormatting.LIGHT_PURPLE + realName +
                                " [" + StaffCheckerMod.STAFF_MAP.get(realName) + "]" +
                                EnumChatFormatting.LIGHT_PURPLE + " AUTO-VANISHED on join");
                    }
                }
            } else {
                entry.setValue(ticksRemaining);
            }
        }
    }

    /**
     * Probes vanished players by sending /msg to check if they're still online.
     * Mirrors probeVanishedPlayers() from bot4.js.
     */
    private void probeVanishedPlayers(Minecraft mc) {
        long now = System.currentTimeMillis();

        for (String playerLower : new ArrayList<>(vanishedPlayers)) {
            Long lastProbe = lastProbeTime.get(playerLower);
            if (lastProbe == null || now - lastProbe > PROBE_COOLDOWN_MS) {
                String realName = getRealName(playerLower);
                if (realName != null && mc.thePlayer != null) {
                    mc.thePlayer.sendChatMessage("/msg " + realName + " .");
                    lastProbeTime.put(playerLower, now);
                }
            }
        }
    }

    /**
     * Schedule a probe for a player after a delay.
     */
    private void scheduleProbe(String realName, String lower, long delayMs) {
        // Reset the last probe time so next periodic check triggers immediately
        lastProbeTime.put(lower, System.currentTimeMillis() - PROBE_COOLDOWN_MS + delayMs);
    }

    /**
     * Handles incoming chat messages to detect probe responses.
     * Mirrors the mcBot.on('message') handler from bot4.js.
     */
    @SubscribeEvent
    public void onChatReceived(ClientChatReceivedEvent event) {
        if (event.type == 2) return; // Ignore action bar messages

        String msg = event.message.getUnformattedText().toLowerCase();

        // Check for "player not found" / "not online" responses
        if (msg.contains("player not found") || msg.contains("is not online") ||
                msg.contains("couldn't find") || msg.contains("not found") || msg.contains("offline")) {

            for (Map.Entry<String, String> entry : StaffCheckerMod.STAFF_MAP.entrySet()) {
                String lower = entry.getKey().toLowerCase();
                if (msg.contains(lower) && vanishedPlayers.contains(lower)) {
                    vanishedPlayers.remove(lower);
                    onlinePlayers.remove(lower);
                    chatMessage(EnumChatFormatting.GRAY + "[StaffChecker] " +
                            EnumChatFormatting.RED + entry.getKey() +
                            " [" + entry.getValue() + "]" +
                            EnumChatFormatting.RED + " OFFLINE");
                }
            }

            // Hide probe response messages from chat
            if (isProbeResponse(msg)) {
                event.setCanceled(true);
            }
        }

        // Also hide outgoing /msg probe echoes
        if (msg.contains("-> ") || msg.contains("you whisper to")) {
            for (String staffName : StaffCheckerMod.STAFF_MAP.keySet()) {
                if (msg.contains(staffName.toLowerCase()) && msg.endsWith(".")) {
                    event.setCanceled(true);
                    break;
                }
            }
        }
    }

    /**
     * Check if a message is a probe response we should hide.
     */
    private boolean isProbeResponse(String msgLower) {
        for (String staffName : StaffCheckerMod.STAFF_MAP.keySet()) {
            if (msgLower.contains(staffName.toLowerCase())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Send a colored chat message to the player.
     */
    private void chatMessage(String text) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer != null) {
            mc.thePlayer.addChatMessage(new ChatComponentText(text));
        }
    }

    /**
     * Get the properly cased name from lowercase.
     */
    private String getRealName(String lower) {
        for (String name : StaffCheckerMod.STAFF_MAP.keySet()) {
            if (name.toLowerCase().equals(lower)) {
                return name;
            }
        }
        return lower;
    }

    // ============== PUBLIC GETTERS FOR GUI ==============

    /**
     * Get a map of all staff with their current status.
     * Returns: Map of staffName -> "Online" | "Vanished" | "Offline"
     */
    public Map<String, String> getStatusMap() {
        Map<String, String> statusMap = new LinkedHashMap<>();
        for (String name : StaffCheckerMod.STAFF_MAP.keySet()) {
            String lower = name.toLowerCase();
            if (onlinePlayers.contains(lower)) {
                statusMap.put(name, "Online");
            } else if (vanishedPlayers.contains(lower)) {
                statusMap.put(name, "Vanished");
            } else {
                statusMap.put(name, "Offline");
            }
        }
        return statusMap;
    }

    public int getOnlineCount() {
        return onlinePlayers.size();
    }

    public int getVanishedCount() {
        return vanishedPlayers.size();
    }

    public int getOfflineCount() {
        return StaffCheckerMod.STAFF_MAP.size() - onlinePlayers.size() - vanishedPlayers.size();
    }
}
