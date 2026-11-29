package com.expensetracker.ui.sections

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.expensetracker.data.local.entity.CategoryEntity
import com.expensetracker.data.local.entity.MoneySectionEntity
import com.expensetracker.data.local.entity.MoneySectionEntryEntity
import com.expensetracker.util.CurrencyUtils
import com.expensetracker.util.DateUtils
import kotlinx.coroutines.launch

@Composable
fun SectionsScreen(
    viewModel: SectionsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    var showNewSectionDialog by remember { mutableStateOf(false) }
    var renamingSection by remember { mutableStateOf<MoneySectionEntity?>(null) }
    var deletingSection by remember { mutableStateOf<MoneySectionEntity?>(null) }

    var showEntrySheet by remember { mutableStateOf(false) }
    var editingEntry by remember { mutableStateOf<MoneySectionEntryEntity?>(null) }
    var addingToCreditEntry by remember { mutableStateOf<MoneySectionEntryEntity?>(null) }
    var reducingCreditEntry by remember { mutableStateOf<MoneySectionEntryEntity?>(null) }
    var showSpendFromSavingsSheet by remember { mutableStateOf(false) }

    val selected = uiState.selectedSection

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        floatingActionButton = {
            if (selected != null) {
                FloatingActionButton(
                    onClick = {
                        editingEntry = null
                        showEntrySheet = true
                    }
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add entry")
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = "Money Sections",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            item {
                SectionsOverviewRow(
                    savingsMinor = uiState.totalSavingsMinor,
                    toGetMinor = uiState.totalCreditToGetMinor,
                    toGiveMinor = uiState.totalCreditToGiveMinor,
                    currencySymbol = uiState.currencySymbol
                )
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    uiState.sections.forEach { item ->
                        FilterChip(
                            selected = item.section.id == selected?.section?.id,
                            onClick = { viewModel.selectSection(item.section.id) },
                            label = { Text(item.section.name) }
                        )
                    }
                    AssistChip(
                        onClick = { showNewSectionDialog = true },
                        leadingIcon = { Icon(Icons.Default.Add, contentDescription = null) },
                        label = { Text("New Section") }
                    )
                }
            }

            if (selected != null) {
                item {
                    val isCreditSection = selected.section.kind == "CREDIT_TO_GET" ||
                        selected.section.kind == "CREDIT_TO_GIVE"
                    val activeTotal = if (isCreditSection) {
                        selected.entries.filter { !it.isSettled }.sumOf { it.amountMinor }
                    } else {
                        selected.entries.sumOf { it.amountMinor }
                    }

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = selected.section.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Text(
                                    text = if (isCreditSection) {
                                        "Pending: ${CurrencyUtils.formatAmount(activeTotal, uiState.currencySymbol)}"
                                    } else {
                                        "Total: ${CurrencyUtils.formatAmount(activeTotal, uiState.currencySymbol)}"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                            if (!isCreditSection) {
                                FilledTonalButton(
                                    onClick = { showSpendFromSavingsSheet = true }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Remove,
                                        contentDescription = null,
                                        modifier = Modifier.padding(end = 4.dp)
                                    )
                                    Text("Expense")
                                }
                            }
                            if (!selected.section.isDefault) {
                                IconButton(onClick = { renamingSection = selected.section }) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = "Rename section",
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                                IconButton(onClick = { deletingSection = selected.section }) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Delete section",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }

                if (selected.entries.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 40.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            val hint = when (selected.section.kind) {
                                "CREDIT_TO_GET" -> "No people owe you yet.\nTap + to add a person and amount."
                                "CREDIT_TO_GIVE" -> "You don't owe anyone yet.\nTap + to add a person and amount."
                                "SAVINGS" -> "No savings entries yet.\nTap + to record your savings."
                                else -> "No entries in ${selected.section.name}.\nTap + to add details."
                            }
                            Text(
                                text = hint,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    val isCreditSection = selected.section.kind == "CREDIT_TO_GET" ||
                        selected.section.kind == "CREDIT_TO_GIVE"

                    items(
                        items = selected.entries,
                        key = { it.id }
                    ) { entry ->
                        SwipeableSectionEntryItem(
                            entry = entry,
                            showSettledToggle = isCreditSection,
                            sectionKind = selected.section.kind,
                            currencySymbol = uiState.currencySymbol,
                            onClick = {
                                editingEntry = entry
                                showEntrySheet = true
                            },
                            onAddAmount = if (isCreditSection && !entry.isSettled) {
                                { addingToCreditEntry = entry }
                            } else {
                                null
                            },
                            onReduceAmount = if (isCreditSection && !entry.isSettled) {
                                { reducingCreditEntry = entry }
                            } else {
                                null
                            },
                            onToggleSettled = { viewModel.toggleSettled(entry) },
                            onDelete = {
                                viewModel.deleteEntry(entry)
                                coroutineScope.launch {
                                    snackbarHostState.currentSnackbarData?.dismiss()
                                    val res = snackbarHostState.showSnackbar(
                                        message = "Entry deleted",
                                        actionLabel = "Undo",
                                        duration = SnackbarDuration.Short
                                    )
                                    if (res == SnackbarResult.ActionPerformed) {
                                        viewModel.restoreEntry(entry)
                                    }
                                }
                            }
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(72.dp)) }
        }
    }

    if (showNewSectionDialog) {
        SectionNameDialog(
            title = "New Money Section",
            initialName = "",
            confirmLabel = "Create",
            onDismiss = { showNewSectionDialog = false },
            onConfirm = { name ->
                viewModel.addSection(name)
                showNewSectionDialog = false
            }
        )
    }

    renamingSection?.let { sec ->
        SectionNameDialog(
            title = "Rename Section",
            initialName = sec.name,
            confirmLabel = "Save",
            onDismiss = { renamingSection = null },
            onConfirm = { newName ->
                viewModel.renameSection(sec, newName)
                renamingSection = null
            }
        )
    }

    deletingSection?.let { sec ->
        AlertDialog(
            onDismissRequest = { deletingSection = null },
            title = { Text("Delete \"${sec.name}\"?") },
            text = { Text("This will delete the section and all entries inside it.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteSection(sec)
                        deletingSection = null
                    }
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingSection = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showEntrySheet && selected != null) {
        SectionEntryBottomSheet(
            section = selected.section,
            existing = editingEntry,
            currencySymbol = uiState.currencySymbol,
            onDismiss = { showEntrySheet = false },
            onSave = { existingId, title, amountMinor, note, timestamp, isSettled ->
                viewModel.saveEntry(
                    existingId = existingId,
                    sectionId = selected.section.id,
                    sectionKind = selected.section.kind,
                    title = title,
                    amountMinor = amountMinor,
                    note = note,
                    timestamp = timestamp,
                    isSettled = isSettled
                )
                showEntrySheet = false
            }
        )
    }

    addingToCreditEntry?.let { targetEntry ->
        AddCreditAmountDialog(
            entry = targetEntry,
            currencySymbol = uiState.currencySymbol,
            onDismiss = { addingToCreditEntry = null },
            onConfirm = { addedMinor, note ->
                viewModel.addAmountToCredit(targetEntry, addedMinor, note)
                addingToCreditEntry = null
            }
        )
    }

    reducingCreditEntry?.let { targetEntry ->
        ReduceCreditDialog(
            entry = targetEntry,
            sectionKind = selected?.section?.kind ?: "CREDIT_TO_GET",
            currencySymbol = uiState.currencySymbol,
            onDismiss = { reducingCreditEntry = null },
            onConfirm = { reducedMinor, note ->
                viewModel.reduceCredit(targetEntry, reducedMinor, note)
                reducingCreditEntry = null
            }
        )
    }

    if (showSpendFromSavingsSheet && selected != null) {
        SpendFromSectionBottomSheet(
            sectionName = selected.section.name,
            categories = uiState.expenseCategories,
            currencySymbol = uiState.currencySymbol,
            onDismiss = { showSpendFromSavingsSheet = false },
            onSave = { title, amountMinor, categoryId, note, timestamp ->
                viewModel.spendFromSection(
                    section = selected.section,
                    title = title,
                    amountMinor = amountMinor,
                    categoryId = categoryId,
                    note = note,
                    timestamp = timestamp
                )
                showSpendFromSavingsSheet = false
            }
        )
    }
}

@Composable
private fun SectionsOverviewRow(
    savingsMinor: Long,
    toGetMinor: Long,
    toGiveMinor: Long,
    currencySymbol: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OverviewMiniCard(
            label = "Savings",
            amount = CurrencyUtils.formatAmount(savingsMinor, currencySymbol),
            amountColor = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f)
        )
        OverviewMiniCard(
            label = "To Get",
            amount = CurrencyUtils.formatAmount(toGetMinor, currencySymbol),
            amountColor = Color(0xFF2E7D32),
            modifier = Modifier.weight(1f)
        )
        OverviewMiniCard(
            label = "To Give",
            amount = CurrencyUtils.formatAmount(toGiveMinor, currencySymbol),
            amountColor = MaterialTheme.colorScheme.error,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun OverviewMiniCard(
    label: String,
    amount: String,
    amountColor: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = amount,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = amountColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeableSectionEntryItem(
    entry: MoneySectionEntryEntity,
    showSettledToggle: Boolean,
    sectionKind: String,
    currencySymbol: String,
    onClick: () -> Unit,
    onAddAmount: (() -> Unit)?,
    onReduceAmount: (() -> Unit)?,
    onToggleSettled: () -> Unit,
    onDelete: () -> Unit
) {
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) {
                onDelete()
                true
            } else {
                false
            }
        }
    )

    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            val bgColor by animateColorAsState(
                targetValue = if (dismissState.targetValue == SwipeToDismissBoxValue.EndToStart) {
                    MaterialTheme.colorScheme.errorContainer
                } else {
                    Color.Transparent
                },
                label = "sectionSwipeBg"
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(bgColor, shape = MaterialTheme.shapes.medium)
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "Delete",
                    tint = MaterialTheme.colorScheme.onErrorContainer
                )
            }
        }
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showSettledToggle) {
                    IconButton(onClick = onToggleSettled) {
                        Icon(
                            imageVector = if (entry.isSettled) {
                                Icons.Default.CheckCircle
                            } else {
                                Icons.Outlined.RadioButtonUnchecked
                            },
                            contentDescription = if (entry.isSettled) "Settled" else "Mark settled",
                            tint = if (entry.isSettled) {
                                Color(0xFF2E7D32)
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.width(4.dp))
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = entry.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium,
                        textDecoration = if (entry.isSettled) TextDecoration.LineThrough else null
                    )
                    val subtitle = buildString {
                        append(DateUtils.formatDateOnly(entry.timestamp))
                        if (entry.isSettled) {
                            append(" â€¢ Settled")
                        }
                        if (!entry.note.isNullOrBlank()) {
                            append(" â€¢ ")
                            append(entry.note)
                        }
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                val amtColor = when {
                    entry.isSettled -> MaterialTheme.colorScheme.onSurfaceVariant
                    entry.amountMinor < 0L -> MaterialTheme.colorScheme.error
                    sectionKind == "CREDIT_TO_GET" -> Color(0xFF2E7D32)
                    sectionKind == "CREDIT_TO_GIVE" -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.primary
                }
                Text(
                    text = CurrencyUtils.formatAmount(entry.amountMinor, currencySymbol),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = amtColor,
                    textDecoration = if (entry.isSettled) TextDecoration.LineThrough else null
                )
                if (onReduceAmount != null) {
                    IconButton(onClick = onReduceAmount) {
                        Icon(
                            imageVector = Icons.Default.Remove,
                            contentDescription = "Reduce credit",
                            tint = Color(0xFF2E7D32)
                        )
                    }
                }
                if (onAddAmount != null) {
                    IconButton(onClick = onAddAmount) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Add more amount",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AddCreditAmountDialog(
    entry: MoneySectionEntryEntity,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onConfirm: (addedMinor: Long, note: String?) -> Unit
) {
    var amountText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    val addedPreviewMinor = CurrencyUtils.parseToMinorUnits(amountText) ?: 0L
    val newTotalMinor = entry.amountMinor + addedPreviewMinor

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Amount â€” ${entry.title}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Current: ${CurrencyUtils.formatAmount(entry.amountMinor, currencySymbol)}  â†’  New Total: ${CurrencyUtils.formatAmount(newTotalMinor, currencySymbol)}",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.primary
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { input ->
                        if (input.isEmpty() || input.matches(Regex("^\\d*\\.?\\d{0,2}$"))) {
                            amountText = input
                            error = null
                        }
                    },
                    label = { Text("Additional Amount ($currencySymbol)") },
                    prefix = { Text("$currencySymbol ") },
                    isError = error != null,
                    supportingText = error?.let { { Text(it) } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val minor = CurrencyUtils.parseToMinorUnits(amountText)
                    if (minor == null) {
                        error = "Enter a valid amount greater than 0"
                        return@Button
                    }
                    onConfirm(minor, note)
                }
            ) {
                Text("Add")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun ReduceCreditDialog(
    entry: MoneySectionEntryEntity,
    sectionKind: String,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onConfirm: (reducedMinor: Long, note: String?) -> Unit
) {
    var amountText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    val reducedPreviewMinor = CurrencyUtils.parseToMinorUnits(amountText) ?: 0L
    val remainingPreviewMinor = (entry.amountMinor - reducedPreviewMinor).coerceAtLeast(0L)
    val actionWord = if (sectionKind == "CREDIT_TO_GET") "Received" else "Paid"

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("$actionWord from ${entry.title}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Current: ${CurrencyUtils.formatAmount(entry.amountMinor, currencySymbol)}  â†’  Remaining: ${CurrencyUtils.formatAmount(remainingPreviewMinor, currencySymbol)}",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFF2E7D32)
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { input ->
                        if (input.isEmpty() || input.matches(Regex("^\\d*\\.?\\d{0,2}$"))) {
                            amountText = input
                            error = null
                        }
                    },
                    label = { Text("Amount $actionWord ($currencySymbol)") },
                    prefix = { Text("$currencySymbol ") },
                    isError = error != null,
                    supportingText = error?.let { { Text(it) } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val minor = CurrencyUtils.parseToMinorUnits(amountText)
                    if (minor == null) {
                        error = "Enter a valid amount greater than 0"
                        return@Button
                    }
                    if (minor > entry.amountMinor) {
                        error = "Cannot exceed current balance (${CurrencyUtils.formatAmount(entry.amountMinor, currencySymbol)})"
                        return@Button
                    }
                    onConfirm(minor, note)
                }
            ) {
                Text("Reduce")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun SpendFromSectionBottomSheet(
    sectionName: String,
    categories: List<CategoryEntity>,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        amountMinor: Long,
        categoryId: Long,
        note: String?,
        timestamp: Long
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember { mutableStateOf("") }
    var titleError by remember { mutableStateOf<String?>(null) }
    var amountText by remember { mutableStateOf("") }
    var amountError by remember { mutableStateOf<String?>(null) }
    var selectedCategoryId by remember { mutableLongStateOf(categories.firstOrNull()?.id ?: 0L) }
    var note by remember { mutableStateOf("") }
    var timestamp by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showDatePicker by remember { mutableStateOf(false) }

    LaunchedEffect(categories) {
        if (categories.none { it.id == selectedCategoryId }) {
            selectedCategoryId = categories.firstOrNull()?.id ?: 0L
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Expense from $sectionName",
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = "Deducts from your $sectionName total and logs the expense in your history.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = title,
                onValueChange = {
                    title = it
                    titleError = null
                },
                label = { Text("Item / Purpose (e.g. New Phone, College IV)") },
                isError = titleError != null,
                supportingText = titleError?.let { { Text(it) } },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = amountText,
                onValueChange = { input ->
                    if (input.isEmpty() || input.matches(Regex("^\\d*\\.?\\d{0,2}$"))) {
                        amountText = input
                        amountError = null
                    }
                },
                label = { Text("Amount ($currencySymbol)") },
                prefix = { Text("$currencySymbol ") },
                isError = amountError != null,
                supportingText = amountError?.let { { Text(it) } },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Text(
                text = "Category",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                categories.forEach { cat ->
                    FilterChip(
                        selected = cat.id == selectedCategoryId,
                        onClick = { selectedCategoryId = cat.id },
                        label = { Text(cat.name) }
                    )
                }
            }

            OutlinedButton(
                onClick = { showDatePicker = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Default.CalendarToday,
                    contentDescription = null,
                    modifier = Modifier.padding(end = 8.dp)
                )
                Text("Date: ${DateUtils.formatDateOnly(timestamp)}")
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Note (optional)") },
                maxLines = 2,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        if (title.trim().isEmpty()) {
                            titleError = "Enter an item or purpose"
                            return@Button
                        }
                        val minor = CurrencyUtils.parseToMinorUnits(amountText)
                        if (minor == null) {
                            amountError = "Enter a valid amount greater than 0"
                            return@Button
                        }
                        if (selectedCategoryId == 0L) {
                            amountError = "Please select a category"
                            return@Button
                        }
                        onSave(title, minor, selectedCategoryId, note, timestamp)
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Save Expense")
                }
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = timestamp)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { timestamp = it }
                        showDatePicker = false
                    }
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@Composable
private fun SectionNameDialog(
    title: String,
    initialName: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    error = null
                },
                label = { Text("Section Name") },
                placeholder = { Text("e.g. Emergency Fund, Gold, Chit") },
                isError = error != null,
                supportingText = error?.let { { Text(it) } },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.trim().isEmpty()) {
                        error = "Enter a section name"
                        return@Button
                    }
                    onConfirm(name)
                }
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SectionEntryBottomSheet(
    section: MoneySectionEntity,
    existing: MoneySectionEntryEntity?,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onSave: (
        existingId: Long?,
        title: String,
        amountMinor: Long,
        note: String?,
        timestamp: Long,
        isSettled: Boolean
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isCredit = section.kind == "CREDIT_TO_GET" || section.kind == "CREDIT_TO_GIVE"

    var title by remember(existing) { mutableStateOf(existing?.title ?: "") }
    var titleError by remember { mutableStateOf<String?>(null) }
    var amountText by remember(existing) {
        mutableStateOf(existing?.amountMinor?.let { CurrencyUtils.toEditableString(it) } ?: "")
    }
    var amountError by remember { mutableStateOf<String?>(null) }
    var note by remember(existing) { mutableStateOf(existing?.note ?: "") }
    var timestamp by remember(existing) {
        mutableLongStateOf(existing?.timestamp ?: System.currentTimeMillis())
    }
    var isSettled by remember(existing) { mutableStateOf(existing?.isSettled ?: false) }
    var showDatePicker by remember { mutableStateOf(false) }

    val titleLabel = when (section.kind) {
        "CREDIT_TO_GET" -> "Person Name (Owes You)"
        "CREDIT_TO_GIVE" -> "Person Name (You Owe)"
        "SAVINGS" -> "Savings Name / Account"
        else -> "Title / Description"
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (existing == null) "Add to ${section.name}" else "Edit in ${section.name}",
                style = MaterialTheme.typography.titleLarge
            )

            OutlinedTextField(
                value = title,
                onValueChange = {
                    title = it
                    titleError = null
                },
                label = { Text(titleLabel) },
                isError = titleError != null,
                supportingText = titleError?.let { { Text(it) } },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = amountText,
                onValueChange = { input ->
                    if (input.isEmpty() || input.matches(Regex("^\\d*\\.?\\d{0,2}$"))) {
                        amountText = input
                        amountError = null
                    }
                },
                label = { Text("Amount ($currencySymbol)") },
                prefix = { Text("$currencySymbol ") },
                isError = amountError != null,
                supportingText = amountError?.let { { Text(it) } },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedButton(
                onClick = { showDatePicker = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Default.CalendarToday,
                    contentDescription = null,
                    modifier = Modifier.padding(end = 8.dp)
                )
                Text("Date: ${DateUtils.formatDateOnly(timestamp)}")
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Note (optional)") },
                maxLines = 2,
                modifier = Modifier.fillMaxWidth()
            )

            if (isCredit) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { isSettled = !isSettled },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = isSettled,
                        onCheckedChange = { isSettled = it }
                    )
                    Text(
                        text = if (section.kind == "CREDIT_TO_GET") {
                            "Mark as Received (Settled)"
                        } else {
                            "Mark as Paid (Settled)"
                        },
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        if (title.trim().isEmpty()) {
                            titleError = "Please enter a name or title"
                            return@Button
                        }
                        val minor = CurrencyUtils.parseToMinorUnits(amountText)
                        if (minor == null) {
                            amountError = "Enter a valid amount greater than 0"
                            return@Button
                        }
                        onSave(
                            existing?.id,
                            title,
                            minor,
                            note,
                            timestamp,
                            isSettled
                        )
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Save")
                }
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = timestamp)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { timestamp = it }
                        showDatePicker = false
                    }
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}
