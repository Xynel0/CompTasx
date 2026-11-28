package com.example.comptasx.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.comptasx.model.Task
import com.example.comptasx.model.TaskCategory
import com.example.comptasx.ui.components.AppTextField
import com.example.comptasx.ui.components.AppTopBar
import com.example.comptasx.ui.components.GradientButton
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NewTaskScreen(
    onBack: () -> Unit,
    onSave: (Task) -> Unit
) {
    var title by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf(TaskCategory.TRABALHO) }
    var description by rememberSaveable { mutableStateOf("") }
    var reminder by rememberSaveable { mutableStateOf(true) }
    var dateMillis by rememberSaveable { mutableStateOf<Long?>(null) }
    var hour by rememberSaveable { mutableStateOf<Int?>(null) }
    var minute by rememberSaveable { mutableStateOf(0) }
    var showDate by remember { mutableStateOf(false) }
    var showTime by remember { mutableStateOf(false) }
    var showError by remember { mutableStateOf(false) }

    // O DatePicker devolve a data em UTC, por isso o formatador também usa UTC
    val dateLabel = dateMillis?.let {
        SimpleDateFormat("dd 'de' MMM", Locale("pt", "BR"))
            .apply { timeZone = TimeZone.getTimeZone("UTC") }
            .format(Date(it))
    } ?: "Hoje"
    val timeLabel = hour?.let { "%02d:%02d".format(it, minute) } ?: "Definir"

    if (showDate) {
        val state = rememberDatePickerState(initialSelectedDateMillis = dateMillis)
        DatePickerDialog(
            onDismissRequest = { showDate = false },
            confirmButton = {
                TextButton(onClick = { dateMillis = state.selectedDateMillis; showDate = false }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showDate = false }) { Text("Cancelar") } }
        ) { DatePicker(state = state) }
    }
    if (showTime) {
        val state = rememberTimePickerState(initialHour = hour ?: 9, initialMinute = minute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { showTime = false },
            confirmButton = {
                TextButton(onClick = { hour = state.hour; minute = state.minute; showTime = false }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showTime = false }) { Text("Cancelar") } },
            text = { TimePicker(state = state) }
        )
    }

    Scaffold(
        topBar = { AppTopBar(title = "Nova Tarefa", onBack = onBack) },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.background) {
                Row(
                    modifier = Modifier.navigationBarsPadding().padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = onBack,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier.weight(1f).heightIn(min = 56.dp)
                    ) { Text("Cancelar", fontWeight = FontWeight.SemiBold) }
                    GradientButton(
                        text = "Salvar Tarefa",
                        icon = Icons.Outlined.Save,
                        modifier = Modifier.weight(1.5f),
                        onClick = {
                            if (title.isBlank()) {
                                showError = true
                            } else {
                                onSave(
                                    Task(
                                        id = 0,
                                        title = title.trim(),
                                        description = description.trim(),
                                        category = category,
                                        dueLabel = if (hour != null) "$dateLabel, $timeLabel" else dateLabel,
                                        reminderLabel = if (reminder) "30 min antes" else null
                                    )
                                )
                            }
                        }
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
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Column {
                Text("Criar Nova Tarefa", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Organize seu dia definindo prazos e categorias com clareza.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AppTextField(
                value = title,
                onValueChange = { if (it.length <= 80) { title = it; showError = false } },
                label = "Título da Tarefa *",
                placeholder = "Ex: Reunião de alinhamento",
                leadingIcon = Icons.Outlined.EditNote,
                errorText = if (showError) "Informe um título" else null,
                supportingText = "${title.length}/80"
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Categoria", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TaskCategory.values().forEach { c ->
                        FilterChip(
                            selected = category == c,
                            onClick = { category = c },
                            label = { Text(c.label) },
                            leadingIcon = if (category == c) {
                                { Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
                            } else null,
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = c.container,
                                selectedLabelColor = c.content,
                                selectedLeadingIconColor = c.content
                            )
                        )
                    }
                    AssistChip(
                        onClick = { /* TODO: criar categoria */ },
                        label = { Text("Nova categoria") },
                        leadingIcon = { Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp)) }
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                PickerTile(Icons.Outlined.CalendarToday, "Prazo", dateLabel, "Escolher data", Modifier.weight(1f)) { showDate = true }
                PickerTile(Icons.Outlined.Schedule, "Hora", timeLabel, "Escolher horário", Modifier.weight(1f)) { showTime = true }
            }

            AppTextField(
                value = description,
                onValueChange = { description = it },
                label = "Descrição e Notas (opcional)",
                placeholder = "Detalhes da tarefa",
                singleLine = false,
                minLines = 4
            )

            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.NotificationsActive, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Lembrete Inteligente", fontWeight = FontWeight.Bold)
                        Text("Lembrar 30 minutos antes", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = reminder, onCheckedChange = { reminder = it })
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun PickerTile(
    icon: ImageVector,
    label: String,
    value: String,
    description: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClickLabel = description, role = Role.Button, onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(10.dp))
        Column {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, fontWeight = FontWeight.Bold)
        }
    }
}