package com.example.comptasx.model

import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.mutableStateListOf
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class TaskCategory(val label: String, val container: Color, val content: Color) {
    TRABALHO("Trabalho", Color(0xFFE1DFFF), Color(0xFF2A14B4)),
    ESTUDOS("Estudos", Color(0xFF6FFBBE), Color(0xFF005236)),
    PESSOAL("Pessoal", Color(0xFFFFDCC2), Color(0xFF6E3900)),
    SAUDE("Saúde", Color(0xFFFFDAD6), Color(0xFF93000A))
}

data class Task(
    val id: Int,
    val title: String,
    val description: String,
    val category: TaskCategory,
    val dueLabel: String,
    val done: Boolean = false,
    val doneAt: String? = null,
    val urgent: Boolean = false,
    val reminderLabel: String? = null
)

/** Dados de exemplo. Troque depois por um banco de dados. */
val sampleTasks = listOf(
    Task(1, "Apresentação de Sprint Q4", "Revisar métricas de conversão e slides da equipe",
        TaskCategory.TRABALHO, "Hoje, 14:00", urgent = true, reminderLabel = "13:30 (-30 min)"),
    Task(2, "Capítulo 4: Estruturas de Dados", "Resolver os exercícios de árvores binárias",
        TaskCategory.ESTUDOS, "Hoje, 18:30", reminderLabel = "18:00 (-30 min)"),
    Task(3, "Comprar mantimentos para a semana", "Frutas, legumes e café especial",
        TaskCategory.PESSOAL, "Hoje, 19:45"),
    Task(4, "Corrida matinal 5km", "Percurso no parque",
        TaskCategory.SAUDE, "Hoje, 07:00", done = true, doneAt = "Concluído às 07:15"),
    Task(5, "Responder e-mails de clientes", "Caixa de entrada do suporte",
        TaskCategory.TRABALHO, "Hoje, 09:00", done = true, doneAt = "Concluído às 09:30")
)

/** Guarda as tarefas em memória. Ao girar a tela os dados voltam ao exemplo: use ViewModel + Banco de dados depois. */
class TaskStore {
    val tasks = mutableStateListOf<Task>().apply { addAll(sampleTasks) }

    fun byId(id: Int): Task? = tasks.firstOrNull { it.id == id }

    fun toggle(id: Int) {
        val i = tasks.indexOfFirst { it.id == id }
        if (i < 0) return
        val t = tasks[i]
        val hora = SimpleDateFormat("HH:mm", Locale("pt", "BR")).format(Date())
        tasks[i] = t.copy(done = !t.done, doneAt = if (!t.done) "Concluído às $hora" else null)
    }

    fun add(task: Task) {
        val novoId = (tasks.maxOfOrNull { it.id } ?: 0) + 1
        tasks.add(0, task.copy(id = novoId))
    }
}