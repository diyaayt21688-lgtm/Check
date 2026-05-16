require('dotenv').config();
const { Client, GatewayIntentBits, EmbedBuilder } = require('discord.js');

const client = new Client({
    intents: [
        GatewayIntentBits.Guilds,
        GatewayIntentBits.GuildMessages
    ]
});

const KOTH_CHANNEL_ID = '1469077992511770866';

// KOTH times (24-hour format for easier calculation)
const KOTH_HOURS = [0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 20, 21, 22, 23];

/**
 * Get the KOTH location (UP or DOWN) based on the hour.
 * Pattern: Every 2 hours it alternates between DOWN and UP
 * Hours 0-1: DOWN, Hours 2-3: UP, Hours 4-5: DOWN, etc.
 */
function getKothLocation(hour) {
    // Pattern: 2-3AM=DOWN, 4-5AM=UP, 6-7AM=DOWN, etc.
    const cycle = Math.floor(hour / 2);
    return cycle % 2 === 1 ? 'DOWN' : 'UP';
}

/**
 * Get Unix timestamp for a specific hour from now
 * Special case: 4 PM (hour 16) starts at 15:50
 */
function getUnixTimestamp(hoursFromNow) {
    const now = new Date();
    const target = new Date(now);
    target.setMinutes(0, 0, 0); // Set to top of the hour
    target.setHours(now.getHours() + hoursFromNow);

    // Special case: 4 PM KOTH starts at 15:50
    if (target.getHours() === 16) {
        target.setHours(15, 50, 0, 0);
    }

    return Math.floor(target.getTime() / 1000);
}

/**
 * Build the KOTH schedule embed with Discord timestamps
 */
function buildKothEmbed() {
    const now = new Date();
    const currentHour = now.getHours();
    const currentMinutes = now.getMinutes();

    // If more than 10 minutes past the hour, shift focus to next KOTH
    const offset = currentMinutes >= 10 ? 1 : 0;

    // Build schedule string
    let scheduleText = '';

    // Show next 8 KOTH times
    for (let i = offset; i < 8 + offset; i++) {
        const hour = (currentHour + i) % 24;
        const location = getKothLocation(hour);
        const timestamp = getUnixTimestamp(i);
        const locationEmoji = location === 'UP' ? '⬆️' : '⬇️';
        const isNext = i === offset ? ' **← NEXT**' : '';

        // Discord timestamp format: <t:UNIX:t> shows time in user's local timezone
        scheduleText += `${locationEmoji} <t:${timestamp}:t> - KOTH **${location}**${isNext}\n`;
    }

    // Add pattern explanation
    const patternInfo = `\n **Pattern:** Every 2 hours the location changes\n` +
        `⬇️ DOWN → ⬆️ UP → ⬇️ DOWN → ⬆️ UP...`;

    const embed = new EmbedBuilder()
        .setTitle('KOTH Schedule')
        .setDescription(` **SMOKING TAYLOR ALL DAY ALL NIGHT**\n\n${scheduleText}${patternInfo}`)
        .setColor(0xFF6B00)
        .setFooter({ text: 'Fuck Taylor' })
        .setTimestamp();

    return embed;
}

// Store reference to the schedule message (to edit it)
let scheduleMsg = null;

/**
 * Initialize or update the schedule embed message
 */
async function initScheduleMessage() {
    try {
        const channel = await client.channels.fetch(KOTH_CHANNEL_ID);
        if (!channel) {
            console.error('[KOTH] Channel not found!');
            return;
        }

        // Look for existing message from the bot
        const messages = await channel.messages.fetch({ limit: 20 });
        const existingMsg = messages.find(m =>
            m.author.id === client.user.id &&
            m.embeds.length > 0 &&
            m.embeds[0].title === 'KOTH Schedule'
        );

        const embed = buildKothEmbed();

        if (existingMsg) {
            // Edit existing message
            scheduleMsg = await existingMsg.edit({ embeds: [embed] });
            console.log('[KOTH] Found and updated existing schedule message');
        } else {
            // Send new message (no ping for schedule, just the embed)
            scheduleMsg = await channel.send({ embeds: [embed] });
            console.log('[KOTH] Sent new schedule message');
        }
    } catch (error) {
        console.error('[KOTH] Failed to init schedule message:', error);
    }
}

/**
 * Update the schedule embed
 */
async function updateScheduleMessage() {
    if (!scheduleMsg) return;

    try {
        const embed = buildKothEmbed();
        await scheduleMsg.edit({ embeds: [embed] });
        console.log('[KOTH] Schedule updated');
    } catch (error) {
        console.error('[KOTH] Failed to update schedule:', error);
    }
}

/**
 * Send hourly KOTH ping (deletes after 5 minutes)
 */
async function sendKothPing() {
    try {
        const channel = client.channels.cache.get(KOTH_CHANNEL_ID);
        if (!channel) {
            console.error('[KOTH] Channel not found!');
            return;
        }

        const now = new Date();
        const location = getKothLocation(now.getHours());

        // Send ping message
        const pingMsg = await channel.send({
            content: `@everyone **Join for koth niggas** Location: **${location}**`
        });

        console.log(`[KOTH] Ping sent at ${now.toLocaleTimeString()}`);

        // Delete after 5 minutes (300000 ms)
        setTimeout(async () => {
            try {
                await pingMsg.delete();
                console.log('[KOTH] Ping message deleted');
            } catch (err) {
                console.error('[KOTH] Failed to delete ping:', err);
            }
        }, 300000);

        // Also update the schedule embed
        updateScheduleMessage();
    } catch (error) {
        console.error('[KOTH] Failed to send ping:', error);
    }
}

/**
 * Calculate ms until the next KOTH time
 * Returns { ms, hour } - ms until next KOTH and which hour it is
 * Ping is sent 2 minutes after KOTH starts
 */
function getNextKothTime() {
    const now = new Date();
    const currentHour = now.getHours();
    const currentMinutes = now.getMinutes();

    // Check if we need to handle 15:52 (4 PM special case - starts 15:50 + 2 min delay)
    if (currentHour === 15 && currentMinutes < 52) {
        // Next KOTH ping is at 15:52 (4 PM KOTH + 2 min)
        const next = new Date(now);
        next.setHours(15, 52, 0, 0);
        return { ms: next - now, hour: 16 };
    }

    // Normal case: next hour + 2 minutes
    const next = new Date(now);
    let nextHour = currentHour + 1;
    next.setHours(nextHour, 2, 0, 0); // 2 minutes after the hour

    return { ms: next - now, hour: nextHour % 24 };
}

/**
 * Schedule the next KOTH ping
 */
function scheduleNextPing() {
    const { ms, hour } = getNextKothTime();
    console.log(`[KOTH] Next ping in ${Math.round(ms / 60000)} minutes (hour ${hour})`);

    setTimeout(() => {
        sendKothPing();
        // Schedule the next one
        scheduleNextPing();
    }, ms);
}

/**
 * Start the hourly KOTH schedule
 */
function startKothSchedule() {
    // Initialize the schedule message (edits existing or creates new)
    initScheduleMessage();

    // Schedule the first ping
    scheduleNextPing();

    // Update schedule embed every 10 minutes to keep "NEXT" accurate
    setInterval(updateScheduleMessage, 600000);
}

client.once('ready', () => {
    console.log(`[KOTH] Bot Ready: ${client.user.tag}`);
    startKothSchedule();
});

client.login(process.env.DISCORD_TOKEN);
