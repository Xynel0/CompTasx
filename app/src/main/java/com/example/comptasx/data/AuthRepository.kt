package com.example.comptasx.model

import androidx.compose.ui.graphics.Color

enum class TaskCategory(val label: String, val container: Color, val content: Color) {
    GERAL("Geral", Color(0xFFE0E4EC), Color(0xFF1A2232)),
    TRABALHO("Trabalho", Color(0xFFE1DFFF), Color(0xFF2A14B4)),
    ESTUDOS("Estudos", Color(0xFF6FFBBE), Color(0xFF005236)),
    PESSOAL("Pessoal", Color(0xFFFFDCC2), Color(0xFF6E3900)),
    SAUDE("Saúde", Color(0xFFFFDAD6), Color(0xFF93000A))
}

data class CustomCategory(
    val id: String = "",
    val name: String = "",
    val createdAt: Long = 0L
)

data class UserProfile(
    val uid: String = "",
    val username: String = "",
    val normalizedUsername: String = "",
    val createdAt: Long = 0L
) {
    val initials: String
        get() = username.trim().take(2).uppercase().ifBlank { "US" }
}

/** Id fixo da lista privada padrão (criada junto com a conta). */
const val PRIVATE_LIST_ID = "private_default"
const val PRIVATE_LIST_TITLE = "Privada"

data class TaskList(
    val id: String = "",
    val title: String = "",
    val createdAt: Long = 0L,
    /** true = lista protegida por digital/senha do celular e que não pode ser excluída. */
    val privateList: Boolean = false
)

data class Task(
    val id: String = "",
    val listId: String = "",
    val title: String = "",
    val description: String = "",
    val categoryName: String = "Geral",
    val customCategoryId: String? = null,
    val customCategoryName: String? = null,
    val dueLabel: String = "Hoje",
    val done: Boolean = false,
    val doneAt: String? = null,
    val urgent: Boolean = false,
    val reminderLabel: String? = null,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
) {
    fun effectiveCategoryName(activeCategoryNames: Set<String> = emptySet()): String {
        val raw = customCategoryName?.trim()?.takeIf { it.isNotEmpty() }
            ?: categoryName.trim().takeIf { it.isNotEmpty() }
            ?: "Geral"
        if (raw.equals("Geral", ignoreCase = true)) return "Geral"
        if (activeCategoryNames.isNotEmpty() && raw.lowercase() !in activeCategoryNames) {
            return "Geral"
        }
        return raw
    }

    fun categoryFor(activeCategoryNames: Set<String> = emptySet()): TaskCategory {
        val effective = effectiveCategoryName(activeCategoryNames)
        return TaskCategory.entries.firstOrNull {
            it.label.equals(effective, ignoreCase = true) ||
                    it.name.equals(effective, ignoreCase = true)
        } ?: TaskCategory.GERAL
    }

    val category: TaskCategory
        get() = categoryFor()
}

fun buildTaskBarCategories(
    customCategories: List<CustomCategory>,
    hiddenCategoryKeys: Collection<String> = emptyList()
): List<CustomCategory> {
    val hiddenSet = hiddenCategoryKeys.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toSet()
    val seenNames = mutableSetOf("geral")
    val fixedGeneral = CustomCategory(id = "fixed_geral", name = "Geral", createdAt = Long.MIN_VALUE)

    val dynamicItems = customCategories.filterNot { cat ->
        val norm = cat.name.trim().lowercase()
        norm.isEmpty() ||
                norm == "geral" ||
                hiddenSet.contains(cat.id.trim().lowercase()) ||
                hiddenSet.contains(norm) ||
                !seenNames.add(norm)
    }

    return listOf(fixedGeneral) + dynamicItems
}