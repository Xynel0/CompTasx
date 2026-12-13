class TodoRepository {
    constructor() {
        this.initialCategoryNames = ["Trabalho", "Estudos", "Pessoal", "Saúde"];
    }

    get db() {
        return firebase.firestore();
    }

    userDoc(uid) {
        return this.db.collection("users").doc(uid);
    }

    listsCollection(uid) {
        return this.db.collection(`users/${uid}/lists`);
    }

    tasksCollection(uid, listId) {
        return this.db.collection(`users/${uid}/lists/${listId}/tasks`);
    }

    categoriesCollection(uid) {
        return this.db.collection(`users/${uid}/categories`);
    }

    observeLists(uid, callback) {
        return this.listsCollection(uid).onSnapshot((snap) => {
            const items = snap.docs.map(docSnap => {
                const data = docSnap.data() || {};
                const rawId = (data.id || docSnap.id || "").toString().trim() || docSnap.id;
                const title = (data.title || "").trim();
                if (!title) return null;
                return {
                    id: rawId,
                    title: title,
                    createdAt: typeof data.createdAt === "number" ? data.createdAt : 0,
                    privateList: data.privateList === true
                };
            }).filter(Boolean);

            items.sort((a, b) => {
                if (a.privateList !== b.privateList) {
                    return a.privateList ? 1 : -1;
                }
                return a.createdAt - b.createdAt;
            });

            callback(items);
        }, (err) => {
            console.error("Error observing lists:", err);
            callback([]);
        });
    }

    async createList(uid, title, isPrivate = false) {
        const clean = (title || "").trim();
        if (!clean) {
            return { success: false, error: "Informe o nome da lista" };
        }
        try {
            const now = Date.now();
            const ref = this.listsCollection(uid).doc();
            const list = {
                id: ref.id,
                title: clean,
                createdAt: now,
                privateList: isPrivate === true
            };
            await ref.set(list);
            return { success: true, list };
        } catch (e) {
            console.error("createList error:", e);
            return { success: false, error: e.message || "Erro ao criar lista" };
        }
    }

    async updateList(uid, listId, newTitle, isPrivate) {
        const clean = (newTitle || "").trim();
        if (!clean) {
            return { success: false, error: "Informe o nome da lista" };
        }
        try {
            const docRef = this.listsCollection(uid).doc(listId);
            const snap = await docRef.get();
            const currentTitle = (snap.exists ? snap.data().title || "" : "").trim();
            if (currentTitle.toLowerCase() === "geral") {
                return { success: false, error: "A lista Geral não pode ser editada" };
            }
            await docRef.update({ title: clean, privateList: isPrivate === true });
            return { success: true };
        } catch (e) {
            console.error("updateList error:", e);
            return { success: false, error: e.message || "Erro ao atualizar lista" };
        }
    }

    async deleteList(uid, listId) {
        try {
            const docRef = this.listsCollection(uid).doc(listId);
            const snap = await docRef.get();
            const currentTitle = (snap.exists ? snap.data().title || "" : "").trim();
            if (currentTitle.toLowerCase() === "geral") {
                return { success: false, error: "A lista Geral não pode ser excluída" };
            }

            const tasksSnap = await this.tasksCollection(uid, listId).get();
            for (const taskDoc of tasksSnap.docs) {
                await taskDoc.ref.delete();
            }
            await docRef.delete();
            return { success: true };
        } catch (e) {
            console.error("deleteList error:", e);
            return { success: false, error: e.message || "Erro ao excluir lista" };
        }
    }

    async ensureDefaultPrivateListOnce(uid) {
        if (!uid) return;
        try {
            const userRef = this.userDoc(uid);
            const userSnap = await userRef.get();
            if (userSnap.exists && userSnap.data().defaultPrivateListSeeded === true) return;

            const listRef = this.listsCollection(uid).doc(window.CompTasxModels.PRIVATE_LIST_ID);
            const listSnap = await listRef.get();
            if (!listSnap.exists) {
                await listRef.set({
                    id: window.CompTasxModels.PRIVATE_LIST_ID,
                    title: window.CompTasxModels.PRIVATE_LIST_TITLE,
                    createdAt: Date.now(),
                    privateList: true
                });
            }
            await userRef.update({ defaultPrivateListSeeded: true });
        } catch (e) {
            console.error("ensureDefaultPrivateListOnce error:", e);
        }
    }

    async seedDefaultCategoriesIfNeeded(uid) {
        if (!uid) return;
        try {
            const userRef = this.userDoc(uid);
            const snap = await userRef.get();
            if (snap.exists && snap.data().defaultCategoriesSeeded === true) return;

            const catCol = this.categoriesCollection(uid);
            const existing = await catCol.limit(1).get();
            if (existing.empty) {
                const now = Date.now();
                for (let idx = 0; idx < this.initialCategoryNames.length; idx++) {
                    const catName = this.initialCategoryNames[idx];
                    const newDoc = catCol.doc();
                    await newDoc.set({
                        id: newDoc.id,
                        name: catName,
                        createdAt: now + idx
                    });
                }
            }
            await userRef.update({ defaultCategoriesSeeded: true });
        } catch (e) {
            console.error("seedDefaultCategoriesIfNeeded error:", e);
        }
    }

    observeCategories(uid, callback) {
        return this.categoriesCollection(uid).onSnapshot((snap) => {
            const items = snap.docs.map(docSnap => {
                const data = docSnap.data() || {};
                const rawId = (data.id || docSnap.id || "").toString().trim() || docSnap.id;
                const name = (data.name || "").trim();
                if (!name || name.toLowerCase() === "geral") return null;
                return {
                    id: rawId,
                    name: name,
                    createdAt: typeof data.createdAt === "number" ? data.createdAt : 0
                };
            }).filter(Boolean);

            items.sort((a, b) => a.createdAt - b.createdAt);
            callback(items);
        }, (err) => {
            console.error("Error observing categories:", err);
            callback([]);
        });
    }

    async createCategory(uid, name) {
        const clean = (name || "").trim();
        if (!clean) {
            return { success: false, error: "Informe o nome da categoria" };
        }
        if (clean.toLowerCase() === "geral") {
            return { success: false, error: "A categoria Geral já é padrão" };
        }
        try {
            const col = this.categoriesCollection(uid);
            const existing = await col.get();
            const duplicate = existing.docs.some(docSnap => {
                const docName = (docSnap.data().name || "").trim();
                return docName.toLowerCase() === clean.toLowerCase();
            });
            if (duplicate) {
                return { success: false, error: "Já existe uma categoria com esse nome" };
            }
            const now = Date.now();
            const ref = col.doc();
            const category = { id: ref.id, name: clean, createdAt: now };
            await ref.set(category);
            return { success: true, category };
        } catch (e) {
            console.error("createCategory error:", e);
            return { success: false, error: e.message || "Erro ao criar categoria" };
        }
    }

    async renameCategory(uid, categoryId, newName) {
        const clean = (newName || "").trim();
        if (!clean) {
            return { success: false, error: "Informe o nome da categoria" };
        }
        if (clean.toLowerCase() === "geral") {
            return { success: false, error: "Nome reservado para a categoria Geral" };
        }
        if (["fixed_geral", "fixed_none"].includes(categoryId.toLowerCase())) {
            return { success: false, error: "A categoria Geral não pode ser editada" };
        }
        if (!uid || !categoryId) {
            return { success: false, error: "Categoria inválida" };
        }

        try {
            const col = this.categoriesCollection(uid);
            const snap = await col.get();
            const targetDoc = snap.docs.find(d => {
                const rawId = (d.data().id || "").toString().trim();
                return d.id === categoryId || rawId === categoryId;
            });

            if (!targetDoc) {
                return { success: false, error: "Categoria não encontrada" };
            }

            const oldName = (targetDoc.data().name || "").trim();
            const conflict = snap.docs.some(d => {
                return d.id !== targetDoc.id && (d.data().name || "").trim().toLowerCase() === clean.toLowerCase();
            });
            if (conflict) {
                return { success: false, error: "Já existe uma categoria com esse nome" };
            }

            await targetDoc.ref.update({ name: clean });

            if (oldName && oldName.toLowerCase() !== clean.toLowerCase()) {
                const listsSnap = await this.listsCollection(uid).get();
                for (const listDoc of listsSnap.docs) {
                    const tasksSnap = await listDoc.ref.collection("tasks").get();
                    for (const tDoc of tasksSnap.docs) {
                        const tCustom = (tDoc.data().customCategoryName || "").trim();
                        const tCatName = (tDoc.data().categoryName || "").trim();
                        if (tCustom.toLowerCase() === oldName.toLowerCase() || tCatName.toLowerCase() === oldName.toLowerCase()) {
                            await tDoc.ref.update({
                                customCategoryName: clean,
                                categoryName: clean
                            });
                        }
                    }
                }
            }

            return { success: true };
        } catch (e) {
            console.error("renameCategory error:", e);
            return { success: false, error: e.message || "Erro ao renomear categoria" };
        }
    }

    async deleteCategory(uid, categoryId) {
        if (["fixed_geral", "fixed_none", "geral"].includes((categoryId || "").trim().toLowerCase())) {
            return { success: true };
        }
        if (!uid || !categoryId) {
            return { success: false, error: "Categoria inválida" };
        }

        try {
            const col = this.categoriesCollection(uid);
            const snap = await col.get();
            const deletedNames = new Set();

            for (const docSnap of snap.docs) {
                const rawId = (docSnap.data().id || "").toString().trim();
                const docName = (docSnap.data().name || "").trim();
                const matchesId = docSnap.id === categoryId || rawId === categoryId;
                const matchesName = docName && (docName.toLowerCase() === categoryId.toLowerCase() || deletedNames.has(docName.toLowerCase()));

                if (matchesId || matchesName) {
                    if (docName) deletedNames.add(docName.toLowerCase());
                    await docSnap.ref.delete();
                }
            }

            if (deletedNames.size > 0) {
                const listsSnap = await this.listsCollection(uid).get();
                for (const listDoc of listsSnap.docs) {
                    const tasksSnap = await listDoc.ref.collection("tasks").get();
                    for (const tDoc of tasksSnap.docs) {
                        const tCustom = (tDoc.data().customCategoryName || "").trim().toLowerCase();
                        const tCatName = (tDoc.data().categoryName || "").trim().toLowerCase();
                        if ((tCustom && deletedNames.has(tCustom)) || (tCatName && deletedNames.has(tCatName))) {
                            await tDoc.ref.update({
                                customCategoryName: "Geral",
                                categoryName: "Geral"
                            });
                        }
                    }
                }
            }

            return { success: true };
        } catch (e) {
            console.error("deleteCategory error:", e);
            return { success: false, error: e.message || "Erro ao excluir categoria" };
        }
    }

    observeAllTasks(uid, callback) {
        const listUnsubs = new Map();
        const tasksByList = new Map();

        const emitMerged = () => {
            const merged = Array.from(tasksByList.values())
                .flat()
                .sort((a, b) => b.createdAt - a.createdAt);
            callback(merged);
        };

        const listsUnsub = this.listsCollection(uid).onSnapshot((snap) => {
            const currentPublicListIds = snap.docs
                .filter(d => d.data().privateList !== true && (d.data().title || "").trim().length > 0)
                .map(d => (d.data().id || d.id || "").toString().trim() || d.id);

            const currentSet = new Set(currentPublicListIds);

            for (const [listId, unsub] of listUnsubs.entries()) {
                if (!currentSet.has(listId)) {
                    unsub();
                    listUnsubs.delete(listId);
                    tasksByList.delete(listId);
                }
            }

            for (const listId of currentPublicListIds) {
                if (!listUnsubs.has(listId)) {
                    const unsub = this.tasksCollection(uid, listId).orderBy("createdAt", "desc").onSnapshot((tSnap) => {
                        const items = tSnap.docs.map(tDoc => this.parseTaskDoc(tDoc, listId));
                        tasksByList.set(listId, items);
                        emitMerged();
                    }, (err) => {
                        console.error(`Error observing tasks for list ${listId}:`, err);
                    });
                    listUnsubs.set(listId, unsub);
                }
            }

            emitMerged();
        }, (err) => {
            console.error("Error observing lists for all tasks:", err);
            callback([]);
        });

        return () => {
            listsUnsub();
            for (const unsub of listUnsubs.values()) {
                unsub();
            }
            listUnsubs.clear();
            tasksByList.clear();
        };
    }

    observeTasks(uid, listId, callback) {
        return this.tasksCollection(uid, listId).orderBy("createdAt", "desc").onSnapshot((snap) => {
            const items = snap.docs.map(tDoc => this.parseTaskDoc(tDoc, listId));
            callback(items);
        }, (err) => {
            console.error(`Error observing tasks for list ${listId}:`, err);
            callback([]);
        });
    }

    parseTaskDoc(docSnap, listId) {
        const data = docSnap.data() || {};
        const rawId = (data.id || docSnap.id || "").toString().trim() || docSnap.id;
        const rawCustom = (data.customCategoryName || "").trim();
        const rawCat = (data.categoryName || "").trim();
        const resolvedCat = rawCustom || rawCat || "Geral";

        return {
            id: rawId,
            listId: listId,
            title: data.title || "",
            description: data.description || "",
            categoryName: resolvedCat,
            customCategoryId: data.customCategoryId || null,
            customCategoryName: resolvedCat,
            dueLabel: data.dueLabel || "Hoje",
            done: data.done === true,
            doneAt: data.doneAt || null,
            urgent: data.urgent === true,
            reminderLabel: data.reminderLabel || null,
            createdAt: typeof data.createdAt === "number" ? data.createdAt : 0,
            updatedAt: typeof data.updatedAt === "number" ? data.updatedAt : 0
        };
    }

    async addTask(uid, listId, task) {
        try {
            const now = Date.now();
            const ref = this.tasksCollection(uid, listId).doc();
            const cat = task.customCategoryName || task.categoryName || "Geral";

            const payload = {
                id: ref.id,
                listId: listId,
                title: (task.title || "").trim(),
                description: (task.description || "").trim(),
                categoryName: cat,
                customCategoryId: task.customCategoryId || null,
                customCategoryName: cat,
                dueLabel: task.dueLabel || "Hoje",
                done: task.done === true,
                doneAt: task.doneAt || null,
                urgent: task.urgent === true,
                reminderLabel: task.reminderLabel || null,
                createdAt: now,
                updatedAt: now
            };

            await ref.set(payload);
            return { success: true, task: payload };
        } catch (e) {
            console.error("addTask error:", e);
            return { success: false, error: e.message || "Erro ao adicionar tarefa" };
        }
    }

    async updateTask(uid, listId, task, previousListId = null) {
        try {
            const now = Date.now();
            const cat = task.customCategoryName || task.categoryName || "Geral";
            const payload = {
                id: task.id,
                listId: listId,
                title: (task.title || "").trim(),
                description: (task.description || "").trim(),
                categoryName: cat,
                customCategoryId: task.customCategoryId || null,
                customCategoryName: cat,
                dueLabel: task.dueLabel || "Hoje",
                done: task.done === true,
                doneAt: task.doneAt || null,
                urgent: task.urgent === true,
                reminderLabel: task.reminderLabel || null,
                createdAt: task.createdAt || now,
                updatedAt: now
            };

            await this.db.collection(`users/${uid}/lists/${listId}/tasks`).doc(task.id).set(payload);

            const oldListId = (previousListId || "").trim();
            if (oldListId && oldListId !== listId && task.id) {
                await this.db.collection(`users/${uid}/lists/${oldListId}/tasks`).doc(task.id).delete().catch(() => {});
            }

            return { success: true };
        } catch (e) {
            console.error("updateTask error:", e);
            return { success: false, error: e.message || "Erro ao atualizar tarefa" };
        }
    }

    async toggleTask(uid, listId, task) {
        try {
            const nextDone = !task.done;
            const now = Date.now();
            const dateObj = new Date(now);
            const hours = String(dateObj.getHours()).padStart(2, "0");
            const minutes = String(dateObj.getMinutes()).padStart(2, "0");
            const doneAt = nextDone ? `Concluído às ${hours}:${minutes}` : null;

            await this.db.collection(`users/${uid}/lists/${listId}/tasks`).doc(task.id).update({
                done: nextDone,
                doneAt: doneAt,
                updatedAt: now
            });
            return { success: true };
        } catch (e) {
            console.error("toggleTask error:", e);
            return { success: false, error: e.message || "Erro ao alterar estado da tarefa" };
        }
    }

    async deleteTask(uid, listId, taskId) {
        try {
            await this.db.collection(`users/${uid}/lists/${listId}/tasks`).doc(taskId).delete();
            return { success: true };
        } catch (e) {
            console.error("deleteTask error:", e);
            return { success: false, error: e.message || "Erro ao excluir tarefa" };
        }
    }
}

window.TodoRepository = TodoRepository;
