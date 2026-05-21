const WebSocket = require('ws');
const crypto = require('crypto');

const PORT = process.env.PORT || 8080;
const wss = new WebSocket.Server({ port: PORT });

console.log(`WebSocket server started on port ${PORT}`);

// Game State
const players = {};
const bullets = {};

// Game loop constant
const TICK_RATE = 30; // Updates per second

wss.on('connection', (ws) => {
    const playerId = crypto.randomUUID();
    console.log(`Player connected: ${playerId}`);

    // Initialize player at a random position
    players[playerId] = {
        id: playerId,
        x: Math.random() * 800,
        y: Math.random() * 600,
        color: '#' + Math.floor(Math.random()*16777215).toString(16) // Random hex color
    };

    // Send init data back to the connected client
    ws.send(JSON.stringify({
        type: 'init',
        playerId: playerId,
        players: players
    }));

    ws.on('message', (message) => {
        try {
            const data = JSON.parse(message);
            if (data.type === 'move') {
                // Update player position
                if (players[playerId]) {
                    players[playerId].x = data.x;
                    players[playerId].y = data.y;
                }
            } else if (data.type === 'shoot') {
                // Create a bullet
                const bulletId = crypto.randomUUID();
                bullets[bulletId] = {
                    id: bulletId,
                    ownerId: playerId,
                    x: players[playerId].x,
                    y: players[playerId].y,
                    dx: data.dx, // Direction x
                    dy: data.dy  // Direction y
                };
            }
        } catch (e) {
            console.error("Invalid message received:", e);
        }
    });

    ws.on('close', () => {
        console.log(`Player disconnected: ${playerId}`);
        delete players[playerId];
        // Notify others
        broadcast({
            type: 'player_disconnect',
            playerId: playerId
        });
    });
});

function broadcast(data) {
    const message = JSON.stringify(data);
    wss.clients.forEach((client) => {
        if (client.readyState === WebSocket.OPEN) {
            client.send(message);
        }
    });
}

// Simple Game Loop
setInterval(() => {
    // Update bullet positions
    for (const [id, bullet] of Object.entries(bullets)) {
        bullet.x += bullet.dx * 10; // bullet speed
        bullet.y += bullet.dy * 10;

        // Remove bullets that go too far out of bounds to save memory
        if (bullet.x < -1000 || bullet.x > 2000 || bullet.y < -1000 || bullet.y > 2000) {
            delete bullets[id];
        }
    }

    // Broadcast state to everyone
    broadcast({
        type: 'update',
        players: players,
        bullets: bullets
    });
}, 1000 / TICK_RATE);
