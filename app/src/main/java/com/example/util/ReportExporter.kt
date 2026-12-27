package com.example.util

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import com.example.domain.engine.TradingPerformanceMetrics
import com.example.domain.model.TradeRecordDomain
import com.example.ui.components.formatMoney
import com.example.ui.components.formatNum
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ReportExporter {

    private fun csvEscape(value: String): String {
        val cleaned = value.replace("\"", "\"\"")
        return "\"$cleaned\""
    }

    suspend fun exportTradesCsv(
        context: Context,
        uri: Uri,
        trades: List<TradeRecordDomain>,
        metrics: TradingPerformanceMetrics,
        currency: String,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val dateFmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
            val sb = StringBuilder()
            sb.appendLine("RISKX Trading Journal Report")
            sb.appendLine("Total Trades,${metrics.totalTrades},Win Rate,${formatNum(metrics.winRatePercent, 1)}%,Profit Factor,${formatNum(metrics.profitFactor, 2)},Net P/L,${formatNum(metrics.totalNetPl, 2)} $currency")
            sb.appendLine()
            sb.appendLine("Date,Symbol,Direction,Lots,Entry,StopLoss,TakeProfit,Exit,Risk%,RiskAmount,NetPL,RR,Session,Strategy,Notes,DemoData")
            trades.forEach { t ->
                val dt = if (t.openedAtMillis > 0L) dateFmt.format(Date(t.openedAtMillis)) else ""
                sb.appendLine(
                    listOf(
                        csvEscape(dt),
                        csvEscape(t.symbol),
                        csvEscape(t.direction.name),
                        t.lotSize.toString(),
                        t.entryPrice.toString(),
                        t.stopLoss.toString(),
                        t.takeProfit.toString(),
                        t.exitPrice.toString(),
                        t.riskPercent.toString(),
                        t.riskAmount.toString(),
                        t.profitLoss.toString(),
                        t.rrRatio.toString(),
                        csvEscape(t.sessionName),
                        csvEscape(t.strategy),
                        csvEscape(t.notes),
                        t.demoData.toString(),
                    ).joinToString(",")
                )
            }
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(sb.toString().toByteArray(Charsets.UTF_8))
            } ?: error("Unable to open output stream for CSV export.")
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun exportTradesPdf(
        context: Context,
        uri: Uri,
        trades: List<TradeRecordDomain>,
        metrics: TradingPerformanceMetrics,
        currency: String,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val pdf = PdfDocument()
        try {
            val pageWidth = 595
            val pageHeight = 842
            val titlePaint = Paint().apply {
                color = Color.rgb(16, 23, 37)
                textSize = 20f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val subPaint = Paint().apply {
                color = Color.rgb(22, 119, 255)
                textSize = 11f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val bodyPaint = Paint().apply {
                color = Color.rgb(30, 40, 55)
                textSize = 10f
            }
            val mutedPaint = Paint().apply {
                color = Color.rgb(100, 115, 135)
                textSize = 9f
            }

            var pageNumber = 1
            var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
            var canvas = page.canvas
            var y = 48f

            canvas.drawText("RISKX — INSTITUTIONAL PERFORMANCE REPORT", 40f, y, titlePaint)
            y += 18f
            val generatedAt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
            canvas.drawText("Generated $generatedAt  •  Currency: $currency", 40f, y, mutedPaint)
            y += 24f

            canvas.drawText("SUMMARY METRICS", 40f, y, subPaint)
            y += 16f
            canvas.drawText(
                "Trades: ${metrics.totalTrades} (${metrics.winningTrades}W / ${metrics.losingTrades}L)  |  Win Rate: ${formatNum(metrics.winRatePercent, 1)}%  |  Profit Factor: ${formatNum(metrics.profitFactor, 2)}",
                40f, y, bodyPaint,
            )
            y += 15f
            canvas.drawText(
                "Total Net P/L: ${formatMoney(metrics.totalNetPl, currency)}  |  Avg R:R: 1:${formatNum(metrics.averageRR, 2)}  |  Max DD: ${formatMoney(metrics.maxDrawdownAmount, currency)} (${formatNum(metrics.maxDrawdownPercent, 1)}%)",
                40f, y, bodyPaint,
            )
            y += 26f
            canvas.drawText("RECORDED TRADES", 40f, y, subPaint)
            y += 16f
            canvas.drawText("Date                 Symbol     Side   Lots    Entry       Exit        Net P/L       R:R", 40f, y, mutedPaint)
            y += 12f

            val dateFmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
            trades.forEach { t ->
                if (y > pageHeight - 50f) {
                    pdf.finishPage(page)
                    pageNumber++
                    page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                    canvas = page.canvas
                    y = 48f
                }
                val dt = if (t.openedAtMillis > 0L) dateFmt.format(Date(t.openedAtMillis)) else "N/A"
                val line = "%-17s %-10s %-5s %-7s %-11s %-11s %-13s %.2f".format(
                    dt.take(16),
                    t.symbol.take(9),
                    t.direction.name,
                    formatNum(t.lotSize, 2),
                    formatNum(t.entryPrice, 4),
                    formatNum(t.exitPrice, 4),
                    formatMoney(t.profitLoss, currency),
                    t.rrRatio,
                )
                canvas.drawText(line, 40f, y, bodyPaint)
                y += 14f
            }

            pdf.finishPage(page)
            context.contentResolver.openOutputStream(uri)?.use { out ->
                pdf.writeTo(out)
            } ?: error("Unable to open output stream for PDF export.")
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            pdf.close()
        }
    }
}
