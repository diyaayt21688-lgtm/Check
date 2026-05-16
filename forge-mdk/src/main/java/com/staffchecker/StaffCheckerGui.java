package com.staffchecker;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiScreen;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Staff Checker GUI - Dark themed screen with 3 columns.
 * Opened with Right Shift keybind.
 */
public class StaffCheckerGui extends GuiScreen {

    // Colors (ARGB)
    private static final int BG_COLOR = 0xCC0F0F0F;           // Dark background with alpha
    private static final int PANEL_COLOR = 0xDD1E1E1E;        // Panel background
    private static final int BORDER_COLOR = 0xFF333333;        // Default border
    private static final int ONLINE_COLOR = 0xFF2ECC71;        // Green
    private static final int VANISHED_COLOR = 0xFF9B59B6;      // Purple
    private static final int OFFLINE_COLOR = 0xFFE74C3C;       // Red
    private static final int TITLE_COLOR = 0xFFFFFFFF;         // White
    private static final int RANK_COLOR = 0xFFAAAAAA;          // Gray
    private static final int HEADER_BG = 0xFF1A1A2E;          // Dark blue header
    private static final int ONLINE_GLOW = 0x442ECC71;         // Green glow
    private static final int VANISHED_GLOW = 0x449B59B6;       // Purple glow
    private static final int OFFLINE_GLOW = 0x44E74C3C;        // Red glow

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        // Full screen dark overlay
        drawRect(0, 0, width, height, BG_COLOR);

        StaffTracker tracker = StaffCheckerMod.getTracker();
        if (tracker == null) {
            drawCenteredString(fontRendererObj, "Staff Checker not initialized", width / 2, height / 2, 0xFFFF5555);
            super.drawScreen(mouseX, mouseY, partialTicks);
            return;
        }

        Map<String, String> statusMap = tracker.getStatusMap();

        // Categorize players by status
        List<String[]> online = new ArrayList<>();
        List<String[]> vanished = new ArrayList<>();
        List<String[]> offline = new ArrayList<>();

        for (Map.Entry<String, String> entry : statusMap.entrySet()) {
            String name = entry.getKey();
            String status = entry.getValue();
            String rank = StaffCheckerMod.STAFF_MAP.get(name);
            String[] data = {name, rank};

            switch (status) {
                case "Online":
                    online.add(data);
                    break;
                case "Vanished":
                    vanished.add(data);
                    break;
                default:
                    offline.add(data);
                    break;
            }
        }

        // Layout calculations
        int panelWidth = Math.min(200, (width - 60) / 3);
        int totalWidth = panelWidth * 3 + 20; // 10px gap between panels
        int startX = (width - totalWidth) / 2;

        // Title (bold)
        int titleY = 20;
        drawCenteredString(fontRendererObj, "\u00A7lStaff Checker",
                width / 2, titleY, TITLE_COLOR);

        // Subtitle with counts
        String subtitle = "\u00A7a" + tracker.getOnlineCount() + " Online  \u00A7d" +
                tracker.getVanishedCount() + " Vanished  \u00A7c" + tracker.getOfflineCount() + " Offline";
        drawCenteredString(fontRendererObj, subtitle, width / 2, titleY + 14, RANK_COLOR);

        int panelTop = titleY + 35;

        // Draw 3 columns
        drawColumn(startX, panelTop, panelWidth, "\u00A7a\u25CF Online", online, ONLINE_COLOR, ONLINE_GLOW);
        drawColumn(startX + panelWidth + 10, panelTop, panelWidth, "\u00A7d\u25CF Vanished", vanished, VANISHED_COLOR, VANISHED_GLOW);
        drawColumn(startX + (panelWidth + 10) * 2, panelTop, panelWidth, "\u00A7c\u25CF Offline", offline, OFFLINE_COLOR, OFFLINE_GLOW);

        // Footer
        drawCenteredString(fontRendererObj, "\u00A77Press \u00A7fESC\u00A77 to close",
                width / 2, height - 15, 0xFF777777);

        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    /**
     * Draws a column panel with header and player entries.
     */
    private void drawColumn(int x, int y, int columnWidth, String title,
                            List<String[]> players, int accentColor, int glowColor) {
        int entryHeight = 28;
        int headerHeight = 24;
        int totalHeight = headerHeight + (Math.max(players.size(), 1) * entryHeight) + 10;

        // Panel background
        drawRect(x, y, x + columnWidth, y + totalHeight, PANEL_COLOR);

        // Top accent border (2px colored line)
        drawRect(x, y, x + columnWidth, y + 2, accentColor);

        // Header background
        drawRect(x, y + 2, x + columnWidth, y + 2 + headerHeight, HEADER_BG);
        drawCenteredString(fontRendererObj, title, x + columnWidth / 2, y + 9, TITLE_COLOR);

        // Player entries
        int entryY = y + 2 + headerHeight + 4;

        if (players.isEmpty()) {
            drawCenteredString(fontRendererObj, "\u00A78None", x + columnWidth / 2, entryY + 6, 0xFF555555);
        } else {
            for (String[] player : players) {
                // Entry background with subtle glow
                drawRect(x + 4, entryY, x + columnWidth - 4, entryY + entryHeight - 4, glowColor);

                // Player name (white, with shadow)
                fontRendererObj.drawStringWithShadow(player[0], x + 10, entryY + 3, TITLE_COLOR);

                // Rank below name (gray, with shadow)
                fontRendererObj.drawStringWithShadow(player[1], x + 10, entryY + 13, RANK_COLOR);

                // Status dot on the right
                drawRect(x + columnWidth - 14, entryY + 8, x + columnWidth - 8, entryY + 14, accentColor);

                entryY += entryHeight;
            }
        }

        // Bottom border
        drawRect(x, y + totalHeight - 1, x + columnWidth, y + totalHeight, BORDER_COLOR);
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false; // Don't pause - keep tracking while GUI is open
    }
}
