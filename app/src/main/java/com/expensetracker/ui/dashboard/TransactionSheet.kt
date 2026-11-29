package com.expensetracker.ui.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.expensetracker.data.local.entity.CategoryEntity
import com.expensetracker.data.local.model.TransactionWithCategory
import com.expensetracker.util.CurrencyUtils
import com.expensetracker.util.DateUtils

private val INCOME_PAYMENT_MODES = listOf("Cash", "UPI", "Card", "Bank")
private val EXPENSE_PAYMENT_MODES = listOf("Cash", "UPI", "Card", "Bank", "Savings")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TransactionBottomSheet(
    existing: TransactionWithCategory?,
    categories: List<CategoryEntity>,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onSave: (
        existingId: Long?,
        type: String,
        amountMinor: Long,
        categoryId: Long,
        timestamp: Long,
        paymentMode: String,
        note: String?
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var type by remember(existing) {
        mutableStateOf(existing?.transaction?.type ?: "EXPENSE")
    }
    var amountText by remember(existing) {
        mutableStateOf(
            existing?.transaction?.amountMinor?.let { CurrencyUtils.toEditableString(it) } ?: ""
        )
    }
    var amountError by remember { mutableStateOf<String?>(null) }

    val filteredCategories = remember(categories, type) {
        categories.filter { it.type == type }
    }

    var selectedCategoryId by remember(existing) {
        mutableLongStateOf(existing?.transaction?.categoryId ?: 0L)
    }

    var paymentMode by remember(existing) {
        mutableStateOf(existing?.transaction?.paymentMode ?: "UPI")
    }
    val availableModes = if (type == "EXPENSE") EXPENSE_PAYMENT_MODES else INCOME_PAYMENT_MODES

    LaunchedEffect(type, filteredCategories) {
        if (filteredCategories.none { it.id == selectedCategoryId }) {
            selectedCategoryId = filteredCategories.firstOrNull()?.id ?: 0L
        }
        if (type == "INCOME" && paymentMode == "Savings") {
            paymentMode = "UPI"
        }
    }
    var timestamp by remember(existing) {
        mutableLongStateOf(existing?.transaction?.timestamp ?: System.currentTimeMillis())
    }
    var note by remember(existing) {
        mutableStateOf(existing?.transaction?.note ?: "")
    }
    var showDatePicker by remember { mutableStateOf(false) }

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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = if (existing == null) "Add Transaction" else "Edit Transaction",
                style = MaterialTheme.typography.titleLarge
            )

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = type == "EXPENSE",
                    onClick = { type = "EXPENSE" },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                ) {
                    Text("Expense")
                }
                SegmentedButton(
                    selected = type == "INCOME",
                    onClick = { type = "INCOME" },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                ) {
                    Text("Money Came")
                }
            }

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
                filteredCategories.forEach { category ->
                    FilterChip(
                        selected = category.id == selectedCategoryId,
                        onClick = { selectedCategoryId = category.id },
                        label = { Text(category.name) }
                    )
                }
            }

            Text(
                text = "Payment Mode",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                availableModes.forEach { mode ->
                    FilterChip(
                        selected = mode == paymentMode,
                        onClick = { paymentMode = mode },
                        label = { Text(mode) }
                    )
                }
            }

            if (type == "EXPENSE" && paymentMode == "Savings") {
                Text(
                    text = "This expense will be deducted from your Savings section.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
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

            Spacer(modifier = Modifier.height(4.dp))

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
                        val minor = CurrencyUtils.parseToMinorUnits(amountText)
                        if (minor == null) {
                            amountError = "Enter a valid amount greater than 0"
                            return@Button
                        }
                        if (selectedCategoryId == 0L) {
                            amountError = "Please select a category"
                            return@Button
                        }
                        onSave(
                            existing?.transaction?.id,
                            type,
                            minor,
                            selectedCategoryId,
                            timestamp,
                            paymentMode,
                            note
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
                        datePickerState.selectedDateMillis?.let { selected ->
                            timestamp = selected
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}
