
// LINKUP - Live monitoring dashboard

const $ = id => document.getElementById(id);

const previewMode = location.protocol === "file:";
const samples = [];

// Display server statistics
function updateMetrics(data) {
    $("activeSockets").textContent =
        data.activeSockets ?? "--";

    $("httpUsers").textContent =
        data.httpUsers ?? "--";

    $("acceptedMessages").textContent =
        data.acceptedMessages ?? "--";

    $("duplicateRetries").textContent =
        data.duplicateRetries ?? "--";

    const rate = data.messagesPerSecond;

    $("throughput").textContent =
        typeof rate === "number" && Number.isFinite(rate)
            ? rate.toFixed(2) : "--";

    if (typeof rate === "number" && Number.isFinite(rate)) {
        samples.push(rate);

        if (samples.length > 30) {
            samples.shift();
        }

        drawChart();
    }

    $("lastUpdate").textContent =
        "Last update: " + new Date().toLocaleTimeString();
}

// Draw throughput chart using HTML Canvas
function drawChart() {
    const canvas = $("throughputChart");
    const ctx = canvas.getContext("2d");

    const width = canvas.width;
    const height = canvas.height;
    const padding = 40;

    ctx.clearRect(0, 0, width, height);

    const maxValue = Math.max(1, ...samples);

    ctx.font = "14px Arial";

    // Draw grid and vertical axis labels
    for (let i = 0; i <= 4; i++) {
        const y = padding +
            (height - 2 * padding) * i / 4;

        ctx.strokeStyle = "#e2e8f0";
        ctx.beginPath();
        ctx.moveTo(padding, y);
        ctx.lineTo(width - padding, y);
        ctx.stroke();

        ctx.fillStyle = "#64748b";
        ctx.fillText(
            (maxValue * (4 - i) / 4).toFixed(1),
            2, y + 4
        );
    }

    // Draw throughput line
    ctx.strokeStyle = "#4f46e5";
    ctx.lineWidth = 3;
    ctx.lineJoin = "round";
    ctx.beginPath();

    samples.forEach((value, index) => {
        const x = padding +
            index * (width - 2 * padding) /
            Math.max(1, samples.length - 1);

        const y = height - padding -
            (value / maxValue) *
            (height - 2 * padding);

        if (index === 0) {
            ctx.moveTo(x, y);
        } else {
            ctx.lineTo(x, y);
        }
    });

    ctx.stroke();

    ctx.fillStyle = "#64748b";
    ctx.fillText(
        "Older samples",
        padding, height - 10
    );

    ctx.fillText(
        "Latest",
        width - 80, height - 10
    );
}

// Retrieve metrics every second
async function refreshMetrics() {
    try {
        const response = await fetch("/api/metrics", {
            credentials: "same-origin",
            cache: "no-store",
            signal: AbortSignal.timeout(5000)
        });

        if (response.status === 401) {
            location.replace("index.html");
            return;
        }

        if (!response.ok) {
            throw new Error("Unable to retrieve server metrics.");
        }

        const data = await response.json();

        updateMetrics(data);

        $("dashboardStatus").textContent = "Connected";
        $("dashboardStatus").className = "online";
        $("dashboardError").textContent = "";

    } catch (error) {
        $("dashboardStatus").textContent = "Disconnected";
        $("dashboardStatus").className = "";

        $("dashboardError").textContent =
            "Connection lost. Displayed values may be outdated.";
    }

    setTimeout(refreshMetrics, 1000);
}

// Clearly labeled simulated data for local preview only
function previewMetrics() {
    $("dashboardStatus").textContent =
        "Local Preview - Simulated Data";

    $("dashboardError").textContent =
        "These values are examples, not live server measurements.";

    let total = 20;

    setInterval(() => {
        const rate = Math.floor(Math.random() * 6);

        total += rate;

        updateMetrics({
            activeSockets: 4,
            httpUsers: 2,
            acceptedMessages: total,
            duplicateRetries: 1,
            messagesPerSecond: rate
        });
    }, 1000);
}

if (previewMode) {
    previewMetrics();
} else {
    refreshMetrics();
}
