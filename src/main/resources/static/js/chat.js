// LINKUP Chat - User and conversation management

const $ = (id) => document.getElementById(id);

let currentUser = null;
let users = [];
let groups = [];
let selectedChat = null;

const messages = new Map();

// Local preview only. Disabled when hosted on the server.
const previewMode = location.protocol === "file:";

async function api(path, options = {}) {
    const response = await fetch(path, {
        ...options,
        credentials: "same-origin",
        headers: {
            "Content-Type": "application/json",
            ...options.headers
        }
    });

    if (response.status === 401) {
        location.replace("index.html");
        throw new Error("Session expired.");
    }

    if (!response.ok) {
        const data = await response.json().catch(() => ({}));
        throw new Error(data.message || "Request failed.");
    }

    const text = await response.text();
    return text ? JSON.parse(text) : null;
}

async function initialize() {
    try {
        if (previewMode) {
            currentUser = { id: 1, username: "Demo User" };

            users = [
                { id: 2, username: "Member 1" },
                { id: 3, username: "Member 2" },
                { id: 4, username: "Member 3" }
            ];

            groups = [
                { id: 1, name: "LINKUP Team" }
            ];

            setStatus("Local preview - No server", false);
        } else {
            currentUser = await api("/api/me");
            await loadConversations();
        }

        $("currentUser").textContent = currentUser.username;
        renderConversations();

    } catch (error) {
        $("chatError").textContent = error.message;
    }
}

async function loadConversations() {
    users = await api("/api/users");
    groups = await api("/api/groups");

    users = users.filter(user =>
        String(user.id) !== String(currentUser.id)
    );

    renderConversations();
}

function renderConversations() {
    $("usersList").replaceChildren();
    $("groupsList").replaceChildren();

    users.forEach(user => {
        addConversation(
            $("usersList"),
            "private",
            user.id,
            user.username
        );
    });

    groups.forEach(group => {
        addConversation(
            $("groupsList"),
            "group",
            group.id,
            group.name
        );
    });
}

function addConversation(container, type, id, name) {
    const button = document.createElement("button");

    button.type = "button";
    button.className = "conversation-item";
    button.textContent = name;

    if (selectedChat &&
        selectedChat.type === type &&
        selectedChat.id === id) {
        button.classList.add("active");
    }

    button.addEventListener("click", () => {
        selectedChat = { type, id, name };

        $("conversationTitle").textContent = name;

        document.querySelector(".chat-app")
            .classList.add("conversation-open");

        renderConversations();
        renderMessages();
    });

    container.appendChild(button);
}

function conversationKey(message) {
    if (message.groupId != null) {
        return "group:" + message.groupId;
    }

    const otherUser =
        String(message.senderId) === String(currentUser.id)
            ? message.recipientId
            : message.senderId;

    return "private:" + otherUser;
}

function renderMessages() {
    const container = $("messages");
    container.replaceChildren();

    if (!selectedChat) return;

    $("messageInput").disabled = false;
    $("sendButton").disabled = false;

    const key = selectedChat.type + ":" + selectedChat.id;

    const chatMessages = Array.from(messages.values())
        .filter(message => conversationKey(message) === key)
        .sort((a, b) => a.id - b.id);

    if (chatMessages.length === 0) {
        const empty = document.createElement("p");
        empty.className = "empty-state";
        empty.textContent = "No messages yet.";
        container.appendChild(empty);
        return;
    }

    chatMessages.forEach(message => {
        const bubble = document.createElement("div");

        const outgoing =
            String(message.senderId) === String(currentUser.id);

        bubble.className = "message " +
            (outgoing ? "outgoing" : "incoming");

        if (!outgoing && selectedChat.type === "group") {
            const sender = document.createElement("span");
            sender.className = "message-sender";

            const user = users.find(u =>
                String(u.id) === String(message.senderId)
            );

            sender.textContent = user ? user.username : "User";
            bubble.appendChild(sender);
        }

        const content = document.createElement("div");
        content.textContent = message.content;
        bubble.appendChild(content);

        const time = document.createElement("span");
        time.className = "message-time";

        time.textContent = new Date(message.createdAt)
            .toLocaleTimeString([], {
                hour: "2-digit",
                minute: "2-digit"
            });

        bubble.appendChild(time);
        container.appendChild(bubble);
    });

    container.scrollTop = container.scrollHeight;
}

function setStatus(text, online) {
    $("connectionStatus").textContent = text;
    $("connectionStatus").className =
        online ? "online" : "offline";
}

$("backButton").addEventListener("click", () => {
    document.querySelector(".chat-app")
        .classList.remove("conversation-open");
});

window.addEventListener("DOMContentLoaded", async () => {
    await initialize();

    if (currentUser && !previewMode) {
        loadPending();
        updatePendingStatus();
        startConnection();
    }
});

// Temporary local message testing

let previewMessageId = 0;

$("messageForm").addEventListener("submit", (event) => {
    event.preventDefault();

    const content = $("messageInput").value.trim();

    if (!content || !selectedChat || !currentUser) return;

    if (previewMode) {
        const message = {
            id: ++previewMessageId,
            senderId: currentUser.id,
            recipientId: selectedChat.type === "private"
                ? selectedChat.id : null,
            groupId: selectedChat.type === "group"
                ? selectedChat.id : null,
            content: content,
            createdAt: new Date().toISOString()
        };

        messages.set(message.id, message);

        $("messageInput").value = "";
        renderMessages();

    } else {
        queueMessage(content);
    }
});

// Group creation

$("createGroup").addEventListener("click", () => {
    if (!currentUser) return;

    $("groupName").value = "";
    $("groupError").textContent = "";

    const container = $("memberSelection");
    container.replaceChildren();

    users.forEach(user => {
        const label = document.createElement("label");
        const checkbox = document.createElement("input");

        checkbox.type = "checkbox";
        checkbox.value = user.id;

        label.appendChild(checkbox);
        label.appendChild(
            document.createTextNode(user.username)
        );

        container.appendChild(label);
    });

    $("groupDialog").showModal();
});

$("cancelGroup").addEventListener("click", () => {
    $("groupDialog").close();
});

$("groupForm").addEventListener("submit", async (event) => {
    event.preventDefault();

    const name = $("groupName").value.trim();

    const memberIds = Array.from(
        $("memberSelection").querySelectorAll("input:checked")
    ).map(input => Number(input.value));

    if (!name || memberIds.length === 0) {
        $("groupError").textContent =
            "Enter a group name and select at least one member.";
        return;
    }

    const submit = event.submitter;
    submit.disabled = true;

    try {
        if (previewMode) {
            const id = Math.max(
                0, ...groups.map(group => group.id)
            ) + 1;

            groups.push({ id, name, memberIds });

        } else {
            await api("/api/groups", {
                method: "POST",
                body: JSON.stringify({ name, memberIds })
            });

            await loadConversations();
        }

        renderConversations();
        $("groupDialog").close();

    } catch (error) {
        $("groupError").textContent = error.message;

    } finally {
        submit.disabled = false;
    }
});

// Logout

$("logoutButton").addEventListener("click", async () => {
    try {
        if (!previewMode) {
            await api("/api/logout", {
                method: "POST"
            });
        }

        location.replace("index.html");

    } catch (error) {
        $("chatError").textContent = error.message;
    }
});


// LINKUP - Connection management

let socket = null;
let pollingTimer = null;
let reconnectTimer = null;
let syncTimeout = null;

let cursor = 0;
let reconnectDelay = 1000;
let connectionGeneration = 0;
let transportReady = false;

// Deduplicate messages using their server-generated ID

function acceptMessage(message) {
    messages.set(message.id, message);
}

// Process synchronized message history

function processSync(records) {
    if (!Array.isArray(records)) {
        throw new Error("Invalid synchronization response.");
    }

    records.sort((a, b) => a.id - b.id);

    records.forEach(message => {
        acceptMessage(message);
        cursor = Math.max(cursor, message.id);
    });

    renderMessages();
}

// Stop the current connection

function stopConnection() {
    sendingMessages.clear();
    connectionGeneration++;
    transportReady = false;

    clearTimeout(pollingTimer);
    clearTimeout(reconnectTimer);
    clearTimeout(syncTimeout);

    if (socket) {
        const oldSocket = socket;
        socket = null;
        oldSocket.close();
    }
}

// Start the selected application-layer protocol

function startConnection() {
    if (previewMode || !currentUser) return;

    stopConnection();

    const generation = connectionGeneration;

    if ($("protocolSelect").value === "http") {
        pollHTTP(generation);
    } else {
        connectWebSocket(generation);
    }
}


// HTTP polling

async function pollHTTP(generation) {
    if (generation !== connectionGeneration) return;

    try {
        const records = await Network.syncHTTP(cursor);

        if (generation !== connectionGeneration) return;

        processSync(records);

        transportReady = true;
        setStatus("Connected - HTTP polling", true);

    } catch (error) {
        if (generation !== connectionGeneration) return;

        transportReady = false;
        setStatus("HTTP disconnected - Retrying", false);
    }

    if (generation === connectionGeneration) {
        pollingTimer = setTimeout(
            () => pollHTTP(generation), 1000
        );
    }
}


// WebSocket connection

function connectWebSocket(generation) {
    if (generation !== connectionGeneration) return;

    setStatus("Connecting - WebSocket", false);

    const ws = new WebSocket(Network.socketURL());
    socket = ws;

    ws.onopen = () => {
        if (generation !== connectionGeneration) return;

        setStatus("Synchronizing messages...", false);

        Network.syncWebSocket(ws, cursor);

        syncTimeout = setTimeout(() => {
            if (!transportReady && socket === ws) {
                ws.close();
            }
        }, 10000);
    };

    ws.onmessage = (event) => {
        if (generation !== connectionGeneration) return;

        try {
            const frame = JSON.parse(event.data);

            switch (frame.type) {

                case "message":
                    acceptMessage(frame.payload);
                    renderMessages();
                    break;

                case "syncResult":
                    processSync(frame.payload);
                    clearTimeout(syncTimeout);

                    reconnectDelay = 1000;
                    transportReady = true;

                    setStatus("Connected - WebSocket", true);
                    break;

                case "ack":
                    acknowledgeMessage(
                        frame.payload.clientMessageId
                    );
                    updatePendingStatus();
                    break;

                case "error":
                    $("chatError").textContent =
                        frame.message || "Server error.";
                    break;
            }

        } catch (error) {
            $("chatError").textContent =
                "Invalid server response.";
        }
    };

    ws.onclose = () => {
        if (generation !== connectionGeneration) return;

        clearTimeout(syncTimeout);

        socket = null;
        transportReady = false;

        setStatus("Disconnected - Reconnecting", false);

        reconnectTimer = setTimeout(() => {
            connectWebSocket(generation);
        }, reconnectDelay);

        reconnectDelay = Math.min(
            reconnectDelay * 2, 15000
        );
    };

    ws.onerror = () => {
        if (generation !== connectionGeneration) return;

        setStatus("WebSocket connection error", false);
        ws.close();
    };
}


// Protocol switching

$("protocolSelect").addEventListener("change", () => {
    if (previewMode) {
        setStatus(
            "Local preview - " +
            $("protocolSelect").value +
            " selected",
            false
        );

        return;
    }

    reconnectDelay = 1000;
    startConnection();
});


// Network availability

window.addEventListener("online", () => {
    reconnectDelay = 1000;
    startConnection();
});

window.addEventListener("offline", () => {
    if (previewMode) return;

    stopConnection();
    setStatus("Offline", false);
});

window.addEventListener("pagehide", stopConnection);

window.addEventListener("pageshow", (event) => {
    if (event.persisted) startConnection();
});


// LINKUP - Reliable message transmission

let pendingMessages = [];
const sendingMessages = new Set();


// F03 FIX:
// Prevent pending messages from being sent under a different login.

async function verifyCurrentSession() {
    const authenticatedUser = await api("/api/me");

    if (!authenticatedUser ||
        String(authenticatedUser.id) !== String(currentUser.id)) {

        stopConnection();
        location.replace("index.html");

        return false;
    }

    return true;
}


// Store pending messages separately for each user

function pendingStorageKey() {
    return "linkup_pending_" + currentUser.id;
}

function savePending() {
    localStorage.setItem(
        pendingStorageKey(),
        JSON.stringify(pendingMessages)
    );
}

function loadPending() {
    try {
        pendingMessages = JSON.parse(
            localStorage.getItem(pendingStorageKey()) || "[]"
        );

    } catch (error) {
        pendingMessages = [];
    }
}


// Remove acknowledged messages from the pending queue

function acknowledgeMessage(clientMessageId) {
    pendingMessages = pendingMessages.filter(
        message => message.clientMessageId !== clientMessageId
    );

    sendingMessages.delete(clientMessageId);
    savePending();
}


// Queue a message using a unique client-generated UUID

async function queueMessage(content) {
    const message = {
        clientMessageId: Network.generateUUID(),
        content: content
    };

    if (selectedChat.type === "private") {
        message.recipientId = selectedChat.id;
    } else {
        message.groupId = selectedChat.id;
    }

    pendingMessages.push(message);

    try {
        savePending();

    } catch (error) {
        pendingMessages.pop();

        $("chatError").textContent =
            "Unable to save pending message.";

        return;
    }

    $("messageInput").value = "";

    updatePendingStatus();
    await retryPending();
}


// Send or retry pending messages

async function retryPending() {
    if (previewMode || !currentUser || !transportReady) {
        return;
    }

    if (pendingMessages.length === 0) {
        return;
    }

    // F03 FIX: Verify the current authenticated user
    // before transmitting pending messages.

    const verifiedGeneration = connectionGeneration;

    try {
        if (!(await verifyCurrentSession())) {
            return;
        }

    } catch (error) {
        return;
    }

    // Ensure the connection did not change during verification.

    if (verifiedGeneration !== connectionGeneration ||
        !transportReady) {
        return;
    }

    const generation = connectionGeneration;

    for (const message of [...pendingMessages]) {

        if (generation !== connectionGeneration ||
            !transportReady) {
            return;
        }

        const uuid = message.clientMessageId;

        if (sendingMessages.has(uuid)) continue;

        sendingMessages.add(uuid);

        try {
            if ($("protocolSelect").value === "http") {

                const stored = await Network.sendHTTP(message);

                acceptMessage(stored);
                acknowledgeMessage(uuid);
                renderMessages();

            } else if (socket &&
                       socket.readyState === WebSocket.OPEN) {

                Network.sendWebSocket(socket, message);

                // Retry if acknowledgment is lost.
                setTimeout(() => {
                    sendingMessages.delete(uuid);
                }, 5000);

            } else {
                sendingMessages.delete(uuid);
            }

        } catch (error) {

            sendingMessages.delete(uuid);

            $("chatError").textContent =
                "Message pending - Will retry.";
        }
    }

    updatePendingStatus();
}


// Display the number of messages awaiting acknowledgment

function updatePendingStatus() {
    if (pendingMessages.length > 0) {

        $("chatError").textContent =
            pendingMessages.length +
            " message(s) awaiting server acknowledgment.";

    } else {
        $("chatError").textContent = "";
    }
}


// Retry unacknowledged messages automatically.

setInterval(() => {
    if (!previewMode && currentUser && transportReady) {
        retryPending();
    }
}, 1000);
