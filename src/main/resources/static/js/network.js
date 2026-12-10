
// LINKUP - Networking utilities

const Network = {

    // Generate a unique ID for every logical message.
    // Supports local Wi-Fi connections over plain HTTP.
    generateUUID() {
        if (typeof crypto.randomUUID === "function") {
            return crypto.randomUUID();
        }

        const bytes = crypto.getRandomValues(
            new Uint8Array(16)
        );

        bytes[6] = (bytes[6] & 0x0f) | 0x40;
        bytes[8] = (bytes[8] & 0x3f) | 0x80;

        const hex = Array.from(bytes, byte =>
            byte.toString(16).padStart(2, "0")
        ).join("");

        return [
            hex.slice(0, 8),
            hex.slice(8, 12),
            hex.slice(12, 16),
            hex.slice(16, 20),
            hex.slice(20)
        ].join("-");
    },

    // HTTP message transmission
    async sendHTTP(message) {
        return api("/api/messages", {
            method: "POST",
            body: JSON.stringify(message)
        });
    },

    // Retrieve missed messages
    async syncHTTP(after) {
        return api("/api/messages?after=" + after);
    },

    // WebSocket server address
    socketURL() {
        const protocol =
            location.protocol === "https:" ? "wss:" : "ws:";

        return protocol + "//" + location.host + "/ws";
    },

    // WebSocket message encapsulation
    sendWebSocket(socket, message) {
        socket.send(JSON.stringify({
            type: "send",
            payload: message
        }));
    },

    // WebSocket synchronization request
    syncWebSocket(socket, after) {
        socket.send(JSON.stringify({
            type: "sync",
            after: after
        }));
    }
};
