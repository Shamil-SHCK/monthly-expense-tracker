package com.expensetracker.ui.reports

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.expensetracker.data.local.model.CategoryTotal
import com.expensetracker.data.preferences.UserPreferencesRepository
import com.expensetracker.data.repository.ExpenseRepository
import com.expensetracker.export.CsvReportGenerator
import com.expensetracker.export.PdfReportGenerator
import com.expensetracker.util.DateUtils
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext
import java.io.OutputStream
import java.time.YearMonth
import javax.inject.Inject

data class MonthlyBarPoint(
    val month: YearMonth,
    val label: String,
    val incomeMinor: Long,
    val expenseMinor: Long
)

data class ReportsUiState(
    val selectedMonth: YearMonth = YearMonth.now(),
    val totalIncomeMinor: Long = 0L,
    val totalExpenseMinor: Long = 0L,
    val netBalanceMinor: Long = 0L,
    val breakdownType: String = "EXPENSE",
    val categoryTotals: List<CategoryTotal> = emptyList(),
    val sixMonthHistory: List<MonthlyBarPoint> = emptyList(),
    val currencySymbol: String = UserPreferencesRepository.DEFAULT_CURRENCY
)

@HiltViewModel
class ReportsViewModel @Inject constructor(
    private val repository: ExpenseRepository,
    userPreferencesRepository: UserPreferencesRepository
) : ViewModel() {

    private val selectedMonth = MutableStateFlow(YearMonth.now())
    private val breakdownType = MutableStateFlow("EXPENSE")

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
    private val categoryTotalsFlow = combine(selectedMonth, breakdownType) { month, type ->
        month to type
    }.flatMapLatest { (month, type) ->
        val (start, end) = DateUtils.monthRangeMillis(month)
        repository.getCategoryTotalsInRange(type, start, end)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val sixMonthHistoryFlow = selectedMonth.flatMapLatest { endMonth ->
        val months = (5 downTo 0).map { offset -> endMonth.minusMonths(offset.toLong()) }
        val start = DateUtils.monthRangeMillis(months.first()).first
        val end = DateUtils.monthRangeMillis(endMonth).second
        repository.getTransactionsInRange(start, end).let { flow ->
            combine(flow, MutableStateFlow(months)) { transactions, monthList ->
                monthList.map { ym ->
                    val (mStart, mEnd) = DateUtils.monthRangeMillis(ym)
                    var inc = 0L
                    var exp = 0L
                    for (item in transactions) {
                        val ts = item.transaction.timestamp
                        if (ts >= mStart && ts < mEnd) {
                            if (item.transaction.type == "INCOME") {
                                inc += item.transaction.amountMinor
                            } else {
                                exp += item.transaction.amountMinor
                            }
                        }
                    }
                    MonthlyBarPoint(
                        month = ym,
                        label = DateUtils.formatShortMonth(ym),
                        incomeMinor = inc,
                        expenseMinor = exp
                    )
                }
            }
        }
    }

    val uiState: StateFlow<ReportsUiState> = combine(
        selectedMonth,
        monthIncomeFlow,
        monthExpenseFlow,
        breakdownType,
        categoryTotalsFlow,
        sixMonthHistoryFlow,
        userPreferencesRepository.currencySymbol
    ) { values ->
        val month = values[0] as YearMonth
        val income = values[1] as Long
        val expense = values[2] as Long
        val type = values[3] as String
        @Suppress("UNCHECKED_CAST")
        val categories = values[4] as List<CategoryTotal>
        @Suppress("UNCHECKED_CAST")
        val history = values[5] as List<MonthlyBarPoint>
        val currency = values[6] as String

        ReportsUiState(
            selectedMonth = month,
            totalIncomeMinor = income,
            totalExpenseMinor = expense,
            netBalanceMinor = income - expense,
            breakdownType = type,
            categoryTotals = categories,
            sixMonthHistory = history,
            currencySymbol = currency
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ReportsUiState()
    )

    fun previousMonth() {
        selectedMonth.value = selectedMonth.value.minusMonths(1)
    }

    fun nextMonth() {
        selectedMonth.value = selectedMonth.value.plusMonths(1)
    }

    fun setBreakdownType(type: String) {
        breakdownType.value = type
    }

    suspend fun exportPdf(outputStream: OutputStream) = withContext(Dispatchers.IO) {
        val state = uiState.value
        val (start, end) = DateUtils.monthRangeMillis(state.selectedMonth)
        val openingBalance = repository.getNetBalanceBeforeOnce(start)
        val transactions = repository.getTransactionsInRangeOnce(start, end)
        PdfReportGenerator.generateMonthlyReport(
            outputStream = outputStream,
            month = state.selectedMonth,
            transactions = transactions,
            openingBalanceMinor = openingBalance,
            totalIncomeMinor = state.totalIncomeMinor,
            totalExpenseMinor = state.totalExpenseMinor,
            currencySymbol = state.currencySymbol
        )
    }

    suspend fun exportCsv(outputStream: OutputStream) = withContext(Dispatchers.IO) {
        val state = uiState.value
        val (start, end) = DateUtils.monthRangeMillis(state.selectedMonth)
        val transactions = repository.getTransactionsInRangeOnce(start, end)
        CsvReportGenerator.generateCsv(
            outputStream = outputStream,
            transactions = transactions,
            currencySymbol = state.currencySymbol
        )
    }
}
