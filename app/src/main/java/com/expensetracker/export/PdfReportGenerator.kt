package com.expensetracker.export

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import com.expensetracker.data.local.model.TransactionWithCategory
import com.expensetracker.util.CurrencyUtils
import com.expensetracker.util.DateUtils
import java.io.OutputStream
import java.time.YearMonth

object PdfReportGenerator {

    private const val PAGE_WIDTH = 595   // A4 width in PostScript points
    private const val PAGE_HEIGHT = 842  // A4 height in PostScript points
    private const val MARGIN = 40f
    private const val CONTENT_WIDTH = PAGE_WIDTH - 2 * MARGIN

    fun generateMonthlyReport(
        outputStream: OutputStream,
        month: YearMonth,
        transactions: List<TransactionWithCategory>,
        openingBalanceMinor: Long,
        totalIncomeMinor: Long,
        totalExpenseMinor: Long,
        currencySymbol: String
    ) {
        val document = PdfDocument()

        val titlePaint = Paint().apply {
            color = Color.BLACK
            textSize = 18f
            isFakeBoldText = true
            isAntiAlias = true
        }
        val subtitlePaint = Paint().apply {
            color = Color.DKGRAY
            textSize = 11f
            isAntiAlias = true
        }
        val sectionPaint = Paint().apply {
            color = Color.BLACK
            textSize = 13f
            isFakeBoldText = true
            isAntiAlias = true
        }
        val headerPaint = Paint().apply {
            color = Color.WHITE
            textSize = 10f
            isFakeBoldText = true
            isAntiAlias = true
        }
        val headerBgPaint = Paint().apply {
            color = Color.rgb(55, 71, 79)
            style = Paint.Style.FILL
        }
        val rowTextPaint = Paint().apply {
            color = Color.BLACK
            textSize = 9.5f
            isAntiAlias = true
        }
        val incomePaint = Paint(rowTextPaint).apply {
            color = Color.rgb(46, 125, 50)
        }
        val expensePaint = Paint(rowTextPaint).apply {
            color = Color.rgb(198, 40, 40)
        }
        val linePaint = Paint().apply {
            color = Color.LTGRAY
            strokeWidth = 0.8f
        }

        var pageNumber = 1
        var page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
        var canvas = page.canvas
        var y = MARGIN + 10f

        // Header
        canvas.drawText("Monthly Financial Statement", MARGIN, y, titlePaint)
        y += 20f
        canvas.drawText(
            "Period: ${DateUtils.formatMonthYear(month)}   |   Generated: ${DateUtils.formatDateOnly(System.currentTimeMillis())}",
            MARGIN,
            y,
            subtitlePaint
        )
        y += 18f
        canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, linePaint)
        y += 20f

        // Summary Totals
        val netMinor = openingBalanceMinor + totalIncomeMinor - totalExpenseMinor
        canvas.drawText("Summary", MARGIN, y, sectionPaint)
        y += 18f
        val openingPrefix = if (openingBalanceMinor > 0L) "+" else ""
        canvas.drawText(
            "Opening Balance (Carried Forward): $openingPrefix${CurrencyUtils.formatAmount(openingBalanceMinor, currencySymbol)}",
            MARGIN,
            y,
            subtitlePaint
        )
        y += 16f
        canvas.drawText("Total Income:   ${CurrencyUtils.formatAmount(totalIncomeMinor, currencySymbol)}", MARGIN, y, incomePaint.apply { textSize = 11f })
        y += 16f
        canvas.drawText("Total Expense:  ${CurrencyUtils.formatAmount(totalExpenseMinor, currencySymbol)}", MARGIN, y, expensePaint.apply { textSize = 11f })
        y += 16f
        canvas.drawText("Closing Balance: ${CurrencyUtils.formatAmount(netMinor, currencySymbol)}", MARGIN, y, sectionPaint.apply { textSize = 11f })
        y += 24f

        // Reset sizes for table rows
        incomePaint.textSize = 9.5f
        expensePaint.textSize = 9.5f

        fun drawTableHeader(c: Canvas, topY: Float): Float {
            c.drawRect(MARGIN, topY, PAGE_WIDTH - MARGIN, topY + 20f, headerBgPaint)
            val textY = topY + 14f
            c.drawText("Date", MARGIN + 6f, textY, headerPaint)
            c.drawText("Category", MARGIN + 90f, textY, headerPaint)
            c.drawText("Mode", MARGIN + 185f, textY, headerPaint)
            c.drawText("Note", MARGIN + 240f, textY, headerPaint)
            c.drawText("Amount", PAGE_WIDTH - MARGIN - 75f, textY, headerPaint)
            return topY + 26f
        }

        y = drawTableHeader(canvas, y)

        if (transactions.isEmpty()) {
            y += 12f
            canvas.drawText("No transactions recorded for this period.", MARGIN + 6f, y, subtitlePaint)
        } else {
            for (item in transactions) {
                if (y > PAGE_HEIGHT - MARGIN - 40f) {
                    document.finishPage(page)
                    pageNumber++
                    page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
                    canvas = page.canvas
                    y = MARGIN
                    y = drawTableHeader(canvas, y)
                }

                val tx = item.transaction
                val isIncome = tx.type == "INCOME"
                val dateStr = DateUtils.formatDateOnly(tx.timestamp)
                val catStr = item.category.name.take(15)
                val modeStr = tx.paymentMode.take(8)
                val noteStr = (tx.note ?: "-").take(26)
                val sign = if (isIncome) "+" else "-"
                val amtStr = "$sign${CurrencyUtils.formatAmount(tx.amountMinor, currencySymbol)}"

                canvas.drawText(dateStr, MARGIN + 6f, y, rowTextPaint)
                canvas.drawText(catStr, MARGIN + 90f, y, rowTextPaint)
                canvas.drawText(modeStr, MARGIN + 185f, y, rowTextPaint)
                canvas.drawText(noteStr, MARGIN + 240f, y, rowTextPaint)
                canvas.drawText(amtStr, PAGE_WIDTH - MARGIN - 75f, y, if (isIncome) incomePaint else expensePaint)

                y += 6f
                canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, linePaint)
                y += 14f
            }
        }

        // Closing balance footer
        y += 10f
        if (y > PAGE_HEIGHT - MARGIN) {
            document.finishPage(page)
            pageNumber++
            page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
            canvas = page.canvas
            y = MARGIN + 16f
        }
        canvas.drawText(
            "Closing Balance (${DateUtils.formatMonthYear(month)}): ${CurrencyUtils.formatAmount(netMinor, currencySymbol)}",
            MARGIN,
            y,
            sectionPaint
        )

        document.finishPage(page)
        try {
            document.writeTo(outputStream)
        } finally {
            document.close()
        }
    }
}
