package com.example.comptasx.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.comptasx.model.CustomCategory
import com.example.comptasx.model.Task
import com.example.comptasx.model.TaskList
import com.example.comptasx.model.UserProfile
import com.example.comptasx.model.buildTaskBarCategories
import com.example.comptasx.ui.components.Avatar
import com.example.comptasx.ui.components.CompletedTaskRow
import com.example.comptasx.ui.components.TaskCard
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskListScreen(
    userProfile: UserProfile?,
    lists: List<TaskList>,
    selectedListId: String,
    tasks: List<Task>,
    customCategories: List<CustomCategory> = emptyList(),
    onSelectList: (String) -> Unit,
    onCreateList: (title: String, isPrivate: Boolean) -> Unit,
    onUpdateList: (listId: String, newTitle: String, isPrivate: Boolean) -> Unit,
    onDeleteList: (listId: String) -> Unit,
    onCreateCategory: (String) -> Unit = {},
    onRenameCategory: (categoryId: String, newName: String) -> Unit = { _, _ -> },
    onDeleteCategory: (String) -> Unit = {},
    onTaskClick: (String) -> Unit,
    onToggle: (Task) -> Unit,
    onAddTask: () -> Unit,
    onOpenSettings: () -> Unit
) {
    var filterCategoryName by rememberSaveable { mutableStateOf<String?>(null) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    val hiddenCategoryKeys = remember { mutableStateListOf<String>() }

    LaunchedEffect(customCategories, filterCategoryName) {
        val activeFilter = filterCategoryName
        if (activeFilter != null && customCategories.none { it.name.equals(activeFilter, ignoreCase = true) }) {
            filterCategoryName = null
        }
    }

    var showCompleted by rememberSaveable { mutableStateOf(true) }
    var showNewListDialog by rememberSaveable { mutableStateOf(false) }
    var newListName by rememberSaveable { mutableStateOf("") }
    var newListPrivate by rememberSaveable { mutableStateOf(false) }
    var showEditListDialog by rememberSaveable { mutableStateOf(false) }
    var editListName by rememberSaveable { mutableStateOf("") }
    var editListPrivate by rememberSaveable { mutableStateOf(false) }
    var confirmDeleteList by rememberSaveable { mutableStateOf(false) }
    var showNewCategoryDialog by rememberSaveable { mutableStateOf(false) }
    var newCategoryName by rememberSaveable { mutableStateOf("") }
    var editingCategory by remember { mutableStateOf<CustomCategory?>(null) }
    var editCategoryName by rememberSaveable { mutableStateOf("") }
    var pendingDeleteCategory by remember { mutableStateOf<CustomCategory?>(null) }

    val activeList = lists.firstOrNull { it.id == selectedListId }
    val isActiveListLocked = activeList?.id == "default_general" ||
            activeList?.title?.trim()?.equals("Geral", ignoreCase = true) == true

    val activeCategoryNames = remember(customCategories) {
        customCategories.map { it.name.trim().lowercase() }.filter { it.isNotEmpty() }.toSet()
    }
    val normalizedQuery = searchQuery.trim()
    val filtered = tasks.filter { task ->
        val matchesCategory = filterCategoryName?.let { activeFilter ->
            task.effectiveCategoryName(activeCategoryNames).equals(activeFilter.trim(), ignoreCase = true)
        } ?: true

        val matchesQuery = normalizedQuery.isEmpty() ||
                task.title.contains(normalizedQuery, ignoreCase = true)

        matchesCategory && matchesQuery
    }
    val pending = filtered.filter { !it.done }
    val completed = filtered.filter { it.done }

    if (showNewListDialog) {
        AlertDialog(
            onDismissRequest = {
                showNewListDialog = false
                newListName = ""
            },
            title = { Text("Nova Lista") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    OutlinedTextField(
                        value = newListName,
                        onValueChange = { newListName = it },
                        singleLine = true,
                        placeholder = { Text("Ex: Faculdade") }
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .toggleable(
                                value = newListPrivate,
                                onValueChange = { newListPrivate = it },
                                role = Role.Switch
                            ),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Lista privada", fontWeight = FontWeight.SemiBold)
                            Text(
                                "Pede digital ou senha do celular para abrir",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = newListPrivate, onCheckedChange = null)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (newListName.isNotBlank()) {
                            onCreateList(newListName.trim(), newListPrivate)
                            newListName = ""
                            showNewListDialog = false
                        }
                    },
                    enabled = newListName.isNotBlank()
                ) { Text("Criar") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showNewListDialog = false
                        newListName = ""
                    }
                ) { Text("Cancelar") }
            }
        )
    }

    if (showEditListDialog && activeList != null) {
        val trimmedEdit = editListName.trim()
        val hasEditChanges = trimmedEdit != activeList.title.trim() || editListPrivate != activeList.privateList
        AlertDialog(
            onDismissRequest = {
                showEditListDialog = false
                editListName = ""
            },
            title = { Text("Editar Lista") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    OutlinedTextField(
                        value = editListName,
                        onValueChange = { if (!isActiveListLocked) editListName = it },
                        enabled = !isActiveListLocked,
                        singleLine = true,
                        placeholder = { Text("Nome da lista") }
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .toggleable(
                                value = editListPrivate,
                                enabled = !isActiveListLocked,
                                onValueChange = { editListPrivate = it },
                                role = Role.Switch
                            ),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Lista privada", fontWeight = FontWeight.SemiBold)
                            Text(
                                if (activeList.privateList) {
                                    "Salvar alterações e excluir pedem digital ou senha do celular"
                                } else {
                                    "Pede digital ou senha do celular para abrir"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = editListPrivate,
                            onCheckedChange = null,
                            enabled = !isActiveListLocked
                        )
                    }
                }
            },
            confirmButton = {
                Row {
                    if (!isActiveListLocked) {
                        TextButton(
                            onClick = {
                                showEditListDialog = false
                                editListName = ""
                                confirmDeleteList = true
                            }
                        ) {
                            Text("Excluir", color = MaterialTheme.colorScheme.error)
                        }
                    }
                    TextButton(
                        onClick = {
                            if (!isActiveListLocked && trimmedEdit.isNotBlank() && hasEditChanges) {
                                onUpdateList(activeList.id, trimmedEdit, editListPrivate)
                                showEditListDialog = false
                                editListName = ""
                            }
                        },
                        enabled = !isActiveListLocked && trimmedEdit.isNotBlank() && hasEditChanges
                    ) { Text("Salvar") }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showEditListDialog = false
                        editListName = ""
                    }
                ) { Text("Cancelar") }
            }
        )
    }

    if (confirmDeleteList && activeList != null) {
        AlertDialog(
            onDismissRequest = { confirmDeleteList = false },
            title = { Text("Excluir lista") },
            text = {
                Text(
                    if (activeList.privateList) {
                        "Excluir a lista privada \"${activeList.title}\"? Em seguida, confirme com sua digital ou senha do celular."
                    } else {
                        "Excluir a lista \"${activeList.title}\"?"
                    }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val targetId = activeList.id
                        confirmDeleteList = false
                        onDeleteList(targetId)
                    }
                ) {
                    Text("Excluir", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteList = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    if (showNewCategoryDialog) {
        AlertDialog(
            onDismissRequest = {
                showNewCategoryDialog = false
                newCategoryName = ""
            },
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
                    },
                    enabled = newCategoryName.isNotBlank()
                ) { Text("Criar") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showNewCategoryDialog = false
                        newCategoryName = ""
                    }
                ) { Text("Cancelar") }
            }
        )
    }

    val categoryToDelete = pendingDeleteCategory
    if (categoryToDelete != null) {
        AlertDialog(
            onDismissRequest = { pendingDeleteCategory = null },
            title = { Text("Excluir categoria") },
            text = {
                Text(
                    "Excluir a categoria \"${categoryToDelete.name}\"? As tarefas nela passarão para \"Geral\"."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val targetId = categoryToDelete.id
                        val targetName = categoryToDelete.name
                        if (filterCategoryName.equals(targetName, ignoreCase = true)) {
                            filterCategoryName = null
                        }
                        val normName = targetName.trim().lowercase()
                        if (!hiddenCategoryKeys.contains(targetId)) hiddenCategoryKeys.add(targetId)
                        if (normName.isNotEmpty() && !hiddenCategoryKeys.contains(normName)) {
                            hiddenCategoryKeys.add(normName)
                        }
                        pendingDeleteCategory = null
                        onDeleteCategory(targetId)
                    }
                ) {
                    Text("Excluir", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteCategory = null }) {
                    Text("Cancelar")
                }
            }
        )
    }

    editingCategory?.let { cat ->
        val isGeneralCat = cat.id == "fixed_geral" ||
                cat.id == "fixed_none" ||
                cat.name.trim().equals("Geral", ignoreCase = true)
        val trimmedCat = editCategoryName.trim()
        AlertDialog(
            onDismissRequest = {
                editingCategory = null
                editCategoryName = ""
            },
            title = { Text("Editar Categoria") },
            text = {
                OutlinedTextField(
                    value = editCategoryName,
                    onValueChange = { if (!isGeneralCat) editCategoryName = it },
                    enabled = !isGeneralCat,
                    singleLine = true,
                    placeholder = { Text("Nome da categoria") }
                )
            },
            confirmButton = {
                Row {
                    if (!isGeneralCat) {
                        TextButton(
                            onClick = {
                                val target = cat
                                editingCategory = null
                                editCategoryName = ""
                                pendingDeleteCategory = target
                            }
                        ) {
                            Text("Excluir", color = MaterialTheme.colorScheme.error)
                        }
                    }
                    TextButton(
                        onClick = {
                            if (!isGeneralCat && trimmedCat.isNotBlank() && !trimmedCat.equals("Geral", ignoreCase = true)) {
                                onRenameCategory(cat.id, trimmedCat)
                                if (filterCategoryName.equals(cat.name, ignoreCase = true)) {
                                    filterCategoryName = trimmedCat
                                }
                                editingCategory = null
                                editCategoryName = ""
                            }
                        },
                        enabled = !isGeneralCat && trimmedCat.isNotBlank() && !trimmedCat.equals("Geral", ignoreCase = true)
                    ) { Text("Salvar") }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        editingCategory = null
                        editCategoryName = ""
                    }
                ) { Text("Cancelar") }
            }
        )
    }

    val firstName = userProfile?.username
        ?.trim()
        ?.substringBefore(" ")
        ?.takeIf { it.isNotBlank() }
        ?: "dvar"
    val formattedDate = remember {
        val localePtBr = Locale.forLanguageTag("pt-BR")
        val formatter = SimpleDateFormat("EEEE, d 'de' MMMM", localePtBr)
        val nowDate = Calendar.getInstance(localePtBr).time
        formatter.format(nowDate).replaceFirstChar { ch ->
            if (ch.isLowerCase()) ch.titlecase(localePtBr) else ch.toString()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "COMPTASX",
                        style = MaterialTheme.typography.titleLarge.copy(letterSpacing = 0.8.sp),
                        color = MaterialTheme.colorScheme.onBackground,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                },
                actions = {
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
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Olá, $firstName! 👋",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CalendarToday,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = formattedDate,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (lists.isNotEmpty()) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(lists, key = { it.id }) { listItem ->
                            val isSelected = selectedListId == listItem.id
                            val isItemLocked = listItem.id == "default_general" ||
                                    listItem.title.trim().equals("Geral", ignoreCase = true)
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    if (isSelected) {
                                        editListName = listItem.title
                                        editListPrivate = listItem.privateList
                                        showEditListDialog = true
                                    } else {
                                        onSelectList(listItem.id)
                                    }
                                },
                                label = { Text(listItem.title) },
                                leadingIcon = if (listItem.privateList) {
                                    {
                                        Icon(
                                            Icons.Outlined.Lock,
                                            contentDescription = "Lista privada",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                } else null,
                                trailingIcon = if (isSelected && !isItemLocked) {
                                    {
                                        Icon(
                                            Icons.Outlined.Edit,
                                            contentDescription = "Editar lista " + listItem.title,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                } else {
                                    null
                                }
                            )
                        }
                        item {
                            FilterChip(
                                selected = false,
                                onClick = {
                                    newListPrivate = false
                                    showNewListDialog = true
                                },
                                leadingIcon = {
                                    Icon(
                                        Icons.Filled.Add,
                                        contentDescription = "Nova lista",
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = { Text("Nova lista") }
                            )
                        }
                    }
                }
            }

            item {
                val mergedCategories = buildTaskBarCategories(
                    customCategories = customCategories,
                    hiddenCategoryKeys = hiddenCategoryKeys
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(mergedCategories, key = { it.id }) { cat ->
                        val isFixedGeneral = cat.id == "fixed_geral" ||
                                cat.id == "fixed_none" ||
                                cat.name.trim().equals("Geral", ignoreCase = true)
                        val isSelected = filterCategoryName.equals(cat.name, ignoreCase = true)
                        val count = tasks.count { task ->
                            task.effectiveCategoryName(activeCategoryNames).equals(cat.name.trim(), ignoreCase = true)
                        }
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                if (isSelected && !isFixedGeneral) {
                                    editingCategory = cat
                                    editCategoryName = cat.name
                                } else {
                                    filterCategoryName = if (isSelected) null else cat.name
                                }
                            },
                            label = { Text(cat.name + " " + count) },
                            trailingIcon = if (isSelected && !isFixedGeneral) {
                                {
                                    Icon(
                                        Icons.Outlined.Edit,
                                        contentDescription = "Editar categoria " + cat.name,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            } else null
                        )
                    }
                    item {
                        FilterChip(
                            selected = false,
                            onClick = { showNewCategoryDialog = true },
                            leadingIcon = {
                                Icon(
                                    Icons.Filled.Add,
                                    contentDescription = "Nova categoria",
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text("Nova categoria") }
                        )
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("Buscar tarefas...") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = "Buscar tarefas"
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(
                                    imageVector = Icons.Outlined.Clear,
                                    contentDescription = "Limpar busca"
                                )
                            }
                        }
                    }
                )
            }

            item {
                SectionHeader(
                    title = "Pendentes",
                    badge = pending.size.toString() + " pendentes"
                )
            }
            items(pending, key = { it.id }) { task ->
                TaskCard(task = task, onClick = { onTaskClick(task.id) }, onToggle = { onToggle(task) })
            }

            item {
                SectionHeader(
                    title = "Concluídas",
                    badge = completed.size.toString(),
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