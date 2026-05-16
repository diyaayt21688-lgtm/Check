const cloudflared = require('cloudflared');
console.log('Export keys:', Object.keys(cloudflared));
// Check if it has a 'tunnel' function
if (cloudflared.tunnel) {
    console.log('Has tunnel function');
    // Attempt to start a tunnel
    (async () => {
        try {
            const { url, connections } = cloudflared.tunnel({ '--url': 'http://localhost:3000' });
            console.log('Tunnel Object:', url);
            // It might be a promise depending on version? 
            // Docs says it returns an object with promises/emitters?
            // Actually wait, let's just log what we get.

            // Wait for URL?
            const actualUrl = await url;
            console.log('Resolved URL:', actualUrl);
            process.exit(0);
        } catch (e) {
            console.error(e);
            process.exit(1);
        }
    })();
} else {
    // Maybe it's a binary path?
    console.log('Value:', cloudflared);
}
