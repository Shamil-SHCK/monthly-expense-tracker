package com.expensetracker.export

import com.expensetracker.data.local.model.TransactionWithCategory
import com.expensetracker.util.CurrencyUtils
import com.expensetracker.util.DateUtils
import java.io.OutputStream
import java.io.OutputStreamWriter
import java.nio.charset.StandardCharsets

object CsvReportGenerator {

    /**
     * Writes an RFC 4180 compliant CSV file to [outputStream].
     */
    fun generateCsv(
        outputStream: OutputStream,
        transactions: List<TransactionWithCategory>,
        currencySymbol: String
    ) {
        OutputStreamWriter(outputStream, StandardCharsets.UTF_8).use { writer ->
            writer.write("Date,Type,Category,Amount ($currencySymbol),Payment Mode,Note\r\n")
            for (item in transactions) {
                val tx = item.transaction
                val fields = listOf(
                    DateUtils.formatCsvDate(tx.timestamp),
                    tx.type,
                    item.category.name,
                    CurrencyUtils.toEditableString(tx.amountMinor),
                    tx.paymentMode,
                    tx.note ?: ""
                )
                writer.write(fields.joinToString(",") { escapeCsvField(it) })
                writer.write("\r\n")
            }
        }
    }

    private fun escapeCsvField(value: String): String {
        val needsQuotes = value.contains(',') ||
            value.contains('"') ||
            value.contains('\n') ||
            value.contains('\r')
        return if (needsQuotes) {
            "\"${value.replace("\"", "\"\"")}\""
        } else {
            value
        }
    }
}
