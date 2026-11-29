package com.expensetracker.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.expensetracker.data.local.entity.CategoryEntity
import com.expensetracker.data.local.entity.TransactionEntity
import com.expensetracker.data.local.model.TransactionWithCategory
import com.expensetracker.data.preferences.UserPreferencesRepository
import com.expensetracker.data.repository.ExpenseRepository
import com.expensetracker.util.DateUtils
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.YearMonth
import javax.inject.Inject

data class DashboardUiState(
    val selectedMonth: YearMonth = YearMonth.now(),
    val openingBalanceMinor: Long = 0L,
    val totalIncomeMinor: Long = 0L,
    val totalExpenseMinor: Long = 0L,
    val netBalanceMinor: Long = 0L,
    val transactions: List<TransactionWithCategory> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val currencySymbol: String = UserPreferencesRepository.DEFAULT_CURRENCY,
    val searchQuery: String = "",
    val typeFilter: String = "ALL" // "ALL", "INCOME", "EXPENSE"
)

@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val repository: ExpenseRepository,
    userPreferencesRepository: UserPreferencesRepository
) : ViewModel() {

    private val selectedMonth = MutableStateFlow(YearMonth.now())
    private val searchQuery = MutableStateFlow("")
    private val typeFilter = MutableStateFlow("ALL")

    init {
        viewModelScope.launch {
            repository.ensureDefaultCategories()
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val monthTransactionsFlow = selectedMonth.flatMapLatest { month ->
        val (start, end) = DateUtils.monthRangeMillis(month)
        repository.getTransactionsInRange(start, end)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val monthIncomeFlow = selectedMonth.flatMapLatest { month ->
        val (start, end) = DateUtils.monthRangeMillis(month)
        repository.getTotalByTypeInRange("INCOME", start, end)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val monthExpenseFlow = selectedMonth.flatMapLatest { month ->
        val (start, end) = DateUtils.monthRangeMillis(month)
        repository.getTotalByTypeInRange("EXPENSE", start, end)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val openingBalanceFlow = selectedMonth.flatMapLatest { month ->
        val (start, _) = DateUtils.monthRangeMillis(month)
        repository.getNetBalanceBefore(start)
    }

    val uiState: StateFlow<DashboardUiState> = combine(
        selectedMonth,
        openingBalanceFlow,
        monthIncomeFlow,
        monthExpenseFlow,
        monthTransactionsFlow,
        repository.getAllCategories(),
        userPreferencesRepository.currencySymbol,
        searchQuery,
        typeFilter
    ) { values ->
        val month = values[0] as YearMonth
        val opening = values[1] as Long
        val income = values[2] as Long
        val expense = values[3] as Long
        @Suppress("UNCHECKED_CAST")
        val allTransactions = values[4] as List<TransactionWithCategory>
        @Suppress("UNCHECKED_CAST")
        val categories = values[5] as List<CategoryEntity>
        val currency = values[6] as String
        val query = values[7] as String
        val filter = values[8] as String

        val trimmedQuery = query.trim().lowercase()
        val filtered = allTransactions.filter { item ->
            val matchesType = filter == "ALL" || item.transaction.type == filter
            val matchesQuery = trimmedQuery.isEmpty() ||
                item.category.name.lowercase().contains(trimmedQuery) ||
                item.transaction.paymentMode.lowercase().contains(trimmedQuery) ||
                (item.transaction.note?.lowercase()?.contains(trimmedQuery) == true)
            matchesType && matchesQuery
        }

        DashboardUiState(
            selectedMonth = month,
            openingBalanceMinor = opening,
            totalIncomeMinor = income,
            totalExpenseMinor = expense,
            netBalanceMinor = opening + income - expense,
            transactions = filtered,
            categories = categories,
            currencySymbol = currency,
            searchQuery = query,
            typeFilter = filter
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DashboardUiState()
    )

    fun previousMonth() {
        selectedMonth.value = selectedMonth.value.minusMonths(1)
    }

    fun nextMonth() {
        selectedMonth.value = selectedMonth.value.plusMonths(1)
    }

    fun onSearchQueryChange(query: String) {
        searchQuery.value = query
    }

    fun onTypeFilterChange(filter: String) {
        typeFilter.value = filter
    }

    fun saveTransaction(
        existingId: Long?,
        type: String,
        amountMinor: Long,
        categoryId: Long,
        timestamp: Long,
        paymentMode: String,
        note: String?
    ) {
        viewModelScope.launch {
            val cleanNote = note?.trim()?.takeIf { it.isNotEmpty() }
            val entity = TransactionEntity(
                id = existingId ?: 0L,
                type = type,
                amountMinor = amountMinor,
                categoryId = categoryId,
                timestamp = timestamp,
                paymentMode = paymentMode,
                note = cleanNote
            )
            if (existingId == null) {
                repository.insertTransaction(entity)
                if (type == "EXPENSE" && paymentMode == "Savings") {
                    val catName = uiState.value.categories.find { it.id == categoryId }?.name ?: "Expense"
                    val entryTitle = cleanNote ?: "$catName (From Savings)"
                    repository.recordSavingsExpense(
                        title = entryTitle,
                        amountMinor = amountMinor,
                        note = cleanNote,
                        timestamp = timestamp
                    )
                }
            } else {
                repository.updateTransaction(entity)
            }
        }
    }

    fun deleteTransaction(transaction: TransactionEntity) {
        viewModelScope.launch {
            repository.deleteTransaction(transaction)
        }
    }

    fun restoreTransaction(transaction: TransactionEntity) {
        viewModelScope.launch {
            repository.insertTransaction(transaction)
        }
    }
}
