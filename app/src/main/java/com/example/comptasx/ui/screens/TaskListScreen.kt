package com.example.comptasx.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PlaylistAdd
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.comptasx.model.CustomCategory
import com.example.comptasx.model.Task
import com.example.comptasx.model.TaskCategory
import com.example.comptasx.model.TaskList
import com.example.comptasx.model.UserProfile
import com.example.comptasx.ui.components.Avatar
import com.example.comptasx.ui.components.CompletedTaskRow
import com.example.comptasx.ui.components.TaskCard
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private sealed interface CategoryFilter {
    data object All : CategoryFilter
    data class BuiltIn(val category: TaskCategory) : CategoryFilter
    data class Custom(val id: String, val name: String) : CategoryFilter
}

private fun Task.matchesFilter(filter: CategoryFilter): Boolean = when (filter) {
    CategoryFilter.All -> true
    is CategoryFilter.BuiltIn -> customCategoryId.isNullOrBlank() && category == filter.category
    is CategoryFilter.Custom -> customCategoryId == filter.id ||
        (customCategoryId.isNullOrBlank() && customCategoryName.orEmpty().equals(filter.name, ignoreCase = true))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskListScreen(
    userProfile: UserProfile?,
    lists: List<TaskList>,
    selectedListId: String,
    tasks: List<Task>,
    customCategories: List<CustomCategory> = emptyList(),
    onSelectList: (String) -> Unit,
    onCreateList: (String) -> Unit,
    onRenameList: (listId: String, newTitle: String) -> Unit,
    onDeleteList: (listId: String) -> Unit,
    onCreateCategory: (String) -> Unit = {},
    onDeleteCategory: (String) -> Unit = {},
    onTaskClick: (String) -> Unit,
    onToggle: (Task) -> Unit,
    onAddTask: () -> Unit,
    onOpenSettings: () -> Unit
) {
    var filter by remember { mutableStateOf<CategoryFilter>(CategoryFilter.All) }
    var showCompleted by rememberSaveable { mutableStateOf(true) }
    var showNewListDialog by rememberSaveable { mutableStateOf(false) }
    var newListName by rememberSaveable { mutableStateOf("") }
    var showEditListDialog by rememberSaveable { mutableStateOf(false) }
    var editListName by rememberSaveable { mutableStateOf("") }
    var confirmDeleteList by rememberSaveable { mutableStateOf(false) }
    var showNewCategoryDialog by rememberSaveable { mutableStateOf(false) }
    var newCategoryName by rememberSaveable { mutableStateOf("") }

    val activeList = lists.firstOrNull { it.id == selectedListId }
    val isDefaultGeneralList = activeList?.title?.trim()?.equals("Geral", ignoreCase = true) == true
    val filtered = tasks.filter { it.matchesFilter(filter) }
    val pending = filtered.filter { !it.done }
    val completed = filtered.filter { it.done }
    val today = remember {
        SimpleDateFormat("EEEE, d 'de' MMMM", Locale("pt", "BR"))
            .format(Date())
            .replaceFirstChar { it.uppercase() }
    }
    val greetingName = userProfile?.username?.ifBlank { "usuário" } ?: "usuário"

    if (showNewListDialog) {
        AlertDialog(
            onDismissRequest = { showNewListDialog = false; newListName = "" },
            title = { Text("Nova Lista") },
            text = {
                OutlinedTextField(
                    value = newListName,
                    onValueChange = { newListName = it },
                    singleLine = true,
                    placeholder = { Text("Ex: Faculdade") }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (newListName.isNotBlank()) {
                            onCreateList(newListName.trim())
                            newListName = ""
                            showNewListDialog = false
                        }
                    }
                ) { Text("Criar") }
            },
            dismissButton = {
                TextButton(onClick = { showNewListDialog = false; newListName = "" }) { Text("Cancelar") }
            }
        )
    }

    if (showEditListDialog && activeList != null) {
        AlertDialog(
            onDismissRequest = {
                showEditListDialog = false
                editListName = ""
                confirmDeleteList = false
            },
            title = { Text(if (confirmDeleteList) "Excluir lista" else "Editar Lista") },
            text = {
                if (confirmDeleteList) {
                    Text("Excluir \"${activeList.title}\" e todas as tarefas dela?")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedTextField(
                            value = editListName,
                            onValueChange = { if (!isDefaultGeneralList) editListName = it },
                            enabled = !isDefaultGeneralList,
                            singleLine = true,
                            placeholder = { Text("Nome da lista") }
                        )
                        if (!isDefaultGeneralList) {
                            TextButton(
                                onClick = { confirmDeleteList = true }
                            ) {
                                Text(
                                    "Excluir lista",
                                    color = MaterialTheme.colorScheme.error,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                if (confirmDeleteList) {
                    TextButton(
                        onClick = {
                            onDeleteList(activeList.id)
                            editListName = ""
                            confirmDeleteList = false
                            showEditListDialog = false
                        }
                    ) {
                        Text(
                            "Excluir",
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else {
                    TextButton(
                        onClick = {
                            if (editListName.isNotBlank()) {
                                onRenameList(activeList.id, editListName.trim())
                                editListName = ""
                                confirmDeleteList = false
                                showEditListDialog = false
                            }
                        }
                    ) { Text("Salvar") }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        if (confirmDeleteList) {
                            confirmDeleteList = false
                        } else {
                            editListName = ""
                            showEditListDialog = false
                        }
                    }
                ) { Text(if (confirmDeleteList) "Voltar" else "Cancelar") }
            }
        )
    }

    if (showNewCategoryDialog) {
        AlertDialog(
            onDismissRequest = { showNewCategoryDialog = false; newCategoryName = "" },
            title = { Text("Nova Categoria") },
            text = {
                OutlinedTextField(
                    value = newCategoryName,
                    onValueChange = { newCategoryName = it },
                    singleLine = true,
                    placeholder = { Text("Ex: Projetos") }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (newCategoryName.isNotBlank()) {
                            onCreateCategory(newCategoryName.trim())
                            newCategoryName = ""
                            showNewCategoryDialog = false
                        }
                    }
                ) { Text("Criar") }
            },
            dismissButton = {
                TextButton(onClick = { showNewCategoryDialog = false; newCategoryName = "" }) { Text("Cancelar") }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("COMPTASX", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        Text("Tarefas", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    }
                },
                actions = {
                    IconButton(onClick = { showNewListDialog = true }) {
                        Icon(Icons.Outlined.PlaylistAdd, contentDescription = "Nova lista")
                    }
                    IconButton(onClick = {}) {
                        Icon(Icons.Outlined.Search, contentDescription = "Buscar tarefas")
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.semantics { contentDescription = "Abrir configurações" }
                    ) { Avatar(initials = userProfile?.initials ?: "US", size = 32.dp) }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddTask,
                shape = CircleShape,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) { Icon(Icons.Filled.Add, contentDescription = "Nova tarefa") }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column {
                    Text("Olá, $greetingName! 👋", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(6.dp))
                        Text(today, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            if (lists.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LazyRow(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(lists, key = { it.id }) { item ->
                                FilterChip(
                                    selected = item.id == selectedListId,
                                    onClick = { onSelectList(item.id) },
                                    label = { Text(item.title) }
                                )
                            }
                        }
                        if (activeList != null && !isDefaultGeneralList) {
                            IconButton(
                                onClick = {
                                    editListName = activeList.title
                                    confirmDeleteList = false
                                    showEditListDialog = true
                                }
                            ) {
                                Icon(Icons.Outlined.Edit, contentDescription = "Editar lista")
                            }
                        }
                    }
                }
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = filter == CategoryFilter.All,
                            onClick = { filter = CategoryFilter.All },
                            label = { Text("Todas ${tasks.size}") }
                        )
                    }
                    items(TaskCategory.entries) { cat ->
                        val catFilter = CategoryFilter.BuiltIn(cat)
                        val count = tasks.count { it.matchesFilter(catFilter) }
                        FilterChip(
                            selected = filter == catFilter,
                            onClick = { filter = if (filter == catFilter) CategoryFilter.All else catFilter },
                            label = { Text("${cat.label} $count") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = cat.container,
                                selectedLabelColor = cat.content
                            )
                        )
                    }
                    items(customCategories, key = { it.id }) { custom ->
                        val catFilter = CategoryFilter.Custom(custom.id, custom.name)
                        val count = tasks.count { it.matchesFilter(catFilter) }
                        FilterChip(
                            selected = filter == catFilter,
                            onClick = { filter = if (filter == catFilter) CategoryFilter.All else catFilter },
                            label = { Text("${custom.name} $count") },
                            trailingIcon = {
                                IconButton(
                                    onClick = {
                                        if (filter == catFilter) filter = CategoryFilter.All
                                        onDeleteCategory(custom.id)
                                    },
                                    modifier = Modifier.size(18.dp)
                                ) {
                                    Icon(
                                        Icons.Outlined.Close,
                                        contentDescription = "Excluir categoria ${custom.name}",
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        )
                    }
                    item {
                        FilterChip(
                            selected = false,
                            onClick = { showNewCategoryDialog = true },
                            label = { Text("+ Nova categoria") }
                        )
                    }
                }
            }

            item {
                SectionHeader(
                    title = "Hoje",
                    badge = "${pending.size} pendentes"
                )
            }
            items(pending, key = { it.id }) { task ->
                TaskCard(task = task, onClick = { onTaskClick(task.id) }, onToggle = { onToggle(task) })
            }

            item {
                SectionHeader(
                    title = "Concluídas Hoje",
                    badge = "${completed.size}",
                    actionLabel = if (showCompleted) "Ocultar" else "Mostrar",
                    actionIcon = if (showCompleted) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                    onAction = { showCompleted = !showCompleted }
                )
            }
            if (showCompleted) {
                items(completed, key = { it.id }) { task ->
                    CompletedTaskRow(task = task, onToggle = { onToggle(task) })
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    badge: String,
    actionLabel: String? = null,
    actionIcon: ImageVector? = null,
    onAction: (() -> Unit)? = null
) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Spacer(Modifier.width(8.dp))
        Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = CircleShape) {
            Text(
                badge,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
            )
        }
        if (actionLabel != null && actionIcon != null && onAction != null) {
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onAction) {
                Icon(actionIcon, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(actionLabel)
            }
        }
    }
}
