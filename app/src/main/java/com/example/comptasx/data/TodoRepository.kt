package com.example.comptasx.data

import com.example.comptasx.model.CustomCategory
import com.example.comptasx.model.Task
import com.example.comptasx.model.TaskCategory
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

    suspend fun createList(uid: String, title: String): Result<TaskList> {
        val clean = title.trim()
        if (clean.isEmpty()) {
            return Result.failure(IllegalArgumentException("Informe o nome da lista"))
        }
        return try {
            val now = System.currentTimeMillis()
            val ref = listsCollection(uid).document()
            val list = TaskList(id = ref.id, title = clean, createdAt = now)
            ref.set(list).await()
            Result.success(list)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun renameList(uid: String, listId: String, newTitle: String): Result<Unit> {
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
            docRef.update("title", clean).await()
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
                TaskCategory.entries.forEachIndexed { idx, cat ->
                    val doc = catCol.document("default_${cat.name.lowercase()}")
                    doc.set(
                        mapOf(
                            "id" to doc.id,
                            "name" to cat.label,
                            "createdAt" to (now + idx)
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
                        if (name.isBlank()) null
                        else CustomCategory(
                            id = rawId,
                            name = name,
                            createdAt = (doc.get("createdAt") as? Number)?.toLong() ?: 0L
                        )
                    } catch (_: Exception) {
                        null
                    }
                }.orEmpty()
                trySend(items)
            }
        awaitClose { reg.remove() }
    }

    suspend fun createCategory(uid: String, name: String): Result<CustomCategory> {
        val clean = name.trim()
        if (clean.isEmpty()) {
            return Result.failure(IllegalArgumentException("Informe o nome da categoria"))
        }
        return try {
            val now = System.currentTimeMillis()
            val ref = categoriesCollection(uid).document()
            val category = CustomCategory(id = ref.id, name = clean, createdAt = now)
            ref.set(category).await()
            Result.success(category)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteCategory(uid: String, categoryId: String): Result<Unit> {
        if (categoryId.equals("fixed_none", ignoreCase = true) || categoryId.trim().equals("Geral", ignoreCase = true)) {
            return Result.success(Unit)
        }
        if (uid.isBlank() || categoryId.isBlank()) {
            return Result.failure(IllegalArgumentException("Categoria inválida"))
        }
        return try {
            val col = categoriesCollection(uid)
            val snap = col.get().await()
            val deletedNames = mutableSetOf<String>()

            val directDoc = col.document(categoryId).get().await()
            if (directDoc.exists()) {
                directDoc.getString("name")?.trim()?.takeIf { it.isNotBlank() }?.let {
                    deletedNames.add(it.lowercase())
                }
                directDoc.reference.delete().await()
            }

            if (categoryId.startsWith("default_")) {
                val enumKey = categoryId.removePrefix("default_").uppercase()
                val preset = TaskCategory.entries.firstOrNull { it.name == enumKey }
                if (preset != null) {
                    deletedNames.add(preset.label.lowercase())
                    deletedNames.add(preset.name.lowercase())
                }
            }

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

            // Reseta tarefas que usavam a categoria excluída para "Geral"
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
                                "categoryName" to ""
                            )
                        ).await()
                    }
                }
            }

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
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
                        Task(
                            id = rawId,
                            listId = listId,
                            title = data["title"] as? String ?: "",
                            description = data["description"] as? String ?: "",
                            categoryName = data["categoryName"] as? String ?: TaskCategory.TRABALHO.name,
                            customCategoryId = data["customCategoryId"] as? String,
                            customCategoryName = data["customCategoryName"] as? String,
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
            val payload = task.copy(
                id = ref.id,
                listId = listId,
                title = task.title.trim(),
                description = task.description.trim(),
                createdAt = now,
                updatedAt = now
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateTask(uid: String, listId: String, task: Task): Result<Unit> {
        return try {
            val now = System.currentTimeMillis()
            val payload = task.copy(
                id = task.id,
                listId = listId,
                title = task.title.trim(),
                description = task.description.trim(),
                updatedAt = now
            )
            tasksCollection(uid, listId).document(task.id).set(payload).await()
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
