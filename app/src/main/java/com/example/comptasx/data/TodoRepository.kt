package com.example.comptasx.data

import com.example.comptasx.model.CustomCategory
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
    private fun listsCollection(uid: String) =
        firestore.collection("users").document(uid).collection("lists")

    private fun tasksCollection(uid: String, listId: String) =
        listsCollection(uid).document(listId).collection("tasks")

    private fun categoriesCollection(uid: String) =
        firestore.collection("users").document(uid).collection("categories")

    fun observeLists(uid: String): Flow<List<TaskList>> = callbackFlow {
        val reg = listsCollection(uid)
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val items = snap?.documents?.mapNotNull { doc ->
                    doc.toObject(TaskList::class.java)?.copy(id = doc.id)
                }.orEmpty()
                trySend(items)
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
        val currentTitle = listsCollection(uid).document(listId).get().await()
            .getString("title")?.trim().orEmpty()
        if (currentTitle.equals("Geral", ignoreCase = true)) {
            return Result.failure(IllegalArgumentException("A lista Geral não pode ser editada"))
        }
        val clean = newTitle.trim()
        if (clean.isEmpty()) {
            return Result.failure(IllegalArgumentException("Informe o nome da lista"))
        }
        return try {
            listsCollection(uid).document(listId).update("title", clean).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteList(uid: String, listId: String): Result<Unit> {
        return try {
            val listRef = listsCollection(uid).document(listId)
            val tasksSnap = listRef.collection("tasks").get().await()
            for (taskDoc in tasksSnap.documents) {
                taskDoc.reference.delete().await()
            }
            listRef.delete().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun observeCategories(uid: String): Flow<List<CustomCategory>> = callbackFlow {
        val reg = categoriesCollection(uid)
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val items = snap?.documents?.mapNotNull { doc ->
                    doc.toObject(CustomCategory::class.java)?.copy(id = doc.id)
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
        val reserved = setOf("trabalho", "estudos", "pessoal", "saúde", "saude")
        if (clean.lowercase() in reserved) {
            return Result.failure(IllegalArgumentException("Essa categoria padrão já existe"))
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
        if (categoryId.isBlank()) {
            return Result.failure(IllegalArgumentException("Categoria inválida"))
        }
        return try {
            categoriesCollection(uid).document(categoryId).delete().await()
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
                        val data = doc.data.orEmpty().toMutableMap().apply {
                            put("id", rawId)
                            put("listId", listId)
                        }
                        val tempRef = tasksCollection(uid, listId).document(doc.id)
                        doc.reference.firestore.batch()
                        Task(
                            id = rawId,
                            listId = listId,
                            title = data["title"] as? String ?: "",
                            description = data["description"] as? String ?: "",
                            categoryName = data["categoryName"] as? String ?: com.example.comptasx.model.TaskCategory.TRABALHO.name,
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
