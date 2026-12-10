
const loginTab = document.getElementById("loginTab");
const registerTab = document.getElementById("registerTab");
const form = document.getElementById("authForm");
const formTitle = document.getElementById("formTitle");
const submitButton = document.getElementById("submitButton");
const authMessage = document.getElementById("authMessage");

let mode = "login";

function setMode(newMode) {
    mode = newMode;

    loginTab.classList.toggle("active", mode === "login");
    registerTab.classList.toggle("active", mode === "register");

    formTitle.textContent =
        mode === "login" ? "Welcome back" : "Create an account";

    submitButton.textContent =
        mode === "login" ? "Login" : "Register";

    authMessage.textContent = "";
}

loginTab.addEventListener("click", () => setMode("login"));
registerTab.addEventListener("click", () => setMode("register"));

form.addEventListener("submit", async (event) => {
    event.preventDefault();

    const username = document.getElementById("username").value.trim();
    const password = document.getElementById("password").value;

    if (!username || !password) {
        showMessage("Please complete all fields.", "error");
        return;
    }

    if (location.protocol === "file:") {
        showMessage("Connect to the LINKUP server to continue.", "error");
        return;
    }

    submitButton.disabled = true;
    loginTab.disabled = true;
    registerTab.disabled = true;

    const requestMode = mode;

    try {
        const response = await fetch("/api/" + requestMode, {
            method: "POST",
            credentials: "same-origin",
            headers: {
                "Content-Type": "application/json"
            },
            body: JSON.stringify({ username, password })
        });

        if (!response.ok) {
            const data = await response.json().catch(() => ({}));
            throw new Error(data.message || "Authentication failed.");
        }

        if (requestMode === "register") {
            setMode("login");
            document.getElementById("password").value = "";
            showMessage("Registration successful. Please log in.", "success");
        } else {
            window.location.href = "chat.html";
        }

    } catch (error) {
        showMessage(error.message || "Unable to connect to server.", "error");
    } finally {
        submitButton.disabled = false;
        loginTab.disabled = false;
        registerTab.disabled = false;
    }
});

function showMessage(message, type) {
    authMessage.textContent = message;
    authMessage.className = type;
}

setMode("login");
