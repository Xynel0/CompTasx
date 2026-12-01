package com.example.comptasx.ui.screens
import com.example.comptasx.model.buildTaskBarCategories

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.comptasx.model.CustomCategory
import com.example.comptasx.model.Task
import com.example.comptasx.model.TaskCategory
import com.example.comptasx.model.TaskList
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
    lists: List<TaskList>,
    initialListId: String,
    initialTask: Task? = null,
    customCategories: List<CustomCategory> = emptyList(),
    onBack: () -> Unit,
    onSave: (targetListId: String, task: Task) -> Unit
) {
    var selectedListId by rememberSaveable(initialListId, initialTask?.listId) {
        mutableStateOf(initialTask?.listId?.ifBlank { initialListId } ?: initialListId)
    }
    var title by rememberSaveable(initialTask?.id) { mutableStateOf(initialTask?.title ?: "") }
    var category by rememberSaveable(initialTask?.id) {
        mutableStateOf(initialTask?.category ?: TaskCategory.TRABALHO)
    }
    val availableCategories: List<Pair<String, TaskCategory?>> =
        buildTaskBarCategories(customCategories = customCategories).map { cc ->
            val cleanName = cc.name.trim()
            val preset = if (cleanName.equals("Geral", ignoreCase = true)) {
                null
            } else {
                TaskCategory.entries.firstOrNull {
                    it.label.equals(cleanName, ignoreCase = true) || it.name.equals(cleanName, ignoreCase = true)
                }
            }
            cleanName to preset
        }
    var selectedCategoryLabel by rememberSaveable(initialTask?.id) {
        mutableStateOf(
            initialTask?.customCategoryName?.ifBlank { null }
                ?: initialTask?.category?.label
                ?: availableCategories.firstOrNull()?.first
                ?: TaskCategory.TRABALHO.label
        )
    }
    var description by rememberSaveable(initialTask?.id) { mutableStateOf(initialTask?.description ?: "") }
    var dateMillis by rememberSaveable(initialTask?.id) { mutableStateOf<Long?>(null) }
    var hour by rememberSaveable(initialTask?.id) { mutableStateOf<Int?>(null) }
    var minute by rememberSaveable(initialTask?.id) { mutableStateOf(0) }
    var showDate by remember { mutableStateOf(false) }
    var showTime by remember { mutableStateOf(false) }
    var showError by remember { mutableStateOf(false) }

    val dateLabel = dateMillis?.let {
        SimpleDateFormat("dd 'de' MMM", Locale("pt", "BR"))
            .apply { timeZone = TimeZone.getTimeZone("UTC") }
            .format(Date(it))
    } ?: (initialTask?.dueLabel?.substringBefore(",") ?: "Hoje")
    val timeLabel = hour?.let { "%02d:%02d".format(it, minute) }
        ?: (initialTask?.dueLabel?.substringAfter(", ", "")?.ifBlank { null } ?: "Definir")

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
        topBar = {
            AppTopBar(
                title = if (initialTask == null) "Nova Tarefa" else "Editar Tarefa",
                onBack = onBack
            )
        },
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
                                val targetId = selectedListId.ifBlank { lists.firstOrNull()?.id.orEmpty() }
                                val due = if (hour != null) "$dateLabel, $timeLabel" else initialTask?.dueLabel ?: dateLabel
                                val matchedPreset = TaskCategory.entries.firstOrNull {
                                    it.label.equals(selectedCategoryLabel.trim(), ignoreCase = true) ||
                                        it.name.equals(selectedCategoryLabel.trim(), ignoreCase = true)
                                }
                                val isNoneSelected = selectedCategoryLabel.trim().equals("Geral", ignoreCase = true)
                                val payload = (initialTask ?: Task()).copy(
                                    listId = targetId,
                                    title = title.trim(),
                                    description = description.trim(),
                                    categoryName = if (selectedCategoryLabel.equals("Geral", ignoreCase = true)) "" else (matchedPreset ?: category).name,
                                    customCategoryName = if (selectedCategoryLabel.equals("Geral", ignoreCase = true)) null else if (matchedPreset == null && selectedCategoryLabel.isNotBlank()) selectedCategoryLabel.trim() else null,
                                    dueLabel = due,
                                    reminderLabel = null
                                )
                                onSave(targetId, payload)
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
                Text(
                    if (initialTask == null) "Criar Nova Tarefa" else "Atualizar Tarefa",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Organize seu dia definindo prazos, listas e categorias com clareza.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (lists.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Lista", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        lists.forEach { taskList ->
                            FilterChip(
                                selected = selectedListId == taskList.id,
                                onClick = { selectedListId = taskList.id },
                                label = { Text(taskList.title) }
                            )
                        }
                    }
                }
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
                    availableCategories.forEach { (catLabel, preset) ->
                        val isSelected = selectedCategoryLabel.equals(catLabel, ignoreCase = true)
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                selectedCategoryLabel = catLabel
                                if (preset != null) category = preset
                            },
                            label = { Text(catLabel) },
                            leadingIcon = if (isSelected) {
                                { Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
                            } else null,
                            colors = if (preset != null) {
                                FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = preset.container,
                                    selectedLabelColor = preset.content,
                                    selectedLeadingIconColor = preset.content
                                )
                            } else {
                                FilterChipDefaults.filterChipColors()
                            }
                        )
                    }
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
