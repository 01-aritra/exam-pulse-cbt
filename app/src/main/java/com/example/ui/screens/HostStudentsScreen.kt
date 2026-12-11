package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AssignmentInd
import androidx.compose.material.icons.rounded.Class
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.StudentEntity
import com.example.ui.components.EmptyStateIllustrationCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.CbtViewModel
import com.example.viewmodel.HostUiState
import kotlinx.coroutines.launch

@Composable
fun HostStudentsScreen(
    state: HostUiState,
    viewModel: CbtViewModel
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedClassId by remember { mutableStateOf<Long?>(null) }
    var selectedSectionId by remember { mutableStateOf<Long?>(null) }

    val selectedClass = remember(state.classes, selectedClassId) {
        state.classes.find { it.id == selectedClassId }
    }
    val classSections = remember(state.sections, selectedClass?.id) {
        if (selectedClass == null) emptyList()
        else state.sections.filter { it.classId == selectedClass.id }
    }
    val selectedSection = remember(classSections, selectedSectionId) {
        classSections.find { it.id == selectedSectionId }
    }

    val filteredStudents = remember(state.students, selectedClass?.name, selectedSection?.name) {
        state.students
            .filter { stu ->
                val matchClass = selectedClass == null || stu.className.equals(selectedClass.name, ignoreCase = true)
                val matchSec = selectedSection == null || stu.sectionName.equals(selectedSection.name, ignoreCase = true)
                matchClass && matchSec
            }
            .sortedWith(compareBy({ it.className }, { it.sectionName }, { it.slNo }, { it.studentCode }))
    }

    var editingStudent by remember { mutableStateOf<StudentEntity?>(null) }
    var isAddingStudent by remember { mutableStateOf(false) }
    var showCreateClassDialog by remember { mutableStateOf(false) }
    var showAddSectionDialog by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var showAllocateDialog by remember { mutableStateOf(false) }
    var exportedCsvPreview by remember { mutableStateOf<String?>(null) }

    val createCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        val content = exportedCsvPreview
        if (uri != null && !content.isNullOrBlank()) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(content.toByteArray(Charsets.UTF_8))
                }
            }.onSuccess {
                Toast.makeText(context, "Roster CSV saved successfully", Toast.LENGTH_SHORT).show()
                exportedCsvPreview = null
            }.onFailure { err ->
                Toast.makeText(context, err.message ?: "Failed to save CSV", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingStudent = null
                    isAddingStudent = true
                },
                modifier = Modifier.testTag("add_student_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add Student")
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
                    text = "Classes, Sections & Roster",
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = "${state.classes.size} class(es) • ${state.sections.size} section(s) • ${state.students.size} student(s) • Common password: 123456",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = {
                            scope.launch {
                                exportedCsvPreview = viewModel.generateClassSectionRosterCsv(
                                    className = selectedClass?.name,
                                    sectionName = selectedSection?.name
                                )
                            }
                        },
                        enabled = filteredStudents.isNotEmpty(),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("export_roster_csv_button")
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Export CSV", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { showImportDialog = true },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("import_csv_button")
                    ) {
                        Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Import CSV", maxLines = 1)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { showAllocateDialog = true },
                    enabled = state.exams.isNotEmpty() && state.students.isNotEmpty(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("allocate_exam_button")
                ) {
                    Icon(Icons.Rounded.AssignmentInd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Allocate Filtered Students (${filteredStudents.size}) to Exam")
                }
            }

            // Class & Section Manager Card
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Rounded.Class,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Classes", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            }
                            TextButton(
                                onClick = { showCreateClassDialog = true },
                                modifier = Modifier.testTag("create_class_button")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Create Class")
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = selectedClass == null,
                                onClick = {
                                    selectedClassId = null
                                    selectedSectionId = null
                                },
                                label = { Text("All Classes (${state.students.size})") }
                            )
                            state.classes.forEach { cls ->
                                val clsCount = state.students.count { it.className.equals(cls.name, ignoreCase = true) }
                                FilterChip(
                                    selected = selectedClass?.id == cls.id,
                                    onClick = {
                                        selectedClassId = cls.id
                                        selectedSectionId = null
                                    },
                                    label = { Text("${cls.name} ($clsCount)") }
                                )
                            }
                        }

                        if (selectedClass != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Sections • ${selectedClass.name}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                TextButton(
                                    onClick = { showAddSectionDialog = true },
                                    modifier = Modifier.testTag("add_section_button")
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Add Section")
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = selectedSection == null,
                                    onClick = { selectedSectionId = null },
                                    label = { Text("All Sections") }
                                )
                                classSections.forEach { sec ->
                                    val secCount = state.students.count {
                                        it.className.equals(selectedClass.name, ignoreCase = true) &&
                                            it.sectionName.equals(sec.name, ignoreCase = true)
                                    }
                                    FilterChip(
                                        selected = selectedSection?.id == sec.id,
                                        onClick = { selectedSectionId = sec.id },
                                        label = { Text("${sec.name} ($secCount)") }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (filteredStudents.isEmpty()) {
                item {
                    EmptyStateIllustrationCard(
                        title = "No Students in Selection",
                        description = "Tap + to add students with Sl No. & Admission No., or import a CSV roster."
                    )
                }
            } else {
                items(filteredStudents, key = { it.id }) { stu ->
                    val allocatedExamsCount = state.sessions.count { it.studentId == stu.id }
                    ElevatedCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.size(42.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "#${stu.slNo}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = stu.fullName,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    StatusPill(
                                        label = stu.cohortGroup,
                                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                                Text(
                                    text = "Admission No. (ID): ${stu.studentCode} • Pass: ${stu.passcode}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Allocated to $allocatedExamsCount exam(s)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = {
                                    editingStudent = stu
                                    isAddingStudent = false
                                }
                            ) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Edit student")
                            }
                            IconButton(onClick = { viewModel.deleteStudent(stu) }) {
                                Icon(
                                    Icons.Rounded.Delete,
                                    contentDescription = "Delete student",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(72.dp)) }
        }
    }

    if (showCreateClassDialog) {
        CreateClassDialog(
            onDismiss = { showCreateClassDialog = false },
            onCreate = { name ->
                viewModel.createClass(name)
                showCreateClassDialog = false
            }
        )
    }

    if (showAddSectionDialog && selectedClass != null) {
        AddSectionDialog(
            classEntity = selectedClass,
            onDismiss = { showAddSectionDialog = false },
            onAdd = { classId, secName ->
                viewModel.addSection(classId, secName)
                showAddSectionDialog = false
            }
        )
    }

    if (isAddingStudent || editingStudent != null) {
        val defaultClass = selectedClass?.name ?: state.classes.firstOrNull()?.name ?: "Class 10"
        val defaultSec = selectedSection?.name ?: classSections.firstOrNull()?.name ?: "Section A"
        StudentEditorDialog(
            initial = editingStudent,
            classes = state.classes,
            sections = state.sections,
            allStudents = state.students,
            defaultClassName = defaultClass,
            defaultSectionName = defaultSec,
            nextAdmissionSuggestion = "ADM-2026-${(state.students.size + 1).toString().padStart(3, '0')}",
            onDismiss = {
                isAddingStudent = false
                editingStudent = null
            },
            onSave = { stu ->
                viewModel.saveStudent(stu)
                isAddingStudent = false
                editingStudent = null
            }
        )
    }

    if (exportedCsvPreview != null) {
        val scopeLabel = listOfNotNull(selectedClass?.name, selectedSection?.name)
            .joinToString(" • ")
            .ifBlank { "All Classes & Sections" }
        val fileSlug = scopeLabel.lowercase()
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .ifBlank { "roster" }
        RosterCsvExportDialog(
            scopeLabel = scopeLabel,
            csvContent = exportedCsvPreview.orEmpty(),
            studentCount = filteredStudents.size,
            onSaveCsvFile = { createCsvLauncher.launch("${fileSlug}_students.csv") },
            onDismiss = { exportedCsvPreview = null }
        )
    }

    if (showImportDialog) {
        BulkImportStudentsDialog(
            targetClassName = selectedClass?.name ?: state.classes.firstOrNull()?.name ?: "Class 10",
            targetSectionName = selectedSection?.name ?: classSections.firstOrNull()?.name ?: "Section A",
            onDismiss = { showImportDialog = false },
            onImport = { csv, cls, sec ->
                viewModel.importStudentsCsv(csv, cls, sec)
                showImportDialog = false
            }
        )
    }

    if (showAllocateDialog) {
        AllocateExamDialog(
            exams = state.exams,
            allStudents = state.students,
            preselectedStudents = filteredStudents,
            onDismiss = { showAllocateDialog = false },
            onAllocate = { examId, ids ->
                viewModel.allocateStudentsToExam(examId, ids)
                showAllocateDialog = false
            }
        )
    }
}
