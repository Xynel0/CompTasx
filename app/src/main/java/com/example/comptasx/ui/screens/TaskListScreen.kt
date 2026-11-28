package com.example.comptasx.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.comptasx.model.Task
import com.example.comptasx.model.TaskCategory
import com.example.comptasx.ui.components.Avatar
import com.example.comptasx.ui.components.CompletedTaskRow
import com.example.comptasx.ui.components.TaskCard
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskListScreen(
    tasks: List<Task>,
    onTaskClick: (Int) -> Unit,
    onToggle: (Int) -> Unit,
    onAddTask: () -> Unit,
    onOpenSettings: () -> Unit
) {
    var filter by rememberSaveable { mutableStateOf<TaskCategory?>(null) }
    var showCompleted by rememberSaveable { mutableStateOf(true) }

    val filtered = tasks.filter { filter == null || it.category == filter }
    val pending = filtered.filter { !it.done }
    val completed = filtered.filter { it.done }
    val today = remember {
        SimpleDateFormat("EEEE, d 'de' MMMM", Locale("pt", "BR"))
            .format(Date())
            .replaceFirstChar { it.uppercase() }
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
                    IconButton(onClick = { /* TODO: busca de tarefas */ }) {
                        Icon(Icons.Outlined.Search, contentDescription = "Buscar tarefas")
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.semantics { contentDescription = "Abrir configurações" }
                    ) { Avatar(initials = "AS", size = 32.dp) } /* TODO: adicionar iniciais do nome do usuário */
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
                Column { /* TODO: Adicionar o nome do usuário na mensagem de olá */
                    Text("Olá, Ana! \uD83D\uDC4B", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(6.dp))
                        Text(today, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = filter == null,
                            onClick = { filter = null },
                            label = { Text("Todas ${tasks.size}") }
                        )
                    }
                    items(TaskCategory.values().toList()) { cat ->
                        FilterChip(
                            selected = filter == cat,
                            onClick = { filter = if (filter == cat) null else cat },
                            label = { Text("${cat.label} ${tasks.count { it.category == cat }}") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = cat.container,
                                selectedLabelColor = cat.content
                            )
                        )
                    }
                }
            }

            item {
                SectionHeader(
                    title = "Hoje",
                    badge = "${pending.size} pendentes",
                    actionLabel = "Filtrar",
                    actionIcon = Icons.Outlined.FilterList,
                    onAction = { /* TODO: tela de filtros (mas acho que da pra tirar isso) */ }
                )
            }
            items(pending, key = { it.id }) { task ->
                TaskCard(task = task, onClick = { onTaskClick(task.id) }, onToggle = { onToggle(task.id) })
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
                    CompletedTaskRow(task = task, onToggle = { onToggle(task.id) })
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    badge: String,
    actionLabel: String,
    actionIcon: ImageVector,
    onAction: () -> Unit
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
        Spacer(Modifier.weight(1f))
        TextButton(onClick = onAction) {
            Icon(actionIcon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text(actionLabel)
        }
    }
}