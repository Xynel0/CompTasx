package com.example.comptasx.data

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

    fun observeLists(uid: String): Flow<List<TaskList>> = callbackFlow {
        val reg = listsCollection(uid)
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    close(err)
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

    fun observeTasks(uid: String, listId: String): Flow<List<Task>> = callbackFlow {
        val reg = tasksCollection(uid, listId)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    close(err)
                    return@addSnapshotListener
                }
                val items = snap?.documents?.mapNotNull { doc ->
                    doc.toObject(Task::class.java)?.copy(id = doc.id, listId = listId)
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
