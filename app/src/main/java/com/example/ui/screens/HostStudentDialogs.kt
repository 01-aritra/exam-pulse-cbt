package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.ClassEntity
import com.example.data.ExamEntity
import com.example.data.SectionEntity
import com.example.data.StudentEntity
import com.example.ui.components.copyToClipboard
import com.example.ui.components.shareTextContent
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun CreateClassDialog(
    onDismiss: () -> Unit,
    onCreate: (String) -> Unit
) {
    var className by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Class") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Create a class (e.g., Class 10, B.Tech CSE, Grade 12) before adding sections.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = className,
                    onValueChange = { className = it },
                    label = { Text("Class Name *") },
                    placeholder = { Text("e.g. Class 11") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_class_name_input")
                )
            }
        },
        confirmButton = {
            Button(
                enabled = className.isNotBlank(),
                onClick = { onCreate(className.trim()) },
                modifier = Modifier.testTag("confirm_create_class_button")
            ) {
                Text("Create Class")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun AddSectionDialog(
    classEntity: ClassEntity,
    onDismiss: () -> Unit,
    onAdd: (Long, String) -> Unit
) {
    var sectionName by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Section • ${classEntity.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Add a section under ${classEntity.name} (e.g., Section A, Section B, Batch 1).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = sectionName,
                    onValueChange = { sectionName = it },
                    label = { Text("Section Name *") },
                    placeholder = { Text("e.g. Section C") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_section_name_input")
                )
            }
        },
        confirmButton = {
            Button(
                enabled = sectionName.isNotBlank(),
                onClick = { onAdd(classEntity.id, sectionName.trim()) },
                modifier = Modifier.testTag("confirm_add_section_button")
            ) {
                Text("Add Section")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun StudentEditorDialog(
    initial: StudentEntity?,
    classes: List<ClassEntity>,
    sections: List<SectionEntity>,
    allStudents: List<StudentEntity>,
    defaultClassName: String,
    defaultSectionName: String,
    nextAdmissionSuggestion: String,
    onDismiss: () -> Unit,
    onSave: (StudentEntity) -> Unit
) {
    var selectedClass by remember {
        mutableStateOf(
            initial?.className?.ifBlank { defaultClassName }
                ?: defaultClassName.ifBlank { classes.firstOrNull()?.name ?: "Class 10" }
        )
    }
    val sectionsForSelectedClass = remember(classes, sections, selectedClass) {
        val cls = classes.find { it.name.equals(selectedClass, ignoreCase = true) }
        if (cls != null) sections.filter { it.classId == cls.id } else emptyList()
    }
    var selectedSection by remember {
        mutableStateOf(
            initial?.sectionName?.ifBlank { defaultSectionName }
                ?: defaultSectionName.ifBlank { sectionsForSelectedClass.firstOrNull()?.name ?: "Section A" }
        )
    }
    val suggestedSl = remember(allStudents, selectedClass, selectedSection) {
        val maxExisting = allStudents
            .filter {
                it.className.equals(selectedClass, ignoreCase = true) &&
                    it.sectionName.equals(selectedSection, ignoreCase = true)
            }
            .maxOfOrNull { it.slNo } ?: 0
        (maxExisting + 1).toString()
    }
    var slNoInput by remember(initial, suggestedSl) {
        mutableStateOf(initial?.slNo?.takeIf { it > 0 }?.toString() ?: suggestedSl)
    }
    var admissionNo by remember { mutableStateOf(initial?.studentCode ?: nextAdmissionSuggestion) }
    var fullName by remember { mutableStateOf(initial?.fullName ?: "") }
    var passcode by remember { mutableStateOf(initial?.passcode?.ifBlank { "123456" } ?: "123456") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Register Student" else "Edit Student") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (classes.isNotEmpty()) {
                    Text("Class", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        classes.forEach { cls ->
                            FilterChip(
                                selected = selectedClass.equals(cls.name, ignoreCase = true),
                                onClick = {
                                    selectedClass = cls.name
                                    val firstSec = sections.firstOrNull { it.classId == cls.id }?.name
                                    if (!firstSec.isNullOrBlank()) {
                                        selectedSection = firstSec
                                    }
                                },
                                label = { Text(cls.name) }
                            )
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = selectedClass,
                        onValueChange = { selectedClass = it },
                        label = { Text("Class") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (sectionsForSelectedClass.isNotEmpty()) {
                    Text("Section", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        sectionsForSelectedClass.forEach { sec ->
                            FilterChip(
                                selected = selectedSection.equals(sec.name, ignoreCase = true),
                                onClick = { selectedSection = sec.name },
                                label = { Text(sec.name) }
                            )
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = selectedSection,
                        onValueChange = { selectedSection = it },
                        label = { Text("Section") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = slNoInput,
                        onValueChange = { slNoInput = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Sl No.") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(0.35f)
                    )
                    OutlinedTextField(
                        value = admissionNo,
                        onValueChange = { admissionNo = it },
                        label = { Text("Admission No. (ID) *") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(0.65f)
                            .testTag("student_admission_input")
                    )
                }

                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it },
                    label = { Text("Student Full Name *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("student_fullname_input")
                )

                OutlinedTextField(
                    value = passcode,
                    onValueChange = { passcode = it },
                    label = { Text("Common Password *") },
                    supportingText = { Text("Students log in with Admission No. + this password (default 123456).") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = admissionNo.isNotBlank() && fullName.isNotBlank() && passcode.isNotBlank(),
                onClick = {
                    val cleanClass = selectedClass.trim()
                    val cleanSec = selectedSection.trim()
                    val cohort = listOf(cleanClass, cleanSec).filter { it.isNotBlank() }.joinToString(" • ")
                    onSave(
                        StudentEntity(
                            id = initial?.id ?: 0L,
                            studentCode = admissionNo.trim().uppercase(),
                            fullName = fullName.trim(),
                            email = initial?.email?.ifBlank { "${admissionNo.trim().lowercase()}@school.edu" }
                                ?: "${admissionNo.trim().lowercase()}@school.edu",
                            slNo = slNoInput.toIntOrNull() ?: 1,
                            className = cleanClass,
                            sectionName = cleanSec,
                            cohortGroup = cohort.ifBlank { "General" },
                            passcode = passcode.trim().ifBlank { "123456" },
                            createdAt = initial?.createdAt ?: System.currentTimeMillis()
                        )
                    )
                },
                modifier = Modifier.testTag("save_student_button")
            ) {
                Text("Save Student")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun RosterCsvExportDialog(
    scopeLabel: String,
    csvContent: String,
    studentCount: Int,
    onSaveCsvFile: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Export Roster CSV") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "$scopeLabel • $studentCount student(s). Admission No. is used as Student ID with common password 123456.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 220.dp)
                ) {
                    Text(
                        text = csvContent,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(10.dp)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { copyToClipboard(context, "Roster CSV", csvContent) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Copy")
                    }
                    OutlinedButton(
                        onClick = { shareTextContent(context, "Student Roster • $scopeLabel", csvContent) },
                        modifier = Modifier.weight(1f).testTag("share_csv_button")
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Share")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onSaveCsvFile,
                modifier = Modifier.testTag("save_csv_file_button")
            ) {
                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Save .CSV File")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun BulkImportStudentsDialog(
    targetClassName: String,
    targetSectionName: String,
    onDismiss: () -> Unit,
    onImport: (String, String, String) -> Unit
) {
    var csvText by remember {
        mutableStateOf(
            "Sl No.,Admission No.,Name\n1,ADM-2026-007,Priya Patel\n2,ADM-2026-008,David Brooks"
        )
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Import Students CSV") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val targetDesc = listOf(targetClassName, targetSectionName)
                    .filter { it.isNotBlank() }
                    .joinToString(" • ")
                    .ifBlank { "General" }
                Text(
                    text = "Target: $targetDesc. Format: Sl No.,Admission No.,Name (common password 123456 assigned automatically).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = csvText,
                    onValueChange = { csvText = it },
                    minLines = 4,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onImport(csvText, targetClassName, targetSectionName) }) {
                Text("Import Roster")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun AllocateExamDialog(
    exams: List<ExamEntity>,
    allStudents: List<StudentEntity>,
    preselectedStudents: List<StudentEntity>,
    onDismiss: () -> Unit,
    onAllocate: (Long, List<Long>) -> Unit
) {
    var selectedExamId by remember { mutableStateOf(exams.firstOrNull()?.id ?: 0L) }
    var selectedStudentIds by remember { mutableStateOf(preselectedStudents.map { it.id }.toSet()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Allocate Students to Exam") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Target Exam", style = MaterialTheme.typography.labelLarge)
                exams.forEach { ex ->
                    FilterChip(
                        selected = selectedExamId == ex.id,
                        onClick = { selectedExamId = ex.id },
                        label = { Text("${ex.title} (${ex.accessCode})") }
                    )
                }
                HorizontalDivider()
                Text("Select Students (${selectedStudentIds.size})", style = MaterialTheme.typography.labelLarge)
                allStudents.forEach { stu ->
                    val checked = stu.id in selectedStudentIds
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                selectedStudentIds = if (checked) selectedStudentIds - stu.id else selectedStudentIds + stu.id
                            }
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { isChecked ->
                                selectedStudentIds = if (isChecked) selectedStudentIds + stu.id else selectedStudentIds - stu.id
                            }
                        )
                        Text(
                            text = "#${stu.slNo} • ${stu.studentCode} • ${stu.fullName}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = selectedExamId > 0 && selectedStudentIds.isNotEmpty(),
                onClick = { onAllocate(selectedExamId, selectedStudentIds.toList()) }
            ) {
                Text("Allocate (${selectedStudentIds.size})")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
