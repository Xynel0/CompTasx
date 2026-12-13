package com.example.comptasx.data

import com.example.comptasx.model.CustomCategory
import com.example.comptasx.model.PRIVATE_LIST_ID
import com.example.comptasx.model.PRIVATE_LIST_TITLE
import com.example.comptasx.model.Task
import com.example.comptasx.model.TaskList
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class TodoRepository(
    private val firestore: FirebaseFirestore
) {
    private val initialCategoryNames = listOf("Trabalho", "Estudos", "Pessoal", "Saúde")

    private fun userDoc(uid: String) =
        firestore.collection("users").document(uid)

    private fun listsCollection(uid: String) =
        userDoc(uid).collection("lists")

    private fun tasksCollection(uid: String, listId: String) =
        listsCollection(uid).document(listId).collection("tasks")

    private fun categoriesCollection(uid: String) =
        userDoc(uid).collection("categories")

    fun observeLists(uid: String): Flow<List<TaskList>> = callbackFlow {
        val reg = listsCollection(uid)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val items = snap?.documents?.mapNotNull { doc ->
                    try {
                        val rawId = doc.get("id")?.toString()?.ifBlank { doc.id } ?: doc.id
                        val title = doc.getString("title")?.trim().orEmpty()
                        if (title.isBlank()) null
                        else TaskList(
                            id = rawId,
                            title = title,
                            createdAt = (doc.get("createdAt") as? Number)?.toLong() ?: 0L,
                            privateList = doc.getBoolean("privateList") == true
                        )
                    } catch (_: Exception) {
                        null
                    }
                }.orEmpty()
                trySend(items.sortedWith(compareBy({ it.privateList }, { it.createdAt })))
            }
        awaitClose { reg.remove() }
    }

    suspend fun createList(uid: String, title: String, isPrivate: Boolean = false): Result<TaskList> {
        val clean = title.trim()
        if (clean.isEmpty()) {
            return Result.failure(IllegalArgumentException("Informe o nome da lista"))
        }
        return try {
            val now = System.currentTimeMillis()
            val ref = listsCollection(uid).document()
            val list = TaskList(id = ref.id, title = clean, createdAt = now, privateList = isPrivate)
            ref.set(list).await()
            Result.success(list)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateList(uid: String, listId: String, newTitle: String, isPrivate: Boolean): Result<Unit> {
        val clean = newTitle.trim()
        if (clean.isEmpty()) {
            return Result.failure(IllegalArgumentException("Informe o nome da lista"))
        }
        return try {
            val docRef = listsCollection(uid).document(listId)
            val currentTitle = docRef.get().await().getString("title")?.trim().orEmpty()
            if (currentTitle.equals("Geral", ignoreCase = true)) {
                return Result.failure(IllegalArgumentException("A lista Geral não pode ser editada"))
            }
            docRef.update(mapOf("title" to clean, "privateList" to isPrivate)).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteList(uid: String, listId: String): Result<Unit> {
        return try {
            val docRef = listsCollection(uid).document(listId)
            val currentTitle = docRef.get().await().getString("title")?.trim().orEmpty()
            if (currentTitle.equals("Geral", ignoreCase = true)) {
                return Result.failure(IllegalArgumentException("A lista Geral não pode ser excluída"))
            }
            val tasksSnap = docRef.collection("tasks").get().await()
            for (taskDoc in tasksSnap.documents) {
                taskDoc.reference.delete().await()
            }
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Cria a lista privada padrão UMA vez para contas antigas.
     * Depois de marcada como criada, não é recriada (o usuário pode excluí-la).
     */
    suspend fun ensureDefaultPrivateListOnce(uid: String) {
        if (uid.isBlank()) return
        try {
            val userRef = userDoc(uid)
            if (userRef.get().await().getBoolean("defaultPrivateListSeeded") == true) return

            val listRef = listsCollection(uid).document(PRIVATE_LIST_ID)
            if (!listRef.get().await().exists()) {
                listRef.set(
                    mapOf(
                        "id" to PRIVATE_LIST_ID,
                        "title" to PRIVATE_LIST_TITLE,
                        "createdAt" to System.currentTimeMillis(),
                        "privateList" to true
                    )
                ).await()
            }
            userRef.update("defaultPrivateListSeeded", true).await()
        } catch (_: Exception) {
        }
    }

    suspend fun seedDefaultCategoriesIfNeeded(uid: String) {
        if (uid.isBlank()) return
        try {
            val ref = userDoc(uid)
            val snap = ref.get().await()
            if (snap.getBoolean("defaultCategoriesSeeded") == true) return

            val catCol = categoriesCollection(uid)
            val existing = catCol.limit(1).get().await()
            if (existing.isEmpty) {
                val now = System.currentTimeMillis()
                initialCategoryNames.forEachIndexed { idx, catName ->
                    val doc = catCol.document()
                    doc.set(
                        CustomCategory(
                            id = doc.id,
                            name = catName,
                            createdAt = now + idx
                        )
                    ).await()
                }
            }
            ref.update("defaultCategoriesSeeded", true).await()
        } catch (_: Exception) {
        }
    }

    fun observeCategories(uid: String): Flow<List<CustomCategory>> = callbackFlow {
        val reg = categoriesCollection(uid)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val items = snap?.documents?.mapNotNull { doc ->
                    try {
                        val rawId = doc.get("id")?.toString()?.ifBlank { doc.id } ?: doc.id
                        val name = doc.getString("name")?.trim().orEmpty()
                        if (name.isBlank() || name.equals("Geral", ignoreCase = true)) null
                        else CustomCategory(
                            id = rawId,
                            name = name,
                            createdAt = (doc.get("createdAt") as? Number)?.toLong() ?: 0L
                        )
                    } catch (_: Exception) {
                        null
                    }
                }.orEmpty()
                trySend(items.sortedBy { it.createdAt })
            }
        awaitClose { reg.remove() }
    }

    suspend fun createCategory(uid: String, name: String): Result<CustomCategory> {
        val clean = name.trim()
        if (clean.isEmpty()) {
            return Result.failure(IllegalArgumentException("Informe o nome da categoria"))
        }
        if (clean.equals("Geral", ignoreCase = true)) {
            return Result.failure(IllegalArgumentException("A categoria Geral já é padrão"))
        }
        return try {
            val col = categoriesCollection(uid)
            val existing = col.get().await()
            val duplicate = existing.documents.any { doc ->
                val docName = doc.getString("name")?.trim().orEmpty()
                docName.equals(clean, ignoreCase = true)
            }
            if (duplicate) {
                return Result.failure(IllegalArgumentException("Já existe uma categoria com esse nome"))
            }
            val now = System.currentTimeMillis()
            val ref = col.document()
            val category = CustomCategory(id = ref.id, name = clean, createdAt = now)
            ref.set(category).await()
            Result.success(category)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun renameCategory(uid: String, categoryId: String, newName: String): Result<Unit> {
        val clean = newName.trim()
        if (clean.isEmpty()) {
            return Result.failure(IllegalArgumentException("Informe o nome da categoria"))
        }
        if (clean.equals("Geral", ignoreCase = true)) {
            return Result.failure(IllegalArgumentException("Nome reservado para a categoria Geral"))
        }
        if (categoryId.equals("fixed_geral", ignoreCase = true) || categoryId.equals("fixed_none", ignoreCase = true)) {
            return Result.failure(IllegalArgumentException("A categoria Geral não pode ser editada"))
        }
        if (uid.isBlank() || categoryId.isBlank()) {
            return Result.failure(IllegalArgumentException("Categoria inválida"))
        }
        return try {
            val col = categoriesCollection(uid)
            val snap = col.get().await()
            val targetDoc = snap.documents.firstOrNull { doc ->
                val rawId = doc.get("id")?.toString()?.trim().orEmpty()
                doc.id == categoryId || rawId == categoryId
            } ?: return Result.failure(IllegalArgumentException("Categoria não encontrada"))

            val oldName = targetDoc.getString("name")?.trim().orEmpty()
            val conflict = snap.documents.any { doc ->
                doc.id != targetDoc.id &&
                        doc.getString("name")?.trim()?.equals(clean, ignoreCase = true) == true
            }
            if (conflict) {
                return Result.failure(IllegalArgumentException("Já existe uma categoria com esse nome"))
            }

            targetDoc.reference.update("name", clean).await()

            if (oldName.isNotBlank() && !oldName.equals(clean, ignoreCase = true)) {
                val listsSnap = listsCollection(uid).get().await()
                for (listDoc in listsSnap.documents) {
                    val tSnap = listDoc.reference.collection("tasks").get().await()
                    for (tDoc in tSnap.documents) {
                        val tCustom = tDoc.getString("customCategoryName")?.trim().orEmpty()
                        val tCatName = tDoc.getString("categoryName")?.trim().orEmpty()
                        val matchesOld = tCustom.equals(oldName, ignoreCase = true) ||
                                tCatName.equals(oldName, ignoreCase = true)
                        if (matchesOld) {
                            tDoc.reference.update(
                                mapOf(
                                    "customCategoryName" to clean,
                                    "categoryName" to clean
                                )
                            ).await()
                        }
                    }
                }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteCategory(uid: String, categoryId: String): Result<Unit> {
        if (
            categoryId.equals("fixed_geral", ignoreCase = true) ||
            categoryId.equals("fixed_none", ignoreCase = true) ||
            categoryId.trim().equals("Geral", ignoreCase = true)
        ) {
            return Result.success(Unit)
        }
        if (uid.isBlank() || categoryId.isBlank()) {
            return Result.failure(IllegalArgumentException("Categoria inválida"))
        }
        return try {
            val col = categoriesCollection(uid)
            val snap = col.get().await()
            val deletedNames = mutableSetOf<String>()

            for (doc in snap.documents) {
                val rawId = doc.get("id")?.toString()?.trim().orEmpty()
                val docName = doc.getString("name")?.trim().orEmpty()
                val matchesId = doc.id == categoryId || rawId == categoryId
                val matchesName = docName.isNotBlank() && (
                        docName.equals(categoryId, ignoreCase = true) ||
                                deletedNames.contains(docName.lowercase())
                        )
                if (matchesId || matchesName) {
                    if (docName.isNotBlank()) deletedNames.add(docName.lowercase())
                    doc.reference.delete().await()
                }
            }

            if (deletedNames.isNotEmpty()) {
                val listsSnap = listsCollection(uid).get().await()
                for (listDoc in listsSnap.documents) {
                    val tSnap = listDoc.reference.collection("tasks").get().await()
                    for (tDoc in tSnap.documents) {
                        val tCustom = tDoc.getString("customCategoryName")?.trim().orEmpty()
                        val tCatName = tDoc.getString("categoryName")?.trim().orEmpty()
                        val isOrphan = (tCustom.isNotBlank() && deletedNames.contains(tCustom.lowercase())) ||
                                (tCatName.isNotBlank() && deletedNames.contains(tCatName.lowercase()))
                        if (isOrphan) {
                            tDoc.reference.update(
                                mapOf(
                                    "customCategoryName" to "Geral",
                                    "categoryName" to "Geral"
                                )
                            ).await()
                        }
                    }
                }
            }

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun observeAllTasks(uid: String): Flow<List<Task>> = callbackFlow {
        val listRegs = mutableMapOf<String, com.google.firebase.firestore.ListenerRegistration>()
        val tasksByList = mutableMapOf<String, List<Task>>()
        val lock = Any()

        fun emitMerged() {
            val merged = synchronized(lock) {
                tasksByList.values.flatten().sortedByDescending { it.createdAt }
            }
            trySend(merged)
        }

        val listsReg = listsCollection(uid).addSnapshotListener { snap, err ->
            if (err != null) {
                trySend(emptyList())
                return@addSnapshotListener
            }
            val currentIds = snap?.documents?.mapNotNull { doc ->
                if (doc.getBoolean("privateList") == true) return@mapNotNull null
                val title = doc.getString("title")?.trim().orEmpty()
                if (title.isBlank()) null else (doc.get("id")?.toString()?.ifBlank { doc.id } ?: doc.id)
            }?.toSet().orEmpty()

            synchronized(lock) {
                val removedIds = listRegs.keys - currentIds
                for (removedId in removedIds) {
                    listRegs.remove(removedId)?.remove()
                    tasksByList.remove(removedId)
                }
                for (listId in currentIds) {
                    if (!listRegs.containsKey(listId)) {
                        val reg = tasksCollection(uid, listId)
                            .orderBy("createdAt", Query.Direction.DESCENDING)
                            .addSnapshotListener { tSnap, tErr ->
                                if (tErr != null) return@addSnapshotListener
                                val items = tSnap?.documents?.mapNotNull { doc ->
                                    try {
                                        val rawId = doc.get("id")?.toString()?.ifBlank { doc.id } ?: doc.id
                                        val data = doc.data.orEmpty()
                                        val rawCustom = (data["customCategoryName"] as? String)?.trim().orEmpty()
                                        val rawCat = (data["categoryName"] as? String)?.trim().orEmpty()
                                        val resolvedCat = rawCustom.ifBlank { rawCat }.ifBlank { "Geral" }
                                        Task(
                                            id = rawId,
                                            listId = listId,
                                            title = data["title"] as? String ?: "",
                                            description = data["description"] as? String ?: "",
                                            categoryName = resolvedCat,
                                            customCategoryId = data["customCategoryId"] as? String,
                                            customCategoryName = resolvedCat,
                                            dueLabel = data["dueLabel"] as? String ?: "Hoje",
                                            done = data["done"] as? Boolean ?: false,
                                            doneAt = data["doneAt"] as? String,
                                            urgent = data["urgent"] as? Boolean ?: false,
                                            reminderLabel = data["reminderLabel"] as? String,
                                            createdAt = (data["createdAt"] as? Number)?.toLong() ?: 0L,
                                            updatedAt = (data["updatedAt"] as? Number)?.toLong() ?: 0L
                                        )
                                    } catch (_: Exception) {
                                        null
                                    }
                                }.orEmpty()
                                synchronized(lock) {
                                    tasksByList[listId] = items
                                }
                                emitMerged()
                            }
                        listRegs[listId] = reg
                    }
                }
            }
            emitMerged()
        }

        awaitClose {
            listsReg.remove()
            synchronized(lock) {
                listRegs.values.forEach { it.remove() }
                listRegs.clear()
                tasksByList.clear()
            }
        }
    }

    fun observeTasks(uid: String, listId: String): Flow<List<Task>> = callbackFlow {
        val reg = tasksCollection(uid, listId)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val items = snap?.documents?.mapNotNull { doc ->
                    try {
                        val rawId = doc.get("id")?.toString()?.ifBlank { doc.id } ?: doc.id
                        val data = doc.data.orEmpty()
                        val rawCustom = (data["customCategoryName"] as? String)?.trim().orEmpty()
                        val rawCat = (data["categoryName"] as? String)?.trim().orEmpty()
                        val resolvedCat = rawCustom.ifBlank { rawCat }.ifBlank { "Geral" }
                        Task(
                            id = rawId,
                            listId = listId,
                            title = data["title"] as? String ?: "",
                            description = data["description"] as? String ?: "",
                            categoryName = resolvedCat,
                            customCategoryId = data["customCategoryId"] as? String,
                            customCategoryName = resolvedCat,
                            dueLabel = data["dueLabel"] as? String ?: "Hoje",
                            done = data["done"] as? Boolean ?: false,
                            doneAt = data["doneAt"] as? String,
                            urgent = data["urgent"] as? Boolean ?: false,
                            reminderLabel = data["reminderLabel"] as? String,
                            createdAt = (data["createdAt"] as? Number)?.toLong() ?: 0L,
                            updatedAt = (data["updatedAt"] as? Number)?.toLong() ?: 0L
                        )
                    } catch (_: Exception) {
                        null
                    }
                }.orEmpty()
                trySend(items)
            }
        awaitClose { reg.remove() }
    }

    suspend fun addTask(uid: String, listId: String, task: Task): Result<Unit> {
        return try {
            val now = System.currentTimeMillis()
            val ref = tasksCollection(uid, listId).document()
            val cat = task.effectiveCategoryName()
            val payload = task.copy(
                id = ref.id,
                listId = listId,
                title = task.title.trim(),
                description = task.description.trim(),
                categoryName = cat,
                customCategoryName = cat,
                createdAt = now,
                updatedAt = now
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateTask(uid: String, listId: String, task: Task, previousListId: String? = null): Result<Unit> {
        return try {
            val now = System.currentTimeMillis()
            val cat = task.effectiveCategoryName()
            val payload = task.copy(
                id = task.id,
                listId = listId,
                title = task.title.trim(),
                description = task.description.trim(),
                categoryName = cat,
                customCategoryName = cat,
                updatedAt = now
            )
            tasksCollection(uid, listId).document(task.id).set(payload).await()
            val oldListId = previousListId?.trim().orEmpty()
            if (oldListId.isNotEmpty() && oldListId != listId && task.id.isNotBlank()) {
                tasksCollection(uid, oldListId).document(task.id).delete().await()
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun toggleTask(uid: String, listId: String, task: Task): Result<Unit> {
        return try {
            val nextDone = !task.done
            val now = System.currentTimeMillis()
            val hora = SimpleDateFormat("HH:mm", Locale("pt", "BR")).format(Date(now))
            val doneAt = if (nextDone) "Concluído às $hora" else null
            tasksCollection(uid, listId).document(task.id).update(
                mapOf(
                    "done" to nextDone,
                    "doneAt" to doneAt,
                    "updatedAt" to now
                )
            ).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteTask(uid: String, listId: String, taskId: String): Result<Unit> {
        return try {
            tasksCollection(uid, listId).document(taskId).delete().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}