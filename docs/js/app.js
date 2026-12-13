// Main Application Controller for CompTasx Web
const authRepository = new window.AuthRepository();
const todoRepository = new window.TodoRepository();

const {
    TaskCategory,
    getInitials,
    effectiveCategoryName,
    categoryFor,
    buildTaskBarCategories,
    SVGIcons
} = window.CompTasxModels;

// Global App State
let currentUser = null;
let currentScreen = "login";
let lists = [];
let customCategories = [];
let tasks = [];
let selectedListId = "";
let unlockedPrivateListId = "";
let editingTask = null;
let currentDetailTaskId = null;

// Filters & UI states
let filterCategoryName = null;
let searchQuery = "";
let hiddenCategoryKeys = [];
let showCompleted = true;
let themeMode = localStorage.getItem("comptasx_theme_mode") || "SYSTEM";

// Firestore Unsubscribers
let unsubLists = null;
let unsubCategories = null;
let unsubTasks = null;

// Form state for New/Edit Task
let newTaskState = {
    targetListId: "",
    title: "",
    selectedCategoryLabel: "Geral",
    dateMillis: null,
    hour: null,
    minute: 0,
    description: ""
};

// Modal temporary target references
let modalTargetList = null;
let modalTargetCategory = null;

// ==================== INITIALIZATION & ROUTER ====================

function initApp() {
    applyTheme(themeMode);
    setupEventListeners();

    try {
        const auth = window.CompTasxFirebase.auth;
        if (auth) {
            auth.onAuthStateChanged(async (user) => {
                if (user) {
                    const profile = await authRepository.getActiveProfile();
                    if (profile) {
                        currentUser = profile;
                        onUserLoggedIn();
                        return;
                    }
                }
                onUserLoggedOut();
            });
        } else {
            showScreen("login");
        }
    } catch (e) {
        console.error("Auth init error:", e);
        showScreen("login");
    }
}

if (document.readyState === "loading") {
    document.addEventListener("DOMContentLoaded", initApp);
} else {
    initApp();
}

function applyTheme(mode) {
    themeMode = mode;
    localStorage.setItem("comptasx_theme_mode", mode);
    document.documentElement.setAttribute("data-theme", mode.toLowerCase());

    // Update theme selector UI in Settings
    document.querySelectorAll(".theme-option").forEach(btn => {
        if (btn.getAttribute("data-mode") === mode) {
            btn.classList.add("active");
        } else {
            btn.classList.remove("active");
        }
    });
}

function showScreen(screenId) {
    currentScreen = screenId;
    document.querySelectorAll(".screen-container").forEach(el => {
        el.classList.add("hidden");
    });
    const target = document.getElementById(`view-${screenId}`);
    if (target) {
        target.classList.remove("hidden");
        window.scrollTo(0, 0);
        if (screenId === "tasks") {
            renderTaskListScreen();
        }
    }
}

async function onUserLoggedIn() {
    const uid = currentUser.uid;

    // Seed defaults asynchronously
    todoRepository.seedDefaultCategoriesIfNeeded(uid);
    todoRepository.ensureDefaultPrivateListOnce(uid);

    // Subscribe to Lists
    if (unsubLists) unsubLists();
    unsubLists = todoRepository.observeLists(uid, (items) => {
        lists = items;
        evaluateSelectedList();
        renderTaskListScreen();
    });

    // Subscribe to Categories
    if (unsubCategories) unsubCategories();
    unsubCategories = todoRepository.observeCategories(uid, (items) => {
        customCategories = items;
        if (filterCategoryName && !customCategories.some(c => c.name.toLowerCase() === filterCategoryName.toLowerCase())) {
            filterCategoryName = null;
        }
        renderTaskListScreen();
    });

    showScreen("tasks");
}

function onUserLoggedOut() {
    if (unsubLists) { unsubLists(); unsubLists = null; }
    if (unsubCategories) { unsubCategories(); unsubCategories = null; }
    if (unsubTasks) { unsubTasks(); unsubTasks = null; }

    currentUser = null;
    lists = [];
    customCategories = [];
    tasks = [];
    selectedListId = "";
    unlockedPrivateListId = "";
    editingTask = null;
    currentDetailTaskId = null;

    showScreen("login");
}

function evaluateSelectedList() {
    const firstPublic = lists.find(l => !l.privateList);
    const selected = lists.find(l => l.id === selectedListId);

    if (lists.length === 0) return;

    if (!selected) {
        selectedListId = firstPublic ? firstPublic.id : "";
    } else if (selected.privateList && unlockedPrivateListId !== selectedListId) {
        selectedListId = firstPublic ? firstPublic.id : "";
    }

    observeCurrentListTasks();
}

function observeCurrentListTasks() {
    if (unsubTasks) { unsubTasks(); unsubTasks = null; }

    const uid = currentUser ? currentUser.uid : "";
    const activeList = lists.find(l => l.id === selectedListId);
    const isPrivateSelected = activeList && activeList.privateList;
    const isGeneralSelected = activeList && activeList.title.trim().toLowerCase() === "geral";

    if (!uid || !selectedListId) {
        tasks = [];
        renderTaskListScreen();
        return;
    }

    if (isPrivateSelected && unlockedPrivateListId !== selectedListId) {
        tasks = [];
        renderTaskListScreen();
        return;
    }

    if (isGeneralSelected) {
        unsubTasks = todoRepository.observeAllTasks(uid, (items) => {
            tasks = items;
            renderTaskListScreen();
            if (currentScreen === "detail") renderTaskDetailScreen();
        });
    } else {
        unsubTasks = todoRepository.observeTasks(uid, selectedListId, (items) => {
            tasks = items;
            renderTaskListScreen();
            if (currentScreen === "detail") renderTaskDetailScreen();
        });
    }
}

// ==================== SCREEN RENDERERS ====================

// --- TASK LIST SCREEN ---
function renderTaskListScreen() {
    if (currentScreen !== "tasks") return;

    // Greeting & Date
    const firstName = currentUser ? (currentUser.username.trim().split(" ")[0] || "dvar") : "dvar";
    document.getElementById("tasks-greeting").textContent = `Olá, ${firstName}! 👋`;

    const now = new Date();
    const formattedDate = now.toLocaleDateString("pt-BR", { weekday: "long", day: "numeric", month: "long" });
    const capitalizedDate = formattedDate.charAt(0).toUpperCase() + formattedDate.slice(1);
    document.getElementById("tasks-date-label").textContent = capitalizedDate;

    // Avatar Initials
    const initials = getInitials(currentUser ? currentUser.username : "");
    document.getElementById("tasks-avatar-btn").textContent = initials;

    // Render Lists Chips Bar
    const listsContainer = document.getElementById("lists-chips-container");
    listsContainer.innerHTML = "";

    lists.forEach(listItem => {
        const isSelected = selectedListId === listItem.id;
        const isItemLocked = listItem.id === "default_general" || listItem.title.trim().toLowerCase() === "geral";

        const chip = document.createElement("button");
        chip.type = "button";
        chip.className = `filter-chip ${isSelected ? "selected" : ""}`;

        let iconPrefix = listItem.privateList ? `<span class="filter-chip-icon">${SVGIcons.lock}</span> ` : '';
        let iconSuffix = (isSelected && !isItemLocked) ? ` <span class="filter-chip-icon">${SVGIcons.edit}</span>` : '';

        chip.innerHTML = `${iconPrefix}${escapeHtml(listItem.title)}${iconSuffix}`;
        chip.onclick = () => {
            if (isSelected && !isItemLocked) {
                openEditListModal(listItem);
            } else {
                selectList(listItem.id);
            }
        };
        listsContainer.appendChild(chip);
    });

    // "+ Nova lista" Chip
    const addListChip = document.createElement("button");
    addListChip.type = "button";
    addListChip.className = "filter-chip";
    addListChip.innerHTML = `<span class="filter-chip-icon">${SVGIcons.add}</span> Nova lista`;
    addListChip.onclick = () => openNewListModal();
    listsContainer.appendChild(addListChip);

    // Render Categories Chips Bar
    const categoriesContainer = document.getElementById("categories-chips-container");
    categoriesContainer.innerHTML = "";

    const activeCategoryNames = new Set(customCategories.map(c => c.name.trim().toLowerCase()).filter(Boolean));
    const mergedCategories = buildTaskBarCategories(customCategories, hiddenCategoryKeys);

    mergedCategories.forEach(cat => {
        const isFixedGeneral = cat.id === "fixed_geral" || cat.id === "fixed_none" || cat.name.trim().toLowerCase() === "geral";
        const isSelected = (filterCategoryName || "").toLowerCase() === cat.name.toLowerCase();

        const count = tasks.filter(t => effectiveCategoryName(t, activeCategoryNames).toLowerCase() === cat.name.trim().toLowerCase()).length;

        const chip = document.createElement("button");
        chip.type = "button";
        chip.className = `filter-chip ${isSelected ? "selected" : ""}`;
        let iconSuffix = (isSelected && !isFixedGeneral) ? ` <span class="filter-chip-icon">${SVGIcons.edit}</span>` : '';

        chip.innerHTML = `${escapeHtml(cat.name)} ${count}${iconSuffix}`;
        chip.onclick = () => {
            if (isSelected && !isFixedGeneral) {
                openEditCategoryModal(cat);
            } else {
                filterCategoryName = isSelected ? null : cat.name;
                renderTaskListScreen();
            }
        };
        categoriesContainer.appendChild(chip);
    });

    // "+ Nova categoria" Chip
    const addCatChip = document.createElement("button");
    addCatChip.type = "button";
    addCatChip.className = "filter-chip";
    addCatChip.innerHTML = `<span class="filter-chip-icon">${SVGIcons.add}</span> Nova categoria`;
    addCatChip.onclick = () => openNewCategoryModal();
    categoriesContainer.appendChild(addCatChip);

    // Filter Tasks
    const normalizedQuery = searchQuery.trim().toLowerCase();
    const filteredTasks = tasks.filter(t => {
        const matchesCategory = filterCategoryName ? effectiveCategoryName(t, activeCategoryNames).toLowerCase() === filterCategoryName.trim().toLowerCase() : true;
        const matchesQuery = !normalizedQuery || t.title.toLowerCase().includes(normalizedQuery);
        return matchesCategory && matchesQuery;
    });

    const pending = filteredTasks.filter(t => !t.done);
    const completed = filteredTasks.filter(t => t.done);

    document.getElementById("pending-count-badge").textContent = `${pending.length} pendentes`;
    document.getElementById("completed-count-badge").textContent = `${completed.length}`;

    // Render Pending List
    const pendingListEl = document.getElementById("pending-tasks-list");
    pendingListEl.innerHTML = "";
    if (pending.length === 0) {
        pendingListEl.innerHTML = `<div class="body-medium" style="color: var(--color-on-surface-variant); padding: 12px; text-align: center;">Nenhuma tarefa pendente</div>`;
    } else {
        pending.forEach(task => {
            pendingListEl.appendChild(createTaskCardEl(task, activeCategoryNames));
        });
    }

    // Render Completed List
    const completedListEl = document.getElementById("completed-tasks-list");
    completedListEl.innerHTML = "";
    if (showCompleted) {
        if (completed.length === 0) {
            completedListEl.innerHTML = `<div class="body-medium" style="color: var(--color-on-surface-variant); padding: 12px; text-align: center;">Nenhuma tarefa concluída</div>`;
        } else {
            completed.forEach(task => {
                completedListEl.appendChild(createCompletedTaskRowEl(task, activeCategoryNames));
            });
        }
    }

    // Update Completed Toggle Text/Icon
    document.getElementById("toggle-completed-text").textContent = showCompleted ? "Ocultar" : "Mostrar";
    document.getElementById("toggle-completed-icon").innerHTML = showCompleted ? SVGIcons.visibilityOff : SVGIcons.visibility;
}

function createTaskCardEl(task, activeCategoryNames) {
    const card = document.createElement("div");
    card.className = "card-task";

    const effCat = effectiveCategoryName(task, activeCategoryNames);
    const catObj = categoryFor(effCat);

    const isUrgent = task.urgent === true;
    const dueColor = isUrgent ? "var(--color-error)" : "var(--color-on-surface-variant)";

    card.innerHTML = `
        <input type="checkbox" class="custom-checkbox" ${task.done ? "checked" : ""} aria-label="Marcar tarefa">
        <div style="flex: 1; min-width: 0;">
            <div class="body-large" style="font-weight: 700; white-space: nowrap; overflow: hidden; text-overflow: ellipsis;">
                ${escapeHtml(task.title)}
            </div>
            <div class="body-medium" style="color: var(--color-on-surface-variant); margin-top: 4px; display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden;">
                ${escapeHtml(task.description)}
            </div>
            <div style="display: flex; align-items: center; gap: 12px; margin-top: 12px;">
                <span class="category-badge" style="background-color: ${catObj.container}; color: ${catObj.content};">
                    <span class="category-dot" style="background-color: ${catObj.content};"></span>
                    ${escapeHtml(effCat)}
                </span>
                <div style="display: flex; align-items: center; gap: 4px; font-size: 0.75rem; font-weight: 600; color: ${dueColor};">
                    ${SVGIcons.schedule} <span>${escapeHtml(task.dueLabel || "Hoje")}</span>
                </div>
            </div>
        </div>
    `;

    const checkbox = card.querySelector(".custom-checkbox");
    checkbox.onclick = async (e) => {
        e.stopPropagation();
        const targetListId = task.listId || selectedListId;
        if (currentUser && targetListId) {
            await todoRepository.toggleTask(currentUser.uid, targetListId, task);
        }
    };

    card.onclick = () => {
        openTaskDetailScreen(task.id);
    };

    return card;
}

function createCompletedTaskRowEl(task, activeCategoryNames) {
    const row = document.createElement("div");
    row.className = "card-task-completed";

    const effCat = effectiveCategoryName(task, activeCategoryNames);
    const catObj = categoryFor(effCat);

    row.innerHTML = `
        <input type="checkbox" class="custom-checkbox" checked aria-label="Desmarcar tarefa">
        <div style="flex: 1; min-width: 0;">
            <div class="body-large" style="text-decoration: line-through; color: var(--color-on-surface-variant); font-weight: 600; white-space: nowrap; overflow: hidden; text-overflow: ellipsis;">
                ${escapeHtml(task.title)}
            </div>
            <div style="display: flex; align-items: center; gap: 8px; margin-top: 6px;">
                <span class="category-badge" style="background-color: ${catObj.container}; color: ${catObj.content};">
                    <span class="category-dot" style="background-color: ${catObj.content};"></span>
                    ${escapeHtml(effCat)}
                </span>
                <span class="label-medium" style="color: var(--color-tertiary); text-transform: none;">
                    ${escapeHtml(task.doneAt || "Concluída")}
                </span>
            </div>
        </div>
        <span style="color: var(--color-tertiary); display: flex; align-items: center;">${SVGIcons.taskAlt}</span>
    `;

    const checkbox = row.querySelector(".custom-checkbox");
    checkbox.onclick = async (e) => {
        e.stopPropagation();
        const targetListId = task.listId || selectedListId;
        if (currentUser && targetListId) {
            await todoRepository.toggleTask(currentUser.uid, targetListId, task);
        }
    };

    row.onclick = () => {
        openTaskDetailScreen(task.id);
    };

    return row;
}

// --- TASK DETAIL SCREEN ---
function openTaskDetailScreen(taskId) {
    currentDetailTaskId = taskId;
    renderTaskDetailScreen();
    showScreen("detail");
}

function renderTaskDetailScreen() {
    const task = tasks.find(t => t.id === currentDetailTaskId);
    if (!task) {
        if (currentScreen === "detail") showScreen("tasks");
        return;
    }

    const activeCategoryNames = new Set(customCategories.map(c => c.name.trim().toLowerCase()).filter(Boolean));
    const effCat = effectiveCategoryName(task, activeCategoryNames);
    const catObj = categoryFor(effCat);

    document.getElementById("detail-title").textContent = task.title;
    document.getElementById("detail-description").textContent = task.description || "Sem descrição.";
    document.getElementById("detail-due-label").textContent = task.dueLabel || "Hoje";

    const statusBadge = document.getElementById("detail-status-badge");
    statusBadge.textContent = task.done ? "● CONCLUÍDA" : "● EM ANDAMENTO";

    const checkbox = document.getElementById("detail-checkbox");
    checkbox.checked = task.done;

    const catBadgeContainer = document.getElementById("detail-category-badge-container");
    catBadgeContainer.innerHTML = `
        <span class="category-badge" style="background-color: ${catObj.container}; color: ${catObj.content}; padding: 6px 12px; font-size: 0.85rem;">
            <span class="category-dot" style="background-color: ${catObj.content}; width: 8px; height: 8px;"></span>
            ${escapeHtml(effCat)}
        </span>
    `;

    const fmt = (ts) => {
        if (!ts) return "—";
        const d = new Date(ts);
        const day = String(d.getDate()).padStart(2, "0");
        const month = String(d.getMonth() + 1).padStart(2, "0");
        const hours = String(d.getHours()).padStart(2, "0");
        const mins = String(d.getMinutes()).padStart(2, "0");
        return `${day}/${month} ${hours}:${mins}`;
    };

    document.getElementById("detail-created-at").textContent = fmt(task.createdAt);
    document.getElementById("detail-updated-at").textContent = fmt(task.updatedAt);

    const toggleBtn = document.getElementById("detail-btn-toggle");
    toggleBtn.innerHTML = `${SVGIcons.checkCircle} <span>${task.done ? "Reabrir tarefa" : "Concluir tarefa"}</span>`;
}

// --- NEW / EDIT TASK SCREEN ---
function openNewTaskScreen(taskToEdit = null) {
    editingTask = taskToEdit;

    document.getElementById("new-screen-title").textContent = editingTask ? "Editar Tarefa" : "Nova Tarefa";
    document.getElementById("new-header-title").textContent = editingTask ? "Atualizar Tarefa" : "Criar Nova Tarefa";

    newTaskState.targetListId = editingTask ? (editingTask.listId || selectedListId) : selectedListId;
    newTaskState.title = editingTask ? editingTask.title : "";
    newTaskState.description = editingTask ? editingTask.description : "";

    const availableCategories = buildTaskBarCategories(customCategories).map(c => c.name);
    newTaskState.selectedCategoryLabel = editingTask ? effectiveCategoryName(editingTask) : (availableCategories[0] || "Geral");

    // Parse existing time if editing
    if (editingTask && editingTask.dueLabel) {
        const afterComma = editingTask.dueLabel.split(",")[1]?.trim() || "";
        const timeMatch = afterComma.match(/^(\d{1,2}):(\d{2})$/);
        if (timeMatch) {
            newTaskState.hour = parseInt(timeMatch[1], 10);
            newTaskState.minute = parseInt(timeMatch[2], 10);
        } else {
            newTaskState.hour = null;
            newTaskState.minute = 0;
        }
    } else {
        newTaskState.hour = null;
        newTaskState.minute = 0;
    }

    renderNewTaskScreen();
    showScreen("new");
}

function renderNewTaskScreen() {
    const titleInput = document.getElementById("new-title");
    titleInput.value = newTaskState.title;
    document.getElementById("new-title-counter").textContent = `${newTaskState.title.length}/80`;
    document.getElementById("new-description").value = newTaskState.description;

    // Render List selector chips
    const listsChipsContainer = document.getElementById("new-lists-chips");
    listsChipsContainer.innerHTML = "";

    const availableLists = lists.filter(l => !l.privateList || l.id === unlockedPrivateListId);
    availableLists.forEach(l => {
        const isSelected = newTaskState.targetListId === l.id;
        const chip = document.createElement("button");
        chip.type = "button";
        chip.className = `filter-chip ${isSelected ? "selected" : ""}`;
        chip.textContent = l.title;
        chip.onclick = () => {
            newTaskState.targetListId = l.id;
            renderNewTaskScreen();
        };
        listsChipsContainer.appendChild(chip);
    });

    // Render Category selector chips
    const catChipsContainer = document.getElementById("new-categories-chips");
    catChipsContainer.innerHTML = "";

    const availableCatNames = buildTaskBarCategories(customCategories).map(c => c.name);
    availableCatNames.forEach(catLabel => {
        const isSelected = newTaskState.selectedCategoryLabel.toLowerCase() === catLabel.toLowerCase();
        const chip = document.createElement("button");
        chip.type = "button";
        chip.className = `filter-chip ${isSelected ? "selected" : ""}`;
        chip.innerHTML = `${isSelected ? SVGIcons.check + ' ' : ''}${escapeHtml(catLabel)}`;
        chip.onclick = () => {
            newTaskState.selectedCategoryLabel = catLabel;
            renderNewTaskScreen();
        };
        catChipsContainer.appendChild(chip);
    });

    // Date/Time display values
    const dateVal = newTaskState.dateMillis ? new Date(newTaskState.dateMillis).toLocaleDateString("pt-BR", { day: "2-digit", month: "short" }) : (editingTask ? (editingTask.dueLabel.split(",")[0] || "Hoje") : "Hoje");
    document.getElementById("picker-date-val").textContent = dateVal;

    const timeVal = newTaskState.hour !== null ? `${String(newTaskState.hour).padStart(2, '0')}:${String(newTaskState.minute).padStart(2, '0')}` : (editingTask ? (editingTask.dueLabel.split(",")[1]?.trim() || "Definir") : "Definir");
    document.getElementById("picker-time-val").textContent = timeVal;
}

// --- SETTINGS SCREEN ---
function renderSettingsScreen() {
    if (!currentUser) return;

    document.getElementById("settings-username").textContent = currentUser.username || "Usuário";
    document.getElementById("settings-handle").textContent = `@${currentUser.username || "usuario"}`;
    document.getElementById("settings-avatar").textContent = getInitials(currentUser.username);

    showScreen("settings");
}

// ==================== ACTIONS & EVENT HANDLERS ====================

function selectList(listId) {
    const target = lists.find(l => l.id === listId);
    if (!target) return;

    if (target.privateList) {
        if (listId === selectedListId && listId === unlockedPrivateListId) {
            return;
        }

        requestPrivateAccess(listId, () => {
            selectedListId = listId;
            observeCurrentListTasks();
        });
    } else {
        unlockedPrivateListId = "";
        selectedListId = listId;
        observeCurrentListTasks();
    }
}

function requestPrivateAccess(listId, onGranted) {
    window.objectPrivateAccess.authenticate({
        title: "Lista privada",
        subtitle: "Confirme sua identidade para abrir esta lista",
        passwordConfirmHandler: async (password) => {
            if (!currentUser) return false;
            const res = await authRepository.loginWithUsernameAndPassword(currentUser.username, password);
            return res.success;
        }
    }).then(res => {
        if (res.success) {
            unlockedPrivateListId = listId;
            onGranted();
        }
    });
}

function setupEventListeners() {
    // --- Enter Key Submit Helpers ---
    document.getElementById("login-username").onkeydown = (e) => { if (e.key === "Enter") document.getElementById("login-btn-submit").click(); };
    document.getElementById("login-password").onkeydown = (e) => { if (e.key === "Enter") document.getElementById("login-btn-submit").click(); };
    document.getElementById("signup-username").onkeydown = (e) => { if (e.key === "Enter") document.getElementById("signup-btn-submit").click(); };
    document.getElementById("signup-password").onkeydown = (e) => { if (e.key === "Enter") document.getElementById("signup-btn-submit").click(); };
    document.getElementById("signup-confirm-password").onkeydown = (e) => { if (e.key === "Enter") document.getElementById("signup-btn-submit").click(); };

    // --- Login ---
    const loginTogglePw = document.getElementById("login-toggle-pw");
    const loginPwInput = document.getElementById("login-password");
    let loginPwVisible = false;
    loginTogglePw.onclick = () => {
        loginPwVisible = !loginPwVisible;
        loginPwInput.type = loginPwVisible ? "text" : "password";
        loginTogglePw.innerHTML = loginPwVisible ? SVGIcons.visibilityOff : SVGIcons.visibility;
    };

    document.getElementById("login-btn-create").onclick = () => showScreen("signup");

    document.getElementById("login-btn-submit").onclick = async () => {
        const username = document.getElementById("login-username").value;
        const password = loginPwInput.value;
        const errorEl = document.getElementById("login-error");

        errorEl.classList.add("hidden");
        const btn = document.getElementById("login-btn-submit");
        btn.disabled = true;
        btn.querySelector(".btn-label").textContent = "Entrando...";

        try {
            const res = await authRepository.loginWithUsernameAndPassword(username, password);
            if (res.success) {
                currentUser = res.profile;
                onUserLoggedIn();
            } else {
                errorEl.textContent = res.error;
                errorEl.classList.remove("hidden");
            }
        } catch (err) {
            errorEl.textContent = err.message || "Erro de conexão";
            errorEl.classList.remove("hidden");
        } finally {
            btn.disabled = false;
            btn.querySelector(".btn-label").textContent = "Entrar";
        }
    };

    // --- Signup ---
    document.getElementById("signup-btn-back").onclick = () => showScreen("login");
    document.getElementById("signup-btn-login").onclick = () => showScreen("login");

    const signupTogglePw1 = document.getElementById("signup-toggle-pw1");
    const signupPw1 = document.getElementById("signup-password");
    let signupPw1Visible = false;
    signupTogglePw1.onclick = () => {
        signupPw1Visible = !signupPw1Visible;
        signupPw1.type = signupPw1Visible ? "text" : "password";
        signupTogglePw1.innerHTML = signupPw1Visible ? SVGIcons.visibilityOff : SVGIcons.visibility;
    };

    const signupTogglePw2 = document.getElementById("signup-toggle-pw2");
    const signupPw2 = document.getElementById("signup-confirm-password");
    let signupPw2Visible = false;
    signupTogglePw2.onclick = () => {
        signupPw2Visible = !signupPw2Visible;
        signupPw2.type = signupPw2Visible ? "text" : "password";
        signupTogglePw2.innerHTML = signupPw2Visible ? SVGIcons.visibilityOff : SVGIcons.visibility;
    };

    document.getElementById("signup-btn-submit").onclick = async () => {
        const username = document.getElementById("signup-username").value;
        const password = signupPw1.value;
        const confirmPw = signupPw2.value;
        const errorEl = document.getElementById("signup-error");

        errorEl.classList.add("hidden");

        if (password !== confirmPw) {
            errorEl.textContent = "As senhas não coincidem";
            errorEl.classList.remove("hidden");
            return;
        }

        const btn = document.getElementById("signup-btn-submit");
        btn.disabled = true;
        btn.querySelector(".btn-label").textContent = "Salvando...";

        try {
            const res = await authRepository.signUpWithUsernameAndPassword(username, password);
            if (res.success) {
                currentUser = res.profile;
                onUserLoggedIn();
            } else {
                errorEl.textContent = res.error;
                errorEl.classList.remove("hidden");
            }
        } catch (err) {
            errorEl.textContent = err.message || "Erro ao cadastrar";
            errorEl.classList.remove("hidden");
        } finally {
            btn.disabled = false;
            btn.querySelector(".btn-label").textContent = "Criar minha conta";
        }
    };

    // --- Tasks Screen Search & Actions ---
    const searchInput = document.getElementById("tasks-search-input");
    const searchClear = document.getElementById("tasks-search-clear");
    searchInput.oninput = () => {
        searchQuery = searchInput.value;
        if (searchQuery) searchClear.classList.remove("hidden");
        else searchClear.classList.add("hidden");
        renderTaskListScreen();
    };
    searchClear.onclick = () => {
        searchInput.value = "";
        searchQuery = "";
        searchClear.classList.add("hidden");
        renderTaskListScreen();
    };

    document.getElementById("toggle-completed-btn").onclick = () => {
        showCompleted = !showCompleted;
        renderTaskListScreen();
    };

    document.getElementById("fab-new-task").onclick = () => openNewTaskScreen(null);

    document.getElementById("tasks-avatar-btn").onclick = () => renderSettingsScreen();

    // --- Detail Screen Actions ---
    document.getElementById("detail-btn-back").onclick = () => showScreen("tasks");

    document.getElementById("detail-btn-toggle").onclick = async () => {
        const task = tasks.find(t => t.id === currentDetailTaskId);
        if (task && currentUser) {
            const targetListId = task.listId || selectedListId;
            await todoRepository.toggleTask(currentUser.uid, targetListId, task);
            renderTaskDetailScreen();
            renderTaskListScreen();
        }
    };

    document.getElementById("detail-checkbox").onclick = async (e) => {
        e.preventDefault();
        const task = tasks.find(t => t.id === currentDetailTaskId);
        if (task && currentUser) {
            const targetListId = task.listId || selectedListId;
            await todoRepository.toggleTask(currentUser.uid, targetListId, task);
            renderTaskDetailScreen();
            renderTaskListScreen();
        }
    };

    document.getElementById("detail-btn-edit").onclick = () => {
        const task = tasks.find(t => t.id === currentDetailTaskId);
        if (task) openNewTaskScreen(task);
    };
    document.getElementById("detail-btn-edit-top").onclick = () => {
        const task = tasks.find(t => t.id === currentDetailTaskId);
        if (task) openNewTaskScreen(task);
    };

    document.getElementById("detail-btn-delete").onclick = async () => {
        const task = tasks.find(t => t.id === currentDetailTaskId);
        if (task && currentUser) {
            const targetListId = task.listId || selectedListId;
            await todoRepository.deleteTask(currentUser.uid, targetListId, task.id);
            showScreen("tasks");
        }
    };

    // --- New / Edit Task Screen Actions ---
    document.getElementById("new-btn-back").onclick = () => showScreen("tasks");
    document.getElementById("new-btn-cancel").onclick = () => showScreen("tasks");

    const newTitleInput = document.getElementById("new-title");
    newTitleInput.oninput = () => {
        newTaskState.title = newTitleInput.value;
        document.getElementById("new-title-counter").textContent = `${newTaskState.title.length}/80`;
        document.getElementById("new-title-error").classList.add("hidden");
    };

    document.getElementById("new-description").oninput = (e) => {
        newTaskState.description = e.target.value;
    };

    // Date & Time pickers with robust programmatic showPicker triggers on card click
    const nativeDatePicker = document.getElementById("native-date-picker");
    document.getElementById("picker-date-btn").onclick = () => {
        if (nativeDatePicker.showPicker) {
            nativeDatePicker.showPicker();
        } else {
            nativeDatePicker.click();
        }
    };
    nativeDatePicker.onchange = () => {
        if (nativeDatePicker.value) {
            const parts = nativeDatePicker.value.split("-");
            const dateObj = new Date(parts[0], parts[1] - 1, parts[2]);
            newTaskState.dateMillis = dateObj.getTime();
            renderNewTaskScreen();
        }
    };

    const nativeTimePicker = document.getElementById("native-time-picker");
    document.getElementById("picker-time-btn").onclick = () => {
        if (nativeTimePicker.showPicker) {
            nativeTimePicker.showPicker();
        } else {
            nativeTimePicker.click();
        }
    };
    nativeTimePicker.onchange = () => {
        if (nativeTimePicker.value) {
            const parts = nativeTimePicker.value.split(":");
            newTaskState.hour = parseInt(parts[0], 10);
            newTaskState.minute = parseInt(parts[1], 10);
            renderNewTaskScreen();
        }
    };

    document.getElementById("new-btn-save").onclick = async () => {
        if (!newTaskState.title.trim()) {
            document.getElementById("new-title-error").classList.remove("hidden");
            return;
        }

        const targetId = newTaskState.targetListId || selectedListId || lists[0]?.id;
        const targetIsPrivate = lists.find(l => l.id === targetId)?.privateList === true;

        if (!currentUser || !targetId) return;
        if (targetIsPrivate && targetId !== unlockedPrivateListId) return;

        const dateLabel = newTaskState.dateMillis ? new Date(newTaskState.dateMillis).toLocaleDateString("pt-BR", { day: "2-digit", month: "short" }) : (editingTask ? (editingTask.dueLabel.split(",")[0] || "Hoje") : "Hoje");
        const resolvedTime = newTaskState.hour !== null ? `${String(newTaskState.hour).padStart(2, '0')}:${String(newTaskState.minute).padStart(2, '0')}` : (editingTask ? (editingTask.dueLabel.split(",")[1]?.trim() || null) : null);
        const due = resolvedTime ? `${dateLabel}, ${resolvedTime}` : dateLabel;

        const chosenCategory = newTaskState.selectedCategoryLabel.trim() || "Geral";
        const matchedCat = customCategories.find(c => c.name.trim().toLowerCase() === chosenCategory.toLowerCase());

        const payload = {
            ...(editingTask || {}),
            listId: targetId,
            title: newTaskState.title.trim(),
            description: newTaskState.description.trim(),
            categoryName: chosenCategory,
            customCategoryId: matchedCat ? matchedCat.id : null,
            customCategoryName: chosenCategory,
            dueLabel: due,
            reminderLabel: null
        };

        if (editingTask && editingTask.id) {
            await todoRepository.updateTask(currentUser.uid, targetId, payload, editingTask.listId);
        } else {
            await todoRepository.addTask(currentUser.uid, targetId, payload);
        }

        const isGeneralSelected = lists.find(l => l.id === selectedListId)?.title.toLowerCase() === "geral";
        if (!isGeneralSelected) {
            selectedListId = targetId;
        }

        editingTask = null;
        showScreen("tasks");
    };

    // --- Settings Actions ---
    document.getElementById("settings-btn-back").onclick = () => showScreen("tasks");
    document.getElementById("settings-btn-logout").onclick = () => {
        authRepository.logout();
    };

    document.querySelectorAll(".theme-option").forEach(btn => {
        btn.onclick = () => applyTheme(btn.getAttribute("data-mode"));
    });

    // Delete Account Modal
    const deleteAccountModal = document.getElementById("modal-delete-account");
    const deleteAccountPw = document.getElementById("delete-account-password");
    const deleteAccountError = document.getElementById("delete-account-error");
    const deleteAccountConfirmBtn = document.getElementById("delete-account-confirm-btn");
    const deleteAccountTogglePw = document.getElementById("delete-account-toggle-pw");

    let delPwVisible = false;
    deleteAccountTogglePw.onclick = () => {
        delPwVisible = !delPwVisible;
        deleteAccountPw.type = delPwVisible ? "text" : "password";
        deleteAccountTogglePw.innerHTML = delPwVisible ? SVGIcons.visibilityOff : SVGIcons.visibility;
    };

    document.getElementById("settings-btn-delete-account").onclick = () => {
        deleteAccountPw.value = "";
        deleteAccountError.classList.add("hidden");
        deleteAccountModal.classList.remove("hidden");
    };

    document.getElementById("delete-account-cancel-btn").onclick = () => {
        deleteAccountModal.classList.add("hidden");
    };

    deleteAccountConfirmBtn.onclick = async () => {
        const password = deleteAccountPw.value;
        deleteAccountError.classList.add("hidden");

        if (!password) {
            deleteAccountError.textContent = "Digite sua senha para confirmar.";
            deleteAccountError.classList.remove("hidden");
            return;
        }

        deleteAccountConfirmBtn.disabled = true;
        deleteAccountConfirmBtn.textContent = "Excluindo...";

        const res = await authRepository.deleteAccount(currentUser.uid, password);
        deleteAccountConfirmBtn.disabled = false;
        deleteAccountConfirmBtn.textContent = "Excluir";

        if (res.success) {
            deleteAccountModal.classList.add("hidden");
            onUserLoggedOut();
        } else {
            deleteAccountError.textContent = res.error;
            deleteAccountError.classList.remove("hidden");
        }
    };

    // --- MODALS FOR LISTS & CATEGORIES ---
    setupModalListeners();
}

// --- MODAL CONTROLLERS ---
function setupModalListeners() {
    // New List Modal
    const newListModal = document.getElementById("modal-new-list");
    const newListNameInput = document.getElementById("modal-new-list-name");
    const newListPrivateInput = document.getElementById("modal-new-list-private");
    newListNameInput.onkeydown = (e) => { if (e.key === "Enter") document.getElementById("modal-new-list-confirm").click(); };

    window.openNewListModal = () => {
        newListNameInput.value = "";
        newListPrivateInput.checked = false;
        newListModal.classList.remove("hidden");
        newListNameInput.focus();
    };

    document.getElementById("modal-new-list-cancel").onclick = () => newListModal.classList.add("hidden");
    document.getElementById("modal-new-list-confirm").onclick = async () => {
        const name = newListNameInput.value.trim();
        const isPrivate = newListPrivateInput.checked;
        if (name && currentUser) {
            newListModal.classList.add("hidden");
            const res = await todoRepository.createList(currentUser.uid, name, isPrivate);
            if (res.success && res.list) {
                if (res.list.privateList) {
                    requestPrivateAccess(res.list.id, () => {
                        selectedListId = res.list.id;
                        observeCurrentListTasks();
                    });
                } else {
                    selectedListId = res.list.id;
                    observeCurrentListTasks();
                }
            }
        }
    };

    // Edit List Modal
    const editListModal = document.getElementById("modal-edit-list");
    const editListNameInput = document.getElementById("modal-edit-list-name");
    const editListPrivateInput = document.getElementById("modal-edit-list-private");
    editListNameInput.onkeydown = (e) => { if (e.key === "Enter") document.getElementById("modal-edit-list-save").click(); };

    window.openEditListModal = (listObj) => {
        modalTargetList = listObj;
        editListNameInput.value = listObj.title;
        editListPrivateInput.checked = listObj.privateList === true;
        editListModal.classList.remove("hidden");
    };

    document.getElementById("modal-edit-list-cancel").onclick = () => editListModal.classList.add("hidden");
    document.getElementById("modal-edit-list-save").onclick = async () => {
        const newTitle = editListNameInput.value.trim();
        const isPrivate = editListPrivateInput.checked;

        if (newTitle && modalTargetList && currentUser) {
            editListModal.classList.add("hidden");

            const updateAction = async () => {
                if (isPrivate && selectedListId === modalTargetList.id) unlockedPrivateListId = modalTargetList.id;
                if (!isPrivate && unlockedPrivateListId === modalTargetList.id) unlockedPrivateListId = "";
                await todoRepository.updateList(currentUser.uid, modalTargetList.id, newTitle, isPrivate);
            };

            if (modalTargetList.privateList) {
                window.objectPrivateAccess.authenticate({
                    title: "Editar lista privada",
                    subtitle: "Confirme sua identidade para salvar as alterações",
                    passwordConfirmHandler: async (pw) => (await authRepository.loginWithUsernameAndPassword(currentUser.username, pw)).success
                }).then(res => { if (res.success) updateAction(); });
            } else {
                updateAction();
            }
        }
    };

    document.getElementById("modal-edit-list-delete").onclick = () => {
        editListModal.classList.add("hidden");
        openConfirmDeleteModal("Excluir lista", `Excluir a lista "${modalTargetList.title}"?`, async () => {
            const deleteAction = async () => {
                if (selectedListId === modalTargetList.id) {
                    const fallback = lists.find(l => l.id !== modalTargetList.id && !l.privateList);
                    selectedListId = fallback ? fallback.id : "";
                }
                await todoRepository.deleteList(currentUser.uid, modalTargetList.id);
            };

            if (modalTargetList.privateList) {
                window.objectPrivateAccess.authenticate({
                    title: "Excluir lista privada",
                    subtitle: `Confirme sua identidade para excluir "${modalTargetList.title}"`,
                    passwordConfirmHandler: async (pw) => (await authRepository.loginWithUsernameAndPassword(currentUser.username, pw)).success
                }).then(res => { if (res.success) deleteAction(); });
            } else {
                deleteAction();
            }
        });
    };

    // New Category Modal
    const newCatModal = document.getElementById("modal-new-category");
    const newCatNameInput = document.getElementById("modal-new-cat-name");
    newCatNameInput.onkeydown = (e) => { if (e.key === "Enter") document.getElementById("modal-new-cat-confirm").click(); };

    window.openNewCategoryModal = () => {
        newCatNameInput.value = "";
        newCatModal.classList.remove("hidden");
        newCatNameInput.focus();
    };

    document.getElementById("modal-new-cat-cancel").onclick = () => newCatModal.classList.add("hidden");
    document.getElementById("modal-new-cat-confirm").onclick = async () => {
        const name = newCatNameInput.value.trim();
        if (name && currentUser) {
            newCatModal.classList.add("hidden");
            await todoRepository.createCategory(currentUser.uid, name);
        }
    };

    // Edit Category Modal
    const editCatModal = document.getElementById("modal-edit-category");
    const editCatNameInput = document.getElementById("modal-edit-cat-name");
    editCatNameInput.onkeydown = (e) => { if (e.key === "Enter") document.getElementById("modal-edit-cat-save").click(); };

    window.openEditCategoryModal = (catObj) => {
        modalTargetCategory = catObj;
        editCatNameInput.value = catObj.name;
        editCatModal.classList.remove("hidden");
    };

    document.getElementById("modal-edit-cat-cancel").onclick = () => editCatModal.classList.add("hidden");
    document.getElementById("modal-edit-cat-save").onclick = async () => {
        const newName = editCatNameInput.value.trim();
        if (newName && modalTargetCategory && currentUser) {
            editCatModal.classList.add("hidden");
            await todoRepository.renameCategory(currentUser.uid, modalTargetCategory.id, newName);
            if (filterCategoryName && filterCategoryName.toLowerCase() === modalTargetCategory.name.toLowerCase()) {
                filterCategoryName = newName;
            }
        }
    };

    document.getElementById("modal-edit-cat-delete").onclick = () => {
        editCatModal.classList.add("hidden");
        openConfirmDeleteModal("Excluir categoria", `Excluir a categoria "${modalTargetCategory.name}"? As tarefas nela passarão para "Geral".`, async () => {
            if (currentUser && modalTargetCategory) {
                if (filterCategoryName && filterCategoryName.toLowerCase() === modalTargetCategory.name.toLowerCase()) {
                    filterCategoryName = null;
                }
                hiddenCategoryKeys.push(modalTargetCategory.id);
                hiddenCategoryKeys.push(modalTargetCategory.name.trim().toLowerCase());
                await todoRepository.deleteCategory(currentUser.uid, modalTargetCategory.id);
            }
        });
    };
}

function openConfirmDeleteModal(title, msg, onConfirm) {
    const modal = document.getElementById("modal-confirm-delete");
    document.getElementById("modal-confirm-delete-title").textContent = title;
    document.getElementById("modal-confirm-delete-msg").textContent = msg;

    const cancelBtn = document.getElementById("modal-confirm-delete-cancel");
    const okBtn = document.getElementById("modal-confirm-delete-ok");

    modal.classList.remove("hidden");

    const cleanup = () => {
        modal.classList.add("hidden");
        cancelBtn.onclick = null;
        okBtn.onclick = null;
    };

    cancelBtn.onclick = cleanup;
    okBtn.onclick = () => {
        cleanup();
        onConfirm();
    };
}

function escapeHtml(str) {
    if (!str) return "";
    return String(str)
        .replace(/&/g, "&amp;")
        .replace(/</g, "&lt;")
        .replace(/>/g, "&gt;")
        .replace(/"/g, "&quot;")
        .replace(/'/g, "&#039;");
}
