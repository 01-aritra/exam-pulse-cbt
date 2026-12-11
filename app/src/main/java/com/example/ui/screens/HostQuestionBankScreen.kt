package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.DifficultyLevel
import com.example.data.QuestionEntity
import com.example.data.QuestionType
import com.example.ui.components.EmptyStateIllustrationCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.CbtViewModel
import com.example.viewmodel.HostUiState

@Composable
fun HostQuestionBankScreen(
    state: HostUiState,
    viewModel: CbtViewModel
) {
    var searchQuery by remember { mutableStateOf("") }
    var typeFilter by remember { mutableStateOf<QuestionType?>(null) }
    var editingQuestion by remember { mutableStateOf<QuestionEntity?>(null) }
    var isCreating by remember { mutableStateOf(false) }

    val filtered = remember(state.questions, searchQuery, typeFilter) {
        state.questions.filter { q ->
            val matchesType = typeFilter == null || q.questionType() == typeFilter
            val matchesQuery = searchQuery.isBlank() ||
                q.prompt.contains(searchQuery, ignoreCase = true) ||
                q.topic.contains(searchQuery, ignoreCase = true)
            matchesType && matchesQuery
        }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingQuestion = null
                    isCreating = true
                },
                modifier = Modifier.testTag("add_question_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add Question")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = "Centralized Question Bank",
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = "${state.questions.size} reusable questions across MCQ, Multiple-Select, and True/False.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search by prompt or topic...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = typeFilter == null,
                        onClick = { typeFilter = null },
                        label = { Text("All (${state.questions.size})") }
                    )
                    QuestionType.entries.forEach { qt ->
                        FilterChip(
                            selected = typeFilter == qt,
                            onClick = { typeFilter = qt },
                            label = { Text(qt.label) }
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyStateIllustrationCard(
                        title = "No Questions Match",
                        description = "Try clearing your filters or tap + to add a new question to the bank."
                    )
                }
            } else {
                items(filtered, key = { it.id }) { q ->
                    val options = q.optionsList()
                    val correctSet = q.correctIndicesSet()
                    ElevatedCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    StatusPill(
                                        label = q.questionType().label,
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.primary
                                    )
                                    StatusPill(
                                        label = q.topic,
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = "+${q.marks} / -${q.negativeMarks}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }

                            Text(
                                text = q.prompt,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )

                            options.forEachIndexed { idx, opt ->
                                val isCorrect = idx in correctSet
                                Surface(
                                    color = if (isCorrect) Color(0xFFD0F5EE) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        if (isCorrect) {
                                            Icon(
                                                imageVector = Icons.Rounded.CheckCircle,
                                                contentDescription = "Correct option",
                                                tint = Color(0xFF00695C),
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                        }
                                        Text(
                                            text = opt,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (isCorrect) Color(0xFF004D40) else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }

                            Row(
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Difficulty: ${q.difficultyLevel().label}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = {
                                        editingQuestion = q
                                        isCreating = false
                                    }
                                ) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Edit question")
                                }
                                IconButton(onClick = { viewModel.deleteQuestion(q.id) }) {
                                    Icon(
                                        Icons.Rounded.Delete,
                                        contentDescription = "Delete question",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(72.dp)) }
        }
    }

    if (isCreating || editingQuestion != null) {
        QuestionEditorDialog(
            initial = editingQuestion,
            onDismiss = {
                isCreating = false
                editingQuestion = null
            },
            onSave = { q ->
                viewModel.saveQuestion(q)
                isCreating = false
                editingQuestion = null
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuestionEditorDialog(
    initial: QuestionEntity?,
    onDismiss: () -> Unit,
    onSave: (QuestionEntity) -> Unit
) {
    var type by remember { mutableStateOf(initial?.questionType() ?: QuestionType.MCQ) }
    var prompt by remember { mutableStateOf(initial?.prompt ?: "") }
    var topic by remember { mutableStateOf(initial?.topic ?: "Computer Science") }
    var difficulty by remember { mutableStateOf(initial?.difficultyLevel() ?: DifficultyLevel.MEDIUM) }
    var marksStr by remember { mutableStateOf((initial?.marks ?: 2.0).toString()) }
    var negativeStr by remember { mutableStateOf((initial?.negativeMarks ?: 0.5).toString()) }
    var explanation by remember { mutableStateOf(initial?.explanation ?: "") }

    val options = remember {
        mutableStateListOf<String>().apply {
            val initOpts = initial?.optionsList() ?: listOf("Option A", "Option B", "Option C", "Option D")
            addAll(initOpts)
        }
    }
    var correctSet by remember { mutableStateOf(initial?.correctIndicesSet() ?: setOf(0)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "New Question" else "Edit Question") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Format", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    QuestionType.entries.forEach { qt ->
                        FilterChip(
                            selected = type == qt,
                            onClick = {
                                type = qt
                                if (qt == QuestionType.TRUE_FALSE) {
                                    options.clear()
                                    options.addAll(listOf("True", "False"))
                                    correctSet = setOf(0)
                                } else if (options.size < 3) {
                                    options.clear()
                                    options.addAll(listOf("Option A", "Option B", "Option C", "Option D"))
                                    correctSet = setOf(0)
                                }
                            },
                            label = { Text(qt.label) }
                        )
                    }
                }

                OutlinedTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    label = { Text("Question Prompt *") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("question_prompt_input")
                )

                OutlinedTextField(
                    value = topic,
                    onValueChange = { topic = it },
                    label = { Text("Topic / Category") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Difficulty", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DifficultyLevel.entries.forEach { lvl ->
                        FilterChip(
                            selected = difficulty == lvl,
                            onClick = { difficulty = lvl },
                            label = { Text(lvl.label) }
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = marksStr,
                        onValueChange = { marksStr = it },
                        label = { Text("Marks") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = negativeStr,
                        onValueChange = { negativeStr = it },
                        label = { Text("Negative") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Text(
                    text = if (type == QuestionType.MULTIPLE_SELECT) "Options (Check all correct)" else "Options (Select correct)",
                    style = MaterialTheme.typography.labelLarge
                )

                options.forEachIndexed { idx, optText ->
                    val isSelected = idx in correctSet
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (type == QuestionType.MULTIPLE_SELECT) {
                            Checkbox(
                                checked = isSelected,
                                onCheckedChange = { checked ->
                                    correctSet = if (checked) correctSet + idx else correctSet - idx
                                }
                            )
                        } else {
                            RadioButton(
                                selected = isSelected,
                                onClick = { correctSet = setOf(idx) }
                            )
                        }
                        OutlinedTextField(
                            value = optText,
                            onValueChange = { newText -> options[idx] = newText },
                            enabled = type != QuestionType.TRUE_FALSE,
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                if (type != QuestionType.TRUE_FALSE && options.size < 6) {
                    TextButton(onClick = { options.add("Option ${('A' + options.size)}") }) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add Option")
                    }
                }

                OutlinedTextField(
                    value = explanation,
                    onValueChange = { explanation = it },
                    label = { Text("Answer Explanation (Optional)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = prompt.isNotBlank() && options.all { it.isNotBlank() } && correctSet.isNotEmpty(),
                onClick = {
                    val q = QuestionEntity(
                        id = initial?.id ?: 0L,
                        prompt = prompt.trim(),
                        type = type.name,
                        topic = topic.trim().ifBlank { "General" },
                        difficulty = difficulty.name,
                        optionsSerialized = options.joinToString(QuestionEntity.OPTION_DELIMITER) { it.trim() },
                        correctIndicesSerialized = correctSet.sorted().joinToString(","),
                        marks = marksStr.toDoubleOrNull() ?: 2.0,
                        negativeMarks = negativeStr.toDoubleOrNull() ?: 0.5,
                        explanation = explanation.trim(),
                        createdAt = initial?.createdAt ?: System.currentTimeMillis()
                    )
                    onSave(q)
                },
                modifier = Modifier.testTag("save_question_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
