"use strict";

const API_BASE = "/api";

const STORAGE_TOKEN = "tickethub_token";
const STORAGE_USER = "tickethub_user";

let authToken = localStorage.getItem(STORAGE_TOKEN);
let currentUser = null;
let allEvents = [];
let allUsers = [];
let globalMessageTimer = null;

/* -------------------- DOM helpers -------------------- */

const $ = (selector) => document.querySelector(selector);

function showElement(element) {
    if (element) element.classList.remove("hidden");
}

function hideElement(element) {
    if (element) element.classList.add("hidden");
}

function escapeHtml(value) {
    return String(value ?? "").replace(/[&<>"']/g, (character) => ({
        "&": "&amp;",
        "<": "&lt;",
        ">": "&gt;",
        '"': "&quot;",
        "'": "&#039;"
    })[character]);
}

function showGlobalMessage(message, type = "success") {
    const element = $("#global-message");
    if (!element) return;

    element.textContent = message;
    element.className = `global-message ${type}`;
    showElement(element);

    clearTimeout(globalMessageTimer);

    globalMessageTimer = setTimeout(() => {
        hideElement(element);
    }, 4500);
}

function showAuthMessage(message, type = "error") {
    const element = $("#auth-message");
    if (!element) return;

    element.textContent = message;
    element.className = `message ${type}`;
    showElement(element);
}

function showJwtMessage(message, type = "success") {
    const element = $("#jwt-message");
    if (!element) return;

    element.textContent = message;
    element.className = `message ${type}`;
    showElement(element);
}

function formatDate(dateValue) {
    if (!dateValue) return "Date not available";

    const date = new Date(dateValue);

    if (Number.isNaN(date.getTime())) {
        return String(dateValue);
    }

    return date.toLocaleString();
}

function formatMoney(value) {
    const amount = Number(value ?? 0);

    return new Intl.NumberFormat("en-LK", {
        style: "currency",
        currency: "LKR",
        maximumFractionDigits: 2
    }).format(amount);
}

function getStoredUser() {
    try {
        const saved = localStorage.getItem(STORAGE_USER);
        return saved ? JSON.parse(saved) : null;
    } catch {
        return null;
    }
}

function getErrorMessage(error) {
    if (error.status === 400) {
        return `Invalid request: ${error.message}`;
    }

    if (error.status === 401) {
        return "Your session is invalid or expired. Please login again.";
    }

    if (error.status === 403) {
        return "You do not have permission to perform this action.";
    }

    if (error.status === 404) {
        return "The requested record could not be found.";
    }

    if (error.status === 409) {
        return `Conflict: ${error.message}`;
    }

    if (error.status >= 500) {
        return "A server error occurred. Please try again later.";
    }

    return error.message || "An unexpected error occurred.";
}

/* -------------------- API helper -------------------- */

async function apiRequest(path, options = {}) {
    const headers = {
        ...(options.headers || {})
    };

    if (
        options.body !== undefined &&
        !(options.body instanceof FormData)
    ) {
        headers["Content-Type"] = "application/json";
    }

    const tokenToUse = options.tokenOverride !== undefined
        ? options.tokenOverride
        : authToken;

    if (tokenToUse) {
        headers.Authorization = `Bearer ${tokenToUse}`;
    }

    const requestOptions = {
        method: options.method || "GET",
        headers,
        body: options.body
    };

    let response;

    try {
        response = await fetch(`${API_BASE}${path}`, requestOptions);
    } catch {
        throw new Error(
            "Unable to connect to the server. Check whether the application is running."
        );
    }

    if (response.status === 204) {
        return null;
    }

    const responseText = await response.text();
    let responseData = null;

    if (responseText) {
        try {
            responseData = JSON.parse(responseText);
        } catch {
            responseData = responseText;
        }
    }

    if (!response.ok) {
        const message =
            responseData?.message ||
            responseData?.error ||
            (typeof responseData === "string" ? responseData : null) ||
            `Request failed (${response.status})`;

        const error = new Error(message);
        error.status = response.status;
        error.data = responseData;

        throw error;
    }

    return responseData;
}

/* -------------------- Authentication -------------------- */

function switchAuthTab(tab) {
    const loginForm = $("#login-form");
    const registerForm = $("#register-form");
    const loginTab = $("#login-tab");
    const registerTab = $("#register-tab");

    hideElement($("#auth-message"));

    if (tab === "register") {
        hideElement(loginForm);
        showElement(registerForm);

        registerTab?.classList.add("active");
        loginTab?.classList.remove("active");
    } else {
        showElement(loginForm);
        hideElement(registerForm);

        loginTab?.classList.add("active");
        registerTab?.classList.remove("active");
    }
}

function saveLogin(authResponse) {
    authToken = authResponse.token;

    currentUser = {
        username: authResponse.username,
        fullName: authResponse.fullName,
        role: authResponse.role
    };

    localStorage.setItem(STORAGE_TOKEN, authToken);
    localStorage.setItem(STORAGE_USER, JSON.stringify(currentUser));
}

function logout(showMessage = true) {
    authToken = null;
    currentUser = null;

    localStorage.removeItem(STORAGE_TOKEN);
    localStorage.removeItem(STORAGE_USER);

    hideElement($("#app-section"));
    showElement($("#auth-section"));
    hideElement($("#logout-btn"));

    $("#user-info").textContent = "Not logged in";

    $("#login-password").value = "";
    $("#register-password").value = "";

    allEvents = [];
    allUsers = [];

    closeEventForm();
    closeReservationForm();
    closeReservationUpdateForm();
    closeAdminUserForm();

    if (showMessage) {
        showGlobalMessage("You have been logged out.", "success");
    }
}

async function handleLogin(event) {
    event.preventDefault();
    hideElement($("#auth-message"));

    const username = $("#login-username").value.trim();
    const password = $("#login-password").value;

    try {
        const result = await apiRequest("/auth/login", {
            method: "POST",
            body: JSON.stringify({ username, password })
        });

        if (!result?.token) {
            throw new Error("Login response did not contain a JWT token.");
        }

        saveLogin(result);
        $("#login-password").value = "";

        await initializeApplication();

        showGlobalMessage(
            `Welcome, ${currentUser.fullName}!`,
            "success"
        );
    } catch (error) {
        showAuthMessage(getErrorMessage(error), "error");
    }
}

async function handleRegister(event) {
    event.preventDefault();
    hideElement($("#auth-message"));

    const username = $("#register-username").value.trim();
    const fullName = $("#register-fullname").value.trim();
    const password = $("#register-password").value;

    if (password.length < 6) {
        showAuthMessage(
            "Password must contain at least 6 characters.",
            "error"
        );
        return;
    }

    try {
        await apiRequest("/auth/register", {
            method: "POST",
            body: JSON.stringify({
                username,
                password,
                fullName,
                role: "CUSTOMER"
            })
        });

        $("#register-form").reset();

        switchAuthTab("login");
        $("#login-username").value = username;

        showAuthMessage(
            "Account created successfully. Please login with your new account.",
            "success"
        );
    } catch (error) {
        showAuthMessage(getErrorMessage(error), "error");
    }
}

/* -------------------- Application initialization -------------------- */

async function initializeApplication() {
    if (!authToken || !currentUser) {
        currentUser = getStoredUser();
    }

    if (!authToken || !currentUser) {
        logout(false);
        return;
    }

    hideElement($("#auth-section"));
    showElement($("#app-section"));
    showElement($("#logout-btn"));

    $("#user-info").textContent =
        `${currentUser.fullName} (${currentUser.role})`;

    configureRoleAccess();

    $("#jwt-token").value = authToken;

    navigateTo("events-page");

    try {
        await loadEvents();
    } catch (error) {
        showGlobalMessage(getErrorMessage(error), "error");

        if (error.status === 401) {
            logout(false);

            showAuthMessage(
                "Your session is invalid or expired. Please login again.",
                "error"
            );
        }
    }
}

function configureRoleAccess() {
    const role = currentUser?.role;

    if (role === "ADMIN" || role === "ORGANIZER") {
        showElement($("#new-event-btn"));
    } else {
        hideElement($("#new-event-btn"));
    }

    if (role === "ADMIN") {
        showElement($("#admin-nav"));
    } else {
        hideElement($("#admin-nav"));
    }

    const reservationNav = document.querySelector(
        '[data-page="reservations-page"]'
    );

    if (reservationNav) {
        reservationNav.textContent =
            role === "CUSTOMER" ? "My Reservations" : "Reservations";
    }
}

/* -------------------- Navigation -------------------- */

function navigateTo(pageId) {
    const allowedPages = [
        "events-page",
        "reservations-page",
        "jwt-page",
        "admin-page"
    ];

    if (!allowedPages.includes(pageId)) return;

    if (
        pageId === "admin-page" &&
        currentUser?.role !== "ADMIN"
    ) {
        showGlobalMessage(
            "You are not authorized to access the admin page.",
            "error"
        );
        return;
    }

    document.querySelectorAll(".page-section").forEach((page) => {
        hideElement(page);
    });

    document.querySelectorAll(".nav-btn").forEach((button) => {
        button.classList.remove("active");
    });

    showElement(document.getElementById(pageId));

    const activeButton = document.querySelector(
        `[data-page="${pageId}"]`
    );

    activeButton?.classList.add("active");

    if (pageId === "events-page") {
        loadEvents();
    } else if (pageId === "reservations-page") {
        loadReservations();
    } else if (pageId === "admin-page") {
        loadAdminData();
    } else if (pageId === "jwt-page") {
        $("#jwt-token").value = authToken || "";
    }
}

/* -------------------- Events -------------------- */

async function loadEvents(searchTerm = "") {
    const list = $("#events-list");
    if (!list) return;

    list.innerHTML =
        '<p class="empty-message">Loading events...</p>';

    try {
        const events = await apiRequest("/events");

        allEvents = Array.isArray(events) ? events : [];

        const normalizedSearch = searchTerm.trim().toLowerCase();

        const filteredEvents = normalizedSearch
            ? allEvents.filter((event) =>
                `${event.name || ""} ${event.description || ""} ${event.venue || ""}`
                    .toLowerCase()
                    .includes(normalizedSearch)
            )
            : allEvents;

        renderEvents(filteredEvents);
    } catch (error) {
        list.innerHTML =
            `<p class="empty-message">${escapeHtml(getErrorMessage(error))}</p>`;

        throw error;
    }
}

function renderEvents(events) {
    const list = $("#events-list");

    if (!events.length) {
        list.innerHTML =
            '<p class="empty-message">No events found.</p>';
        return;
    }

    const role = currentUser?.role;

    list.innerHTML = events.map((event) => {
        const eventId = escapeHtml(event.id);
        const eventName = escapeHtml(event.name);
        const description = escapeHtml(
            event.description || "No description provided."
        );
        const venue = escapeHtml(event.venue);
        const organizer = escapeHtml(
            event.organizer || "Not specified"
        );

        const availableSeats = Number(event.availableSeats ?? 0);
        const totalSeats = Number(event.totalSeats ?? 0);

        // Admin can edit every event.
        // Organizer can edit only their own events.
        const canEdit =
            role === "ADMIN" ||
            (
                role === "ORGANIZER" &&
                event.organizer === currentUser.username
            );

        const canDelete = role === "ADMIN";

        let actionButtons = "";

        if (role === "CUSTOMER") {
            actionButtons += availableSeats > 0
                ? `<button type="button" class="btn btn-primary"
                           data-action="book"
                           data-id="${eventId}">Book Tickets</button>`
                : `<button type="button" class="btn btn-outline" disabled>
                       Sold Out
                   </button>`;
        }

        if (canEdit) {
            actionButtons += `
                <button type="button" class="btn btn-outline"
                        data-action="edit-event"
                        data-id="${eventId}">
                    Edit
                </button>`;
        }

        if (canDelete) {
            actionButtons += `
                <button type="button" class="btn btn-danger"
                        data-action="delete-event"
                        data-id="${eventId}">
                    Delete
                </button>`;
        }

        return `
            <article class="event-card">
                <div class="event-card-content">
                    <h2>${eventName}</h2>
                    <p>${description}</p>
                    <p><strong>Venue:</strong> ${venue}</p>
                    <p><strong>Date:</strong>
                        ${escapeHtml(formatDate(event.eventDate))}
                    </p>
                    <p><strong>Available seats:</strong>
                        ${availableSeats} / ${totalSeats}
                    </p>
                    <p><strong>Ticket price:</strong>
                        ${escapeHtml(formatMoney(event.ticketPrice))}
                    </p>
                    <p><strong>Organizer:</strong> ${organizer}</p>
                    <div class="form-actions">${actionButtons}</div>
                </div>
            </article>
        `;
    }).join("");
}

function openEventForm(event = null) {
    $("#event-form").reset();

    $("#event-id").value = event?.id || "";

    $("#event-form-title").textContent =
        event ? "Update Event" : "Create Event";

    if (event) {
        $("#event-name").value = event.name || "";
        $("#event-description").value = event.description || "";
        $("#event-venue").value = event.venue || "";
        $("#event-seats").value = event.totalSeats ?? 1;
        $("#event-price").value = event.ticketPrice ?? 0;

        if (event.eventDate) {
            const date = new Date(event.eventDate);

            const localDate = new Date(
                date.getTime() - date.getTimezoneOffset() * 60000
            );

            $("#event-date").value =
                localDate.toISOString().slice(0, 16);
        }
    }

    showElement($("#event-form-container"));

    $("#event-form-container").scrollIntoView({
        behavior: "smooth",
        block: "start"
    });
}

function closeEventForm() {
    hideElement($("#event-form-container"));

    $("#event-form")?.reset();

    if ($("#event-id")) {
        $("#event-id").value = "";
    }
}

async function handleEventSave(event) {
    event.preventDefault();

    const id = $("#event-id").value;

    const eventData = {
        name: $("#event-name").value.trim(),
        description: $("#event-description").value.trim(),
        venue: $("#event-venue").value.trim(),
        eventDate: $("#event-date").value,
        totalSeats: Number($("#event-seats").value),
        ticketPrice: Number($("#event-price").value)
    };

    if (
        !eventData.name ||
        !eventData.venue ||
        !eventData.eventDate
    ) {
        showGlobalMessage(
            "Please complete all required event fields.",
            "error"
        );
        return;
    }

    if (
        eventData.totalSeats < 1 ||
        eventData.ticketPrice < 0
    ) {
        showGlobalMessage(
            "Please enter valid seats and ticket price.",
            "error"
        );
        return;
    }

    try {
        await apiRequest(
            id
                ? `/events/${encodeURIComponent(id)}`
                : "/events",
            {
                method: id ? "PUT" : "POST",
                body: JSON.stringify(eventData)
            }
        );

        closeEventForm();

        showGlobalMessage(
            id
                ? "Event updated successfully."
                : "Event created successfully.",
            "success"
        );

        await loadEvents($("#event-search").value);
    } catch (error) {
        showGlobalMessage(getErrorMessage(error), "error");
    }
}

function editEvent(eventId) {
    const event = allEvents.find(
        (item) => String(item.id) === String(eventId)
    );

    if (!event) {
        showGlobalMessage(
            "Event not found. Refresh the event list.",
            "error"
        );
        return;
    }

    // Admin can edit all events.
    // Organizer can edit only their own events.
    if (
        currentUser.role !== "ADMIN" &&
        event.organizer !== currentUser.username
    ) {
        showGlobalMessage(
            "You can only edit your own events.",
            "error"
        );
        return;
    }

    openEventForm(event);
}

async function deleteEvent(eventId) {
    const confirmed = window.confirm(
        "Are you sure you want to delete this event?"
    );

    if (!confirmed) return;

    try {
        await apiRequest(
            `/events/${encodeURIComponent(eventId)}`,
            { method: "DELETE" }
        );

        showGlobalMessage(
            "Event deleted successfully.",
            "success"
        );

        await loadEvents($("#event-search").value);
    } catch (error) {
        showGlobalMessage(getErrorMessage(error), "error");
    }
}

/* -------------------- Reservations -------------------- */

function openReservationForm(eventId) {
    navigateTo("reservations-page");

    $("#reservation-form").reset();

    $("#reservation-event-id").value = eventId;
    $("#reservation-seats").value = 1;

    showElement($("#reservation-form-container"));

    $("#reservation-form-container").scrollIntoView({
        behavior: "smooth",
        block: "start"
    });
}

function closeReservationForm() {
    hideElement($("#reservation-form-container"));
    $("#reservation-form")?.reset();
}

async function handleReservation(event) {
    event.preventDefault();

    const eventId = $("#reservation-event-id").value;
    const seats = Number($("#reservation-seats").value);

    if (!eventId || seats < 1 || seats > 10) {
        showGlobalMessage(
            "Please select an event and enter between 1 and 10 seats.",
            "error"
        );
        return;
    }

    try {
        const result = await apiRequest("/reservations", {
            method: "POST",
            body: JSON.stringify({ eventId, seats })
        });

        closeReservationForm();

        showGlobalMessage(
            `Reservation confirmed. Code: ${result?.reservationCode || "Created"}`,
            "success"
        );

        await loadEvents($("#event-search").value);
        await loadReservations();

        navigateTo("reservations-page");
    } catch (error) {
        showGlobalMessage(getErrorMessage(error), "error");
    }
}

async function loadReservations() {
    const list = $("#reservations-list");
    if (!list) return;

    list.innerHTML =
        '<p class="empty-message">Loading reservations...</p>';

    try {
        let reservations;

        if (currentUser?.role === "CUSTOMER") {
            reservations = await apiRequest("/reservations/my");
        } else if (
            currentUser?.role === "ADMIN" ||
            currentUser?.role === "ORGANIZER"
        ) {
            reservations = await apiRequest("/reservations");
        } else {
            reservations = [];
        }

        renderReservations(
            Array.isArray(reservations) ? reservations : []
        );
    } catch (error) {
        list.innerHTML =
            `<p class="empty-message">${escapeHtml(getErrorMessage(error))}</p>`;
    }
}

function renderReservations(reservations) {
    const list = $("#reservations-list");

    if (!reservations.length) {
        list.innerHTML =
            '<p class="empty-message">No reservations found.</p>';
        return;
    }

    list.innerHTML = reservations.map((reservation) => {
        const isCancelled = reservation.status === "CANCELLED";

        const canManage =
            !isCancelled &&
            (
                currentUser?.role === "CUSTOMER" ||
                currentUser?.role === "ADMIN"
            );

        const reservationId = escapeHtml(reservation.id);

        const updateButton = canManage
            ? `<button type="button" class="btn btn-outline"
                       data-action="edit-reservation"
                       data-id="${reservationId}"
                       data-seats="${Number(reservation.seats ?? 1)}">
                   Update Seats
               </button>`
            : "";

        const cancelButton = canManage
            ? `<button type="button" class="btn btn-danger"
                       data-action="cancel-reservation"
                       data-id="${reservationId}">
                   Cancel Reservation
               </button>`
            : "";

        return `
            <article class="reservation-card panel">
                <h3>
                    Reservation ${escapeHtml(reservation.reservationCode)}
                </h3>

                <p><strong>Customer:</strong>
                    ${escapeHtml(reservation.customer)}
                </p>

                <p><strong>Event ID:</strong>
                    ${escapeHtml(reservation.eventId)}
                </p>

                <p><strong>Seats:</strong>
                    ${Number(reservation.seats ?? 0)}
                </p>

                <p><strong>Amount:</strong>
                    ${escapeHtml(formatMoney(reservation.amount))}
                </p>

                <p><strong>Status:</strong>
                    ${escapeHtml(reservation.status)}
                </p>

                <div class="form-actions">
                    ${updateButton}
                    ${cancelButton}
                </div>
            </article>
        `;
    }).join("");
}

/* -------------------- Update Reservation -------------------- */

function openReservationUpdateForm(reservationId, seats) {
    $("#reservation-update-form").reset();

    $("#update-reservation-id").value = reservationId;
    $("#update-reservation-seats").value = seats;

    showElement($("#reservation-update-container"));

    $("#reservation-update-container").scrollIntoView({
        behavior: "smooth",
        block: "start"
    });
}

function closeReservationUpdateForm() {
    hideElement($("#reservation-update-container"));

    $("#reservation-update-form")?.reset();

    if ($("#update-reservation-id")) {
        $("#update-reservation-id").value = "";
    }
}

async function handleReservationUpdate(event) {
    event.preventDefault();

    const reservationId = $("#update-reservation-id").value;
    const seats = Number($("#update-reservation-seats").value);

    if (!reservationId || seats < 1 || seats > 10) {
        showGlobalMessage(
            "Please enter a valid number of seats between 1 and 10.",
            "error"
        );
        return;
    }

    try {
        await apiRequest(
            `/reservations/${encodeURIComponent(reservationId)}`,
            {
                method: "PUT",
                body: JSON.stringify({ seats })
            }
        );

        closeReservationUpdateForm();

        showGlobalMessage(
            "Reservation updated successfully.",
            "success"
        );

        await loadReservations();
        await loadEvents($("#event-search").value);
    } catch (error) {
        showGlobalMessage(getErrorMessage(error), "error");
    }
}

async function cancelReservation(reservationId) {
    const confirmed = window.confirm(
        "Do you want to cancel this reservation?"
    );

    if (!confirmed) return;

    try {
        await apiRequest(
            `/reservations/${encodeURIComponent(reservationId)}`,
            { method: "DELETE" }
        );

        showGlobalMessage(
            "Reservation cancelled successfully.",
            "success"
        );

        await loadReservations();
        await loadEvents($("#event-search").value);
    } catch (error) {
        showGlobalMessage(getErrorMessage(error), "error");
    }
}

/* -------------------- Admin -------------------- */

async function loadAdminData() {
    if (currentUser?.role !== "ADMIN") return;

    await Promise.all([
        loadAdminStats(),
        loadUsers()
    ]);
}

async function loadAdminStats() {
    const container = $("#admin-stats");

    try {
        const stats = await apiRequest("/admin/stats");

        const statItems = [
            ["Total Users", stats.totalUsers],
            ["Total Events", stats.totalEvents],
            ["Total Reservations", stats.totalReservations],
            ["Confirmed Reservations", stats.confirmedReservations],
            ["Cancelled Reservations", stats.cancelledReservations],
            ["Total Revenue", formatMoney(stats.totalRevenue)]
        ];

        container.innerHTML = statItems.map(([label, value]) => `
            <div class="stat-card">
                <h3>${escapeHtml(label)}</h3>
                <p>${escapeHtml(value ?? 0)}</p>
            </div>
        `).join("");
    } catch (error) {
        container.innerHTML =
            `<p class="empty-message">${escapeHtml(getErrorMessage(error))}</p>`;
    }
}

async function loadUsers() {
    const container = $("#users-list");

    try {
        const users = await apiRequest("/admin/users");

        allUsers = Array.isArray(users) ? users : [];

        if (allUsers.length === 0) {
            container.innerHTML =
                '<p class="empty-message">No users found.</p>';
            return;
        }

        container.innerHTML = `
            <div class="users-table">
                <div class="user-row user-heading">
                    <strong>Username</strong>
                    <strong>Full Name</strong>
                    <strong>Role</strong>
                    <strong>Actions</strong>
                </div>

                ${allUsers.map((user) => {
                    const userId = escapeHtml(user.id);
                    const username = escapeHtml(user.username);
                    const fullName = escapeHtml(user.fullName);
                    const role = escapeHtml(user.role);

                    return `
                        <div class="user-row">
                            <span>${username}</span>
                            <span>${fullName}</span>
                            <span>${role}</span>

                            <div class="form-actions">
                                <button type="button"
                                        class="btn btn-outline"
                                        data-action="edit-user"
                                        data-id="${userId}">
                                    Edit
                                </button>

                                <button type="button"
                                        class="btn btn-danger"
                                        data-action="delete-user"
                                        data-id="${userId}">
                                    Delete
                                </button>
                            </div>
                        </div>
                    `;
                }).join("")}
            </div>
        `;
    } catch (error) {
        container.innerHTML =
            `<p class="empty-message">${escapeHtml(getErrorMessage(error))}</p>`;
    }
}

/* -------------------- Admin User Update -------------------- */

function openAdminUserForm(user) {
    $("#admin-user-form").reset();

    $("#admin-user-id").value = user.id;
    $("#admin-user-username").value = user.username || "";
    $("#admin-user-fullname").value = user.fullName || "";
    $("#admin-user-role").value = user.role || "CUSTOMER";
    $("#admin-user-password").value = "";

    $("#admin-user-form-title").textContent =
        `Update User: ${user.username}`;

    showElement($("#admin-user-form-container"));

    $("#admin-user-form-container").scrollIntoView({
        behavior: "smooth",
        block: "start"
    });
}

function closeAdminUserForm() {
    hideElement($("#admin-user-form-container"));

    $("#admin-user-form")?.reset();

    if ($("#admin-user-id")) {
        $("#admin-user-id").value = "";
    }
}

async function handleAdminUserUpdate(event) {
    event.preventDefault();

    const userId = $("#admin-user-id").value;
    const fullName = $("#admin-user-fullname").value.trim();
    const role = $("#admin-user-role").value;
    const password = $("#admin-user-password").value;

    if (!userId || !fullName) {
        showGlobalMessage(
            "Please enter a valid full name.",
            "error"
        );
        return;
    }

    if (password && password.length < 6) {
        showGlobalMessage(
            "Password must contain at least 6 characters.",
            "error"
        );
        return;
    }

    const userData = {
        fullName,
        role
    };

    if (password) {
        userData.password = password;
    }

    try {
        await apiRequest(
            `/admin/users/${encodeURIComponent(userId)}`,
            {
                method: "PUT",
                body: JSON.stringify(userData)
            }
        );

        closeAdminUserForm();

        showGlobalMessage(
            "User updated successfully.",
            "success"
        );

        await loadUsers();
        await loadAdminStats();

        // Refresh locally stored user details if admin edited their own account.
        if (
            currentUser &&
            allUsers.some((user) =>
                String(user.id) === String(userId) &&
                user.username === currentUser.username
            )
        ) {
            const updatedUser = allUsers.find(
                (user) => String(user.id) === String(userId)
            );

            currentUser.fullName = updatedUser.fullName;
            currentUser.role = updatedUser.role;

            localStorage.setItem(
                STORAGE_USER,
                JSON.stringify(currentUser)
            );

            $("#user-info").textContent =
                `${currentUser.fullName} (${currentUser.role})`;

            configureRoleAccess();
        }
    } catch (error) {
        showGlobalMessage(getErrorMessage(error), "error");
    }
}

/* -------------------- Admin User Delete -------------------- */

async function deleteUser(userId) {
    const user = allUsers.find(
        (item) => String(item.id) === String(userId)
    );

    if (!user) {
        showGlobalMessage("User not found.", "error");
        return;
    }

    const confirmed = window.confirm(
        `Are you sure you want to delete user "${user.username}"?`
    );

    if (!confirmed) return;

    try {
        await apiRequest(
            `/admin/users/${encodeURIComponent(userId)}`,
            { method: "DELETE" }
        );

        showGlobalMessage(
            "User deleted successfully.",
            "success"
        );

        await loadUsers();
        await loadAdminStats();
    } catch (error) {
        showGlobalMessage(getErrorMessage(error), "error");
    }
}

/* -------------------- JWT Inspector -------------------- */

function base64UrlDecode(value) {
    let base64 = value.replace(/-/g, "+").replace(/_/g, "/");

    while (base64.length % 4) {
        base64 += "=";
    }

    return decodeURIComponent(
        Array.from(atob(base64))
            .map((character) =>
                `%${character.charCodeAt(0).toString(16).padStart(2, "0")}`
            )
            .join("")
    );
}

function decodeJwt(token) {
    const parts = token.trim().split(".");

    if (parts.length !== 3) {
        throw new Error(
            "Invalid JWT format. A JWT must contain three parts."
        );
    }

    const header = JSON.parse(base64UrlDecode(parts[0]));
    const payload = JSON.parse(base64UrlDecode(parts[1]));

    return { header, payload };
}

function inspectJwt() {
    hideElement($("#jwt-message"));

    const token = $("#jwt-token").value.trim();

    if (!token) {
        showJwtMessage("Please enter a JWT token.", "error");
        return;
    }

    try {
        const decoded = decodeJwt(token);

        $("#jwt-payload").textContent = JSON.stringify({
            header: decoded.header,
            payload: decoded.payload
        }, null, 4);

        showJwtMessage(
            "JWT decoded. Note: decoding does not verify the token signature.",
            "success"
        );
    } catch (error) {
        $("#jwt-payload").textContent =
            "Unable to decode JWT.";

        showJwtMessage(error.message, "error");
    }
}

async function tamperJwt() {
    hideElement($("#jwt-message"));

    const token = $("#jwt-token").value.trim();
    const parts = token.split(".");

    if (parts.length !== 3) {
        showJwtMessage(
            "Please enter a valid three-part JWT first.",
            "error"
        );
        return;
    }

    const signature = parts[2];
    const replacement =
        signature.charAt(0) === "A" ? "B" : "A";

    parts[2] = replacement + signature.slice(1);

    const tamperedToken = parts.join(".");
    $("#jwt-token").value = tamperedToken;

    try {
        await apiRequest("/events", {
            method: "GET",
            tokenOverride: tamperedToken
        });

        showJwtMessage(
            "The API accepted the modified token. Check backend JWT validation.",
            "error"
        );
    } catch (error) {
        showJwtMessage(
            `Tampered token rejected by the API (HTTP ${error.status || "error"}): ${error.message}`,
            "success"
        );
    }
}

/* -------------------- Event listeners -------------------- */

function setupEventListeners() {
    $("#login-tab").addEventListener(
        "click",
        () => switchAuthTab("login")
    );

    $("#register-tab").addEventListener(
        "click",
        () => switchAuthTab("register")
    );

    $("#login-form").addEventListener(
        "submit",
        handleLogin
    );

    // Demo account auto-fill buttons
    document.querySelectorAll(".demo-login").forEach((button) => {
        button.addEventListener("click", () => {
            $("#login-username").value = button.dataset.username;
            $("#login-password").value = button.dataset.password;

            switchAuthTab("login");
        });
    });

    $("#register-form").addEventListener(
        "submit",
        handleRegister
    );

    $("#logout-btn").addEventListener(
        "click",
        () => logout()
    );

    // Dark mode toggle
    const themeToggleButton = $("#theme-toggle-btn");

    // Load saved theme
    const savedTheme = localStorage.getItem("ticketHubTheme");

    if (savedTheme === "dark") {
        document.body.classList.add("dark-mode");
        themeToggleButton.textContent = "☀️ Light";
        themeToggleButton.setAttribute(
            "aria-label",
            "Switch to light mode"
        );
    }

    // Toggle theme
    themeToggleButton.addEventListener("click", () => {
        document.body.classList.toggle("dark-mode");

        const isDarkMode = document.body.classList.contains("dark-mode");

        if (isDarkMode) {
            themeToggleButton.textContent = "☀️ Light";
            themeToggleButton.setAttribute(
                "aria-label",
                "Switch to light mode"
            );

            localStorage.setItem("ticketHubTheme", "dark");
        } else {
            themeToggleButton.textContent = "🌙 Dark";
            themeToggleButton.setAttribute(
                "aria-label",
                "Switch to dark mode"
        );

            localStorage.setItem("ticketHubTheme", "light");
        }
    });

    document.querySelectorAll(".nav-btn").forEach((button) => {
        button.addEventListener("click", () => {
            navigateTo(button.dataset.page);
        });
    });

    /* Event listeners */

    $("#new-event-btn").addEventListener(
        "click",
        () => openEventForm()
    );

    $("#event-form").addEventListener(
        "submit",
        handleEventSave
    );

    $("#cancel-event-form").addEventListener(
        "click",
        closeEventForm
    );

    $("#search-event-btn").addEventListener(
        "click",
        () => loadEvents($("#event-search").value)
    );

    $("#event-search").addEventListener("keydown", (event) => {
        if (event.key === "Enter") {
            event.preventDefault();
            loadEvents($("#event-search").value);
        }
    });

    $("#events-list").addEventListener("click", (event) => {
        const button = event.target.closest(
            "button[data-action]"
        );

        if (!button) return;

        const action = button.dataset.action;
        const id = button.dataset.id;

        if (action === "book") {
            openReservationForm(id);
        }

        if (action === "edit-event") {
            editEvent(id);
        }

        if (action === "delete-event") {
            deleteEvent(id);
        }
    });

    /* Reservation listeners */

    $("#reservation-form").addEventListener(
        "submit",
        handleReservation
    );

    $("#cancel-reservation-form").addEventListener(
        "click",
        closeReservationForm
    );

    $("#reservation-update-form").addEventListener(
        "submit",
        handleReservationUpdate
    );

    $("#cancel-reservation-update").addEventListener(
        "click",
        closeReservationUpdateForm
    );

    $("#reservations-list").addEventListener("click", (event) => {
        const button = event.target.closest(
            "button[data-action]"
        );

        if (!button) return;

        const action = button.dataset.action;
        const id = button.dataset.id;

        if (action === "cancel-reservation") {
            cancelReservation(id);
        }

        if (action === "edit-reservation") {
            openReservationUpdateForm(
                id,
                Number(button.dataset.seats)
            );
        }
    });

    /* Admin listeners */

    $("#admin-user-form").addEventListener(
        "submit",
        handleAdminUserUpdate
    );

    $("#cancel-admin-user-form").addEventListener(
        "click",
        closeAdminUserForm
    );

    $("#users-list").addEventListener("click", (event) => {
        const button = event.target.closest(
            "button[data-action]"
        );

        if (!button) return;

        const action = button.dataset.action;
        const id = button.dataset.id;

        if (action === "edit-user") {
            const user = allUsers.find(
                (item) => String(item.id) === String(id)
            );

            if (user) {
                openAdminUserForm(user);
            }
        }

        if (action === "delete-user") {
            deleteUser(id);
        }
    });

    /* JWT listeners */

    $("#inspect-jwt-btn").addEventListener(
        "click",
        inspectJwt
    );

    $("#tamper-jwt-btn").addEventListener(
        "click",
        tamperJwt
    );
}

/* -------------------- Start application -------------------- */

document.addEventListener("DOMContentLoaded", async () => {
    setupEventListeners();

    currentUser = getStoredUser();

    if (authToken && currentUser) {
        await initializeApplication();
    } else {
        logout(false);
        switchAuthTab("login");
    }
});