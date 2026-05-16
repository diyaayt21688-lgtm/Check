const { spawn } = require('child_process');
const path = require('path');

console.log('🚀 Starting all bots...\n');

// Start bot4.js (Staff Tracker)
const bot4 = spawn('node', ['bot4.js'], {
    cwd: __dirname,
    stdio: 'inherit',
    shell: true
});

// Start koth_schedule.js (KOTH Schedule)
const koth = spawn('node', ['koth_schedule.js'], {
    cwd: __dirname,
    stdio: 'inherit',
    shell: true
});

bot4.on('error', (err) => console.error('[BOT4] Error:', err));
koth.on('error', (err) => console.error('[KOTH] Error:', err));

bot4.on('close', (code) => console.log(`[BOT4] Exited with code ${code}`));
koth.on('close', (code) => console.log(`[KOTH] Exited with code ${code}`));

// Handle Ctrl+C to kill both
process.on('SIGINT', () => {
    console.log('\n🛑 Stopping all bots...');
    bot4.kill();
    koth.kill();
    process.exit();
});
