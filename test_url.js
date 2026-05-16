const { tunnelmole } = require('tunnelmole');

(async () => {
    try {
        const url = await tunnelmole({ port: 3000 });
        console.log('Generated URL:', url);
        process.exit(0);
    } catch (e) {
        console.error(e);
        process.exit(1);
    }
})();
