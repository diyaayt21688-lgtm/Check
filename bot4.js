require('dotenv').config();
const mineflayer = require('mineflayer');
const express = require('express');
const path = require('path');
const { Client, GatewayIntentBits, EmbedBuilder, Events, ActionRowBuilder, ButtonBuilder, ButtonStyle } = require('discord.js');

const app = express();
const port = 3000;

// 1. DATA CONFIG
const PLAYER_DATA = {
    "Sackboiii": "Owner", "Kyllian": "Manager", "Squirrelyy": "Manager",
    "Maverick_8622": "Administrator", "PorkPro": "Sr. Moderator", "xPhalanxed_": "Sr. Moderator",
    "ArtificialGoat": "Moderator", "ID888": "Moderator", "Keninet": "Moderator", "hype999": "Moderator",
    "timewatch": "Moderator", "CapnSammeh": "Helper", "VerifiedArtist": "Helper", "KubusHeld": "Helper",
    "Headed": "SS Verified", "Loading": "Headed's ALT"
};
const TARGET_LOWS = Object.keys(PLAYER_DATA).map(n => n.toLowerCase());
let vanishedPlayers = new Set();
let mcBot = null;
let isManualRelog = false;
let lastProbeTime = new Map(); // Track when we last probed each player
let probeInterval = null; // Store interval for cleanup
let processingJoins = new Set(); // Track players currently being processed for join events

// 2. DISCORD INITIALIZATION (Fixed for v25 environment)
const client = new Client({
    intents: [
        GatewayIntentBits.Guilds,
        GatewayIntentBits.GuildMessages
    ]
});

// 2.5 CONSOLE REDIRECTION (New)
const CONSOLE_CHANNEL_ID = '1467559571047321642';
const LOGIN_LOG_CHANNEL_ID = '1466198795955208202';
const logBuffer = [];
const originalLog = console.log;
const originalError = console.error;

// Deduplication state
let lastLogMsg = null;
let lastLogCount = 0;

function hookConsole() {
    const processLog = (args, prefix = '') => {
        try {
            const msg = prefix + args.map(a => (typeof a === 'object' ? JSON.stringify(a) : String(a))).join(' ');

            if (msg === lastLogMsg) {
                lastLogCount++;
                return;
            }

            // Flush previous duplicates if any
            if (lastLogCount > 0) {
                logBuffer.push(`... [Repeated ${lastLogCount} times] ...`);
                lastLogCount = 0;
            }

            lastLogMsg = msg;
            logBuffer.push(msg);

            // Buffer cap to prevent OOM
            if (logBuffer.length > 500) {
                logBuffer.splice(0, logBuffer.length - 500); // Keep last 500
                logBuffer[0] = '... [Buffer Truncated via Log Cap] ...';
            }
        } catch (e) {
            // Safety catch
        }
    };

    console.log = (...args) => {
        originalLog.apply(console, args);
        processLog(args);
    };

    console.error = (...args) => {
        originalError.apply(console, args);
        processLog(args, '[ERROR] ');
    };

    // Flush logs to Discord every 2 seconds
    setInterval(async () => {
        if (!client.isReady()) return; // Don't flush if not ready

        // If there are pending duplicates and no new logs for a bit, flush them
        if (lastLogCount > 0 && Date.now() % 4000 < 2000) { // Check periodically or just flush if idle? 
            // Logic simplified: just flush duplicates if we are flushing anyway or if enough time passed?
            // For now, let's flush duplicates only when new log comes or specialized check?
            // Actually, the previous logic was: flush if buffer has items.
            // If only duplicates exist, buffer is empty.
            // We need to flush duplicate count if the stream stops.
        }

        // Force flush of duplicates if no new logs come for a while? 
        // For simplicity, let's just leave duplicates pending until next log or force push here?
        // Let's force push if count > 0.
        if (lastLogCount > 0) {
            // We can't know if it's "done" repeating, but we can flush periodically?
            // No, that would break "Repeated X times".
            // Let's only flush if we have other logs?
            // Actually, if the spam stops, we want to know total.
            // Let's not overcomplicate: standard behaviour is flush on NEW log.
            // But if spam causes crash, we want to see it.
        }

        if (!logBuffer.length) return;

        const channel = client.channels.cache.get(CONSOLE_CHANNEL_ID);
        if (!channel) return;

        // Process message chunks
        let chunk = '';
        while (logBuffer.length > 0) {
            const line = logBuffer.shift();
            // safety check for too long lines
            if (line.length > 1900) {
                await channel.send(`\`\`\`js\n${line.substring(0, 1900)}...\n\`\`\``).catch(() => { });
                continue;
            }

            if (chunk.length + line.length + 10 > 1900) {
                await channel.send(`\`\`\`js\n${chunk}\n\`\`\``).catch(() => { });
                chunk = '';
            }
            chunk += line + '\n';
        }

        if (chunk.length > 0) {
            await channel.send(`\`\`\`js\n${chunk}\n\`\`\``).catch(() => { });
        }
    }, 2000);
}

// Start hooking immediately
hookConsole();

// 3. LOGGING SYSTEM
function sendLog(name, type) {
    const colors = { join: 0x2ecc71, joined: 0x2ecc71, vanish: 0x9b59b6, offline: 0xe74c3c };
    const emojis = { join: '📥', joined: '📥', vanish: '🟣', offline: '🔴' };
    const labels = { join: 'Online', joined: 'Online', vanish: 'Vanished', offline: 'Offline' };

    const unixTimestamp = Math.floor(Date.now() / 1000);
    const emoji = emojis[type] || '⚪';
    const label = labels[type] || type;

    // Send a single embed to the activity log channel
    client.channels.fetch(LOGIN_LOG_CHANNEL_ID)
        .then(loginChannel => {
            const embed = new EmbedBuilder()
                .setTitle(`${emoji} ${label}`)
                .setDescription(`**${name}** (${PLAYER_DATA[name] || 'Staff'})`)
                .addFields({ name: 'Time', value: `<t:${unixTimestamp}:F>`, inline: true })
                .setColor(colors[type] || 0x34495e)
                .setTimestamp();
            loginChannel.send({ embeds: [embed] })
                .catch(err => console.error(`[ACTIVITY LOG] Failed to send embed:`, err.message));
        })
        .catch(err => console.error(`[ACTIVITY LOG] Failed to fetch channel:`, err.message));

    updateDashboard();
}

// 4. MINECRAFT PROBE (Improved to handle auto-vanish)
function probeVanishedPlayers() {
    if (!mcBot) return;
    const now = Date.now();

    vanishedPlayers.forEach(playerLower => {
        const lastProbe = lastProbeTime.get(playerLower) || 0;
        // Only probe if we haven't checked in the last 30 seconds
        if (now - lastProbe > 30000) {
            const realName = Object.keys(PLAYER_DATA).find(k => k.toLowerCase() === playerLower);
            if (realName && mcBot) {
                mcBot.chat(`/ msg ${realName}.`);
                lastProbeTime.set(playerLower, now);
                // console.log(`[PROBE] Checking if ${realName} is still online...`);
            }
        }
    });
}

function createMCBot() {
    // PREVENT FALSE 'LEFT' EVENTS ON RESTART
    if (mcBot) {
        mcBot.removeAllListeners(); // IMPORTANT: Stop listening to events before quitting
        mcBot.quit();
    }

    mcBot = mineflayer.createBot({ host: process.env.SERVER_IP, auth: 'microsoft', version: '1.8.9', hideErrors: true });

    // Handle bot errors to prevent crashing the process
    mcBot.on('error', (err) => {
        console.error(`[MC BOT ERROR] ${err.code || err.message}`);
        // If it's a connection error, let 'end' handle the reconnect logic
    });

    // Clear old probe interval and processing sets
    if (probeInterval) clearInterval(probeInterval);
    processingJoins.clear(); // Clear processing set on reconnect

    // Handle the "Probing" response to move users to Offline
    mcBot.on('message', (json) => {
        const msg = json.toString();
        const msgLower = msg.toLowerCase();

        // Log ALL messages that might contain player names (for debugging)
        TARGET_LOWS.forEach(target => {
            if (msgLower.includes(target)) {
                // console.log(`[SERVER MSG]Message about ${target}: "${msg}"`);
            }
        });

        if (msgLower.includes("player not found") || msgLower.includes("is not online") || msgLower.includes("couldn't find") || msgLower.includes("not found") || msgLower.includes("offline")) {
            TARGET_LOWS.forEach(target => {
                if (msgLower.includes(target) && vanishedPlayers.has(target)) {
                    vanishedPlayers.delete(target);
                    const realName = Object.keys(PLAYER_DATA).find(k => k.toLowerCase() === target);
                    console.log(`[OFFLINE DETECTED]${realName} is truly offline`);
                    sendLog(realName, 'offline');
                }
            });
        }
    });

    mcBot.on('playerLeft', (player) => {
        const lower = player.username.toLowerCase();
        if (TARGET_LOWS.includes(lower)) {
            // Assume vanished (they might be auto-vanishing)
            if (!vanishedPlayers.has(lower)) {
                vanishedPlayers.add(lower);
                sendLog(player.username, 'vanished');
                console.log(`[VANISH] ${player.username} left tab list(possibly vanished)`);
            }
            // Probe immediately to check if offline
            setTimeout(() => {
                if (mcBot && vanishedPlayers.has(lower)) {
                    mcBot.chat(`/ msg ${player.username}.`);
                    lastProbeTime.set(lower, Date.now());
                }
            }, 2000);
        }
    });

    mcBot.on('playerJoined', (player) => {
        const lower = player.username.toLowerCase();
        if (TARGET_LOWS.includes(lower)) {
            // Prevent duplicate processing of the same join event
            if (processingJoins.has(lower)) {
                console.log(`[JOIN DUPLICATE] Ignoring duplicate join event for ${player.username}`);
                return;
            }

            processingJoins.add(lower);
            console.log(`[JOIN] ${player.username} appeared in tab list`);

            // We'll wait to see if they stay visible or vanish
            setTimeout(() => {
                if (mcBot && mcBot.players[player.username]) {
                    // Still visible after 3 seconds
                    const wasVanished = vanishedPlayers.has(lower);
                    vanishedPlayers.delete(lower);

                    // Only send join notification if they were previously vanished/offline
                    if (wasVanished) {
                        sendLog(player.username, 'joined');
                        console.log(`[ONLINE] ${player.username} is confirmed online`);
                    } else {
                        console.log(`[ALREADY ONLINE] ${player.username} was already tracked as online, skipping notification`);
                    }
                } else {
                    // They vanished - mark as vanished
                    if (!vanishedPlayers.has(lower)) {
                        vanishedPlayers.add(lower);
                        sendLog(player.username, 'vanished');
                        console.log(`[AUTO - VANISH] ${player.username} auto - vanished on join`);
                    }
                }
                // Remove from processing set after handling
                processingJoins.delete(lower);
            }, 3000);
        }
    });

    mcBot.once('spawn', () => {
        console.log('[BOT CONNECTED] Starting periodic probe system...');

        // Check all current players on every connection (first time or relog)
        setTimeout(() => {
            console.log('[CONNECTION CHECK] Scanning all staff members...');
            const currentTab = mcBot?.players ? Object.keys(mcBot.players).map(n => n.toLowerCase()) : [];

            // Just log tab list for debugging - don't modify vanishedPlayers on connection
            // This prevents falsely marking offline players as vanished

            // Force dashboard update immediately after state check
            setTimeout(() => {
                updateDashboard();
                // console.log('[CONNECTION CHECK] Dashboard updated');
            }, 100); // Small delay to ensure all states are set
        }, 200); // Wait just 200ms for tab list to stabilize

        // Initial probe after 5 seconds
        setTimeout(() => {
            console.log('[INITIAL PROBE] Checking all vanished players...');
            probeVanishedPlayers();
        }, 50000);

        // Periodic probe every 60 seconds
        probeInterval = setInterval(() => {
            // console.log('[PERIODIC PROBE] Checking vanished players...');
            probeVanishedPlayers();
        }, 60000);
    });

    mcBot.on('end', () => {
        if (probeInterval) {
            clearInterval(probeInterval);
            probeInterval = null;
        }
        if (!isManualRelog) {
            setTimeout(createMCBot, 55000);
        } else {
            isManualRelog = false; // Reset the flag
        }
    });
}

// 5. WEB SERVER ROUTES
app.get('/', (req, res) => res.sendFile(path.join(__dirname, 'index.html')));

app.get('/api/status', (req, res) => {
    if (!mcBot?.players) return res.json([]);
    const currentTab = Object.keys(mcBot.players).map(n => n.toLowerCase());
    const data = Object.keys(PLAYER_DATA).map(name => {
        const lower = name.toLowerCase();
        let status = "Offline";
        if (currentTab.includes(lower)) status = "Online";
        else if (vanishedPlayers.has(lower)) status = "Vanished";
        return { name, rank: PLAYER_DATA[name], status };
    });
    res.json(data);
});

// 5.5 DASHBOARD SETUP
let dashboardMsg = null;

async function updateDashboard() {
    // console.log(`[DEBUG] Updating Dashboard.Public URL: ${publicUrl}`);
    if (!dashboardMsg) return;

    const currentTab = mcBot?.players ? Object.keys(mcBot.players).map(n => n.toLowerCase()) : [];

    // Group players by status
    const online = [];
    const banished = []; // Vanished
    const offline = [];

    Object.keys(PLAYER_DATA).forEach(name => {
        const lower = name.toLowerCase();
        const rank = PLAYER_DATA[name];
        const entry = `• ** ${name} ** (${rank})`;

        if (currentTab.includes(lower)) online.push(entry);
        else if (vanishedPlayers.has(lower)) banished.push(entry);
        else offline.push(entry);
    });

    const row = new ActionRowBuilder()
        .addComponents(
            new ButtonBuilder()
                .setLabel('Open in Website')
                .setStyle(ButtonStyle.Link)
                .setURL(publicUrl),
            new ButtonBuilder()
                .setLabel('Refresh')
                .setStyle(ButtonStyle.Danger)
                .setCustomId('relog_bot')
        );

    const embed = new EmbedBuilder()
        .setTitle('Staff Checker')
        .setDescription('Staff.')
        .setColor(0x0099ff)
        .addFields(
            { name: '🟢 Online', value: online.length ? online.join('\n') : 'None', inline: true },
            { name: '🟣 Vanished', value: banished.length ? banished.join('\n') : 'None', inline: true },
            { name: '🔴 Offline', value: offline.length ? offline.join('\n') : 'None', inline: true }
        )
        .setTimestamp();

    try {
        await dashboardMsg.edit({ embeds: [embed], components: [row] });
    } catch (err) {
        console.error("Failed to update dashboard:", err);
    }
}

async function initDashboard() {
    try {
        const channel = await client.channels.fetch(process.env.DASHBOARD_CHANNEL_ID);
        if (!channel) return console.error("Dashboard channel not found!");

        // Check for existing messages from the bot
        const messages = await channel.messages.fetch({ limit: 10 });
        const existingMsg = messages.find(m => m.author.id === client.user.id);

        const row = new ActionRowBuilder().addComponents(
            new ButtonBuilder().setLabel('Open in Website').setStyle(ButtonStyle.Link).setURL(publicUrl),
            new ButtonBuilder().setLabel('Refresh').setStyle(ButtonStyle.Danger).setCustomId('relog_bot')
        );

        if (existingMsg) {
            dashboardMsg = existingMsg;
            console.log("Found existing dashboard message.");
            // Force update components to ensure button is there
            await dashboardMsg.edit({ components: [row] });
        } else {
            const embed = new EmbedBuilder().setTitle('Staff Status Dashboard').setDescription('Initializing...');
            dashboardMsg = await channel.send({ embeds: [embed], components: [row] });
            console.log("Sent new dashboard message.");
        }

        updateDashboard();
    } catch (error) {
        console.error("Error initializing dashboard:", error);
    }
}

client.on(Events.InteractionCreate, async interaction => {
    if (!interaction.isButton()) return;
    if (interaction.customId === 'relog_bot') {
        // Full reset: clear all saved state so the bot starts fresh
        vanishedPlayers.clear();
        lastProbeTime.clear();
        processingJoins.clear();
        isManualRelog = true; // Prevent 'end' event from scheduling a duplicate 55s reconnect

        createMCBot();
        await interaction.reply({ content: '🔄 Refreshing bot and resetting all player state...', ephemeral: true });
        console.log('[REFRESH] Manual refresh triggered. All player state cleared.');
    }
});

// 6. STARTUP & TUNNEL
const { spawn } = require('child_process');
let publicUrl = 'http://localhost:3000';

app.listen(port, async () => {
    console.log(`🌐 Dashboard live at http://localhost:${port}`);

    // Start Cloudflare Tunnel (Anonymous, No IP exposure)
    const cfPath = path.join(__dirname, 'node_modules', 'cloudflared', 'bin', 'cloudflared.exe');
    console.log(`🚀 Starting Cloudflare Tunnel from: ${cfPath}`);
    const tunnel = spawn(cfPath, ['tunnel', '--url', `http://localhost:${port}`]);

    tunnel.stdout.on('data', (data) => {
        // Cloudflare usually logs to stderr, but let's watch stdout too
        // console.log(`[CF STDOUT]: ${data}`);
    });

    tunnel.stderr.on('data', (data) => {
        const output = data.toString();
        // Match regex for trycloudflare.com
        const match = output.match(/https:\/\/[a-zA-Z0-9-]+\.trycloudflare\.com/);
        if (match) {
            publicUrl = match[0];
            console.log(`🌍 Public URL: ${publicUrl}`);
            if (client.isReady()) updateDashboard();
        }
    });

    tunnel.on('close', (code) => {
        console.log(`Tunnel process exited with code ${code}`);
    });
});

client.once(Events.ClientReady, () => {
    console.log(`🤖 Bot Ready: ${client.user.tag}`);
    initDashboard();
    createMCBot();
    setInterval(updateDashboard, 30000); // Update every 30s as backup
});
client.login(process.env.DISCORD_TOKEN);