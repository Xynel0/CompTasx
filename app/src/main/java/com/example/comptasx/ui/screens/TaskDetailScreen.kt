package com.example.comptasx.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.comptasx.model.Task
import com.example.comptasx.ui.components.AppTopBar
import com.example.comptasx.ui.components.CategoryChip
import com.example.comptasx.ui.components.GradientButton

@Composable
fun TaskDetailScreen(
    task: Task,
    onBack: () -> Unit,
    onToggle: () -> Unit,
    onEdit: () -> Unit
) {
    var starred by remember { mutableStateOf(false) }
    val cardColors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    val cardShape = RoundedCornerShape(16.dp)

    Scaffold(
        topBar = { AppTopBar(title = "Detalhes", onBack = onBack) },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 8.dp) {
                Row(
                    modifier = Modifier.navigationBarsPadding().padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onEdit,
                        shape = cardShape,
                        modifier = Modifier.weight(1f).heightIn(min = 56.dp)
                    ) {
                        Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Editar")
                    }
                    GradientButton(
                        text = if (task.done) "Reabrir tarefa" else "Concluir tarefa",
                        onClick = onToggle,
                        icon = Icons.Outlined.CheckCircle,
                        modifier = Modifier.weight(1.6f)
                    )
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(color = MaterialTheme.colorScheme.tertiaryContainer, shape = CircleShape) {
                    Row(
                        Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.size(6.dp).clip(CircleShape).background(MaterialTheme.colorScheme.tertiary))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (task.done) "CONCLUÍDA" else "EM ANDAMENTO",
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onEdit) { Icon(Icons.Outlined.Edit, contentDescription = "Editar tarefa") }
                IconButton(onClick = { starred = !starred }) {
                    Icon(
                        if (starred) Icons.Filled.Star else Icons.Outlined.Star,
                        contentDescription = if (starred) "Remover dos favoritos" else "Marcar como favorita"
                    )
                }
                IconButton(onClick = { /* TODO: menu */ }) { Icon(Icons.Outlined.MoreVert, contentDescription = "Mais opções") }
            }

            Card(shape = cardShape, colors = cardColors, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Row(verticalAlignment = Alignment.Top) {
                        Checkbox(checked = task.done, onCheckedChange = { onToggle() })
                        Text(
                            task.title,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                    CategoryChip(task.category)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        InfoTile(Icons.Outlined.CalendarToday, "PRAZO FINAL", task.dueLabel, MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                        InfoTile(Icons.Outlined.NotificationsActive, "LEMBRETE", task.reminderLabel ?: "Sem lembrete", MaterialTheme.colorScheme.tertiary, Modifier.weight(1f))
                    }
                }
            }

            Text("DESCRIÇÃO", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Card(shape = cardShape, colors = cardColors, modifier = Modifier.fillMaxWidth()) {
                Text(
                    task.description.ifBlank { "Sem descrição." },
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(16.dp)
                )
            }

            Card(shape = cardShape, colors = cardColors, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("HISTÓRICO DA TAREFA", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.weight(1f))
                        Icon(Icons.Outlined.History, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    // TODO: trocar por dados reais (data de criação e de edição) quando houver banco de dados
                    HistoryRow(MaterialTheme.colorScheme.primary, "Criada hoje", "08:30")
                    HistoryRow(MaterialTheme.colorScheme.tertiary, "Última edição", "há 20 minutos")
                }
            }
        }
    }
}

@Composable
private fun InfoTile(icon: ImageVector, label: String, value: String, tint: Color, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(tint.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) { Icon(icon, contentDescription = null, tint = tint) }
        Spacer(Modifier.width(10.dp))
        Column {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun HistoryRow(dot: Color, label: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(dot))
        Spacer(Modifier.width(10.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}