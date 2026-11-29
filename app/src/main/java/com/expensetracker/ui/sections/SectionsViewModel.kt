package com.expensetracker.ui.sections

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.expensetracker.data.local.entity.CategoryEntity
import com.expensetracker.data.local.entity.MoneySectionEntity
import com.expensetracker.data.local.entity.MoneySectionEntryEntity
import com.expensetracker.data.local.model.MoneySectionWithEntries
import com.expensetracker.data.preferences.UserPreferencesRepository
import com.expensetracker.data.repository.ExpenseRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SectionsUiState(
    val sections: List<MoneySectionWithEntries> = emptyList(),
    val selectedSectionId: Long? = null,
    val totalSavingsMinor: Long = 0L,
    val totalCreditToGetMinor: Long = 0L,
    val totalCreditToGiveMinor: Long = 0L,
    val expenseCategories: List<CategoryEntity> = emptyList(),
    val currencySymbol: String = UserPreferencesRepository.DEFAULT_CURRENCY
) {
    val selectedSection: MoneySectionWithEntries?
        get() = sections.find { it.section.id == selectedSectionId } ?: sections.firstOrNull()
}

@HiltViewModel
class SectionsViewModel @Inject constructor(
    private val repository: ExpenseRepository,
    userPreferencesRepository: UserPreferencesRepository
) : ViewModel() {

    private val selectedSectionId = MutableStateFlow<Long?>(null)

    init {
        viewModelScope.launch {
            repository.ensureDefaultCategories()
            repository.ensureDefaultSections()
        }
    }

    val uiState: StateFlow<SectionsUiState> = combine(
        repository.getAllSectionsWithEntries(),
        selectedSectionId,
        repository.getCategoriesByType("EXPENSE"),
        userPreferencesRepository.currencySymbol
    ) { sections, currentId, expenseCategories, currency ->
        val sortedSections = sections.map { item ->
            item.copy(entries = item.entries.sortedWith(compareBy<MoneySectionEntryEntity> { it.isSettled }.thenByDescending { it.timestamp }.thenByDescending { it.id }))
        }

        val savingsTotal = sortedSections
            .filter { it.section.kind == "SAVINGS" }
            .sumOf { sec -> sec.entries.sumOf { it.amountMinor } }

        val toGetTotal = sortedSections
            .filter { it.section.kind == "CREDIT_TO_GET" }
            .sumOf { sec -> sec.entries.filter { !it.isSettled }.sumOf { it.amountMinor } }

        val toGiveTotal = sortedSections
            .filter { it.section.kind == "CREDIT_TO_GIVE" }
            .sumOf { sec -> sec.entries.filter { !it.isSettled }.sumOf { it.amountMinor } }

        val resolvedId = if (sortedSections.any { it.section.id == currentId }) {
            currentId
        } else {
            sortedSections.firstOrNull()?.section?.id
        }

        SectionsUiState(
            sections = sortedSections,
            selectedSectionId = resolvedId,
            totalSavingsMinor = savingsTotal,
            totalCreditToGetMinor = toGetTotal,
            totalCreditToGiveMinor = toGiveTotal,
            expenseCategories = expenseCategories,
            currencySymbol = currency
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SectionsUiState()
    )

    fun selectSection(sectionId: Long) {
        selectedSectionId.value = sectionId
    }

    fun addSection(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val newId = repository.insertSection(
                MoneySectionEntity(
                    name = trimmed,
                    kind = "CUSTOM",
                    isDefault = false
                )
            )
            selectedSectionId.value = newId
        }
    }

    fun renameSection(section: MoneySectionEntity, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            repository.updateSection(section.copy(name = trimmed))
        }
    }

    fun deleteSection(section: MoneySectionEntity) {
        if (section.isDefault) return
        viewModelScope.launch {
            repository.deleteSection(section)
        }
    }

    fun saveEntry(
        existingId: Long?,
        sectionId: Long,
        sectionKind: String,
        title: String,
        amountMinor: Long,
        note: String?,
        timestamp: Long,
        isSettled: Boolean
    ) {
        viewModelScope.launch {
            val cleanTitle = title.trim()
            val cleanNote = note?.trim()?.takeIf { it.isNotEmpty() }
            val isCredit = sectionKind == "CREDIT_TO_GET" || sectionKind == "CREDIT_TO_GIVE"

            if (existingId == null) {
                if (isCredit && !isSettled) {
                    val existingCredit = repository.findUnsettledCreditEntry(sectionId, cleanTitle)
                    if (existingCredit != null) {
                        repository.addAmountToCreditEntry(
                            entry = existingCredit,
                            addedAmountMinor = amountMinor,
                            additionalNote = cleanNote,
                            timestamp = timestamp
                        )
                        return@launch
                    }
                }
                repository.insertSectionEntry(
                    MoneySectionEntryEntity(
                        id = 0L,
                        sectionId = sectionId,
                        title = cleanTitle,
                        amountMinor = amountMinor,
                        note = cleanNote,
                        timestamp = timestamp,
                        isSettled = isSettled
                    )
                )
            } else {
                repository.updateSectionEntry(
                    MoneySectionEntryEntity(
                        id = existingId,
                        sectionId = sectionId,
                        title = cleanTitle,
                        amountMinor = amountMinor,
                        note = cleanNote,
                        timestamp = timestamp,
                        isSettled = isSettled
                    )
                )
            }
        }
    }

    fun addAmountToCredit(
        entry: MoneySectionEntryEntity,
        addedAmountMinor: Long,
        note: String?
    ) {
        viewModelScope.launch {
            repository.addAmountToCreditEntry(
                entry = entry,
                addedAmountMinor = addedAmountMinor,
                additionalNote = note,
                timestamp = System.currentTimeMillis()
            )
        }
    }

    fun reduceCredit(
        entry: MoneySectionEntryEntity,
        reducedAmountMinor: Long,
        note: String?
    ) {
        viewModelScope.launch {
            repository.reduceCreditEntry(
                entry = entry,
                reducedAmountMinor = reducedAmountMinor,
                additionalNote = note,
                timestamp = System.currentTimeMillis()
            )
        }
    }

    fun spendFromSection(
        section: MoneySectionEntity,
        title: String,
        amountMinor: Long,
        categoryId: Long,
        note: String?,
        timestamp: Long
    ) {
        viewModelScope.launch {
            repository.spendFromSection(
                section = section,
                title = title,
                amountMinor = amountMinor,
                categoryId = categoryId,
                note = note,
                timestamp = timestamp
            )
        }
    }

    fun toggleSettled(entry: MoneySectionEntryEntity) {
        viewModelScope.launch {
            repository.updateSectionEntry(entry.copy(isSettled = !entry.isSettled))
        }
    }

    fun deleteEntry(entry: MoneySectionEntryEntity) {
        viewModelScope.launch {
            repository.deleteSectionEntry(entry)
        }
    }

    fun restoreEntry(entry: MoneySectionEntryEntity) {
        viewModelScope.launch {
            repository.insertSectionEntry(entry)
        }
    }
}
