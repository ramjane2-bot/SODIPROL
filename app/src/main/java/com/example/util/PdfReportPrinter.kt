package com.example.util

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import com.example.data.Formatters
import com.example.data.LoadingSlip
import com.example.data.Product
import com.example.data.Sale
import com.example.data.Seller
import com.example.data.SupermarketDelivery
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

object PdfReportPrinter {

    // A4 in PostScript points (72 dpi): 595 x 842
    private const val PAGE_W = 595
    private const val PAGE_H = 842
    private const val MARGIN = 32f
    private const val CONTENT_W = PAGE_W - MARGIN * 2

    private val COLOR_PRIMARY = Color.parseColor("#0F4C5C")
    private val COLOR_AMBER = Color.parseColor("#D97706")
    private val COLOR_EMERALD = Color.parseColor("#059669")
    private val COLOR_RED = Color.parseColor("#C81E1E")
    private val COLOR_INK = Color.parseColor("#0F1E26")
    private val COLOR_MUTED = Color.parseColor("#4A606B")
    private val COLOR_ROW_ALT = Color.parseColor("#F4F6F8")
    private val COLOR_BORDER = Color.parseColor("#D1DAE0")
    private val COLOR_BG_SOFT = Color.parseColor("#E6F2F5")

    private fun nowStamp(): String =
        SimpleDateFormat("dd/MM/yyyy à HH:mm", Locale.FRANCE).format(Date())

    private fun trimText(text: String, maxChars: Int): String =
        if (text.length <= maxChars) text else text.take(maxChars - 1) + "…"

    private fun printPdf(context: Context, jobName: String, fileName: String, buildPages: (PdfDocument) -> Unit) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val adapter = object : PrintDocumentAdapter() {
            private var pdf: PdfDocument? = null

            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?,
            ) {
                pdf?.close()
                pdf = PdfDocument()
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                buildPages(pdf!!)
                val info = PrintDocumentInfo.Builder(fileName)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(pdf!!.pages.size.coerceAtLeast(1))
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback,
            ) {
                val doc = pdf
                if (doc == null) {
                    callback.onWriteFailed("Document vide")
                    return
                }
                try {
                    FileOutputStream(destination.fileDescriptor).use { out ->
                        doc.writeTo(out)
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.localizedMessage ?: "Erreur d'écriture PDF")
                }
            }

            override fun onFinish() {
                pdf?.close()
                pdf = null
            }
        }
        val attrs = PrintAttributes.Builder()
            .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
            .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
            .build()
        printManager.print(jobName, adapter, attrs)
    }

    private fun drawHeader(
        canvas: Canvas,
        title: String,
        subtitle: String,
        badge: String? = null,
        badgeColor: Int = COLOR_AMBER,
    ): Float {
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_PRIMARY }
        canvas.drawRect(0f, 0f, PAGE_W.toFloat(), 88f, bgPaint)

        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_AMBER }
        canvas.drawRect(0f, 84f, PAGE_W.toFloat(), 88f, accentPaint)

        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(210, 255, 255, 255)
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("DISTRIFLUX • GESTION DE DISTRIBUTION", MARGIN, 28f, brandPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(title, MARGIN, 52f, titlePaint)

        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(220, 255, 255, 255)
            textSize = 9.5f
        }
        canvas.drawText(subtitle, MARGIN, 70f, subPaint)

        if (!badge.isNullOrBlank()) {
            val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = badgeColor
            }
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 9.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            val bw = textPaint.measureText(badge) + 22f
            val rect = RectF(PAGE_W - MARGIN - bw, 36f, PAGE_W - MARGIN, 58f)
            canvas.drawRoundRect(rect, 11f, 11f, badgePaint)
            canvas.drawText(badge, rect.centerX(), rect.centerY() + 3.5f, textPaint)
        }
        return 108f
    }

    private fun drawFooter(canvas: Canvas, pageNum: Int) {
        val linePaint = Paint().apply {
            color = COLOR_BORDER
            strokeWidth = 0.8f
        }
        canvas.drawLine(MARGIN, PAGE_H - 36f, PAGE_W - MARGIN, PAGE_H - 36f, linePaint)
        val footPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_MUTED
            textSize = 8.5f
        }
        canvas.drawText("Généré par DistriFlux le ${nowStamp()}", MARGIN, PAGE_H - 22f, footPaint)
        footPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText("Page $pageNum", PAGE_W - MARGIN, PAGE_H - 22f, footPaint)
    }

    private fun drawSummaryBox(
        canvas: Canvas,
        x: Float,
        y: Float,
        w: Float,
        label: String,
        value: String,
        valueColor: Int = COLOR_INK,
    ) {
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_BG_SOFT }
        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_BORDER
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }
        val rect = RectF(x, y, x + w, y + 44f)
        canvas.drawRoundRect(rect, 6f, 6f, bg)
        canvas.drawRoundRect(rect, 6f, 6f, border)

        val lPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_MUTED
            textSize = 8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val vPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = valueColor
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(label, x + 10f, y + 16f, lPaint)
        canvas.drawText(trimText(value, 22), x + 10f, y + 34f, vPaint)
    }

    // --- 1. STOCK REPORT ---
    fun printStockReport(context: Context, products: List<Product>, currency: String) {
        val stamp = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
        printPdf(
            context = context,
            jobName = "DistriFlux - Rapport de Stock",
            fileName = "rapport_stock_$stamp.pdf",
        ) { doc ->
            val totalValue = products.sumOf { it.stockValue }
            val totalUnits = products.sumOf { it.stockQty }
            val lowCount = products.count { it.isLowStock }

            val colX = floatArrayOf(MARGIN, MARGIN + 62f, MARGIN + 205f, MARGIN + 280f, MARGIN + 335f, MARGIN + 402f, MARGIN + 468f, MARGIN + CONTENT_W)
            val headers = arrayOf("SKU", "Produit", "Catégorie", "Stock", "P. Achat", "P. Vente", "Valeur")

            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 8.5f; color = COLOR_INK }
            val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 8.5f; color = COLOR_INK; textAlign = Paint.Align.RIGHT }
            val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = 8.5f; color = Color.WHITE
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val barPaint = Paint().apply { color = COLOR_PRIMARY }
            val altPaint = Paint().apply { color = COLOR_ROW_ALT }
            val linePaint = Paint().apply { color = COLOR_BORDER; strokeWidth = 0.6f }

            fun drawTableHeader(canvas: Canvas, yStart: Float): Float {
                canvas.drawRect(MARGIN, yStart, PAGE_W - MARGIN, yStart + 22f, barPaint)
                for (i in headers.indices) {
                    val isNum = i >= 3
                    headerPaint.textAlign = if (isNum) Paint.Align.RIGHT else Paint.Align.LEFT
                    val tx = if (isNum) colX[i + 1] - 5f else colX[i] + 5f
                    canvas.drawText(headers[i], tx, yStart + 14.5f, headerPaint)
                }
                return yStart + 22f
            }

            var pageNum = 1
            var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNum).create())
            var canvas = page.canvas
            var y = drawHeader(canvas, "Rapport de Stock Entrepôt", "Édité le ${nowStamp()} • ${products.size} référence(s)", if (lowCount > 0) "$lowCount ALERTE(S)" else "OK", if (lowCount > 0) COLOR_RED else COLOR_EMERALD)

            val boxGap = 10f
            val boxW = (CONTENT_W - boxGap * 2) / 3f
            drawSummaryBox(canvas, MARGIN, y, boxW, "VALEUR DU STOCK (ACHAT)", Formatters.money(totalValue, currency), COLOR_PRIMARY)
            drawSummaryBox(canvas, MARGIN + boxW + boxGap, y, boxW, "UNITÉS EN STOCK", "$totalUnits unités", COLOR_INK)
            drawSummaryBox(canvas, MARGIN + (boxW + boxGap) * 2, y, boxW, "ALERTES STOCK BAS", "$lowCount réf.", if (lowCount > 0) COLOR_RED else COLOR_EMERALD)
            y += 60f

            y = drawTableHeader(canvas, y)
            products.forEachIndexed { idx, prod ->
                if (y > PAGE_H - 72f) {
                    drawFooter(canvas, pageNum)
                    doc.finishPage(page)
                    pageNum++
                    page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNum).create())
                    canvas = page.canvas
                    y = drawHeader(canvas, "Rapport de Stock (suite)", "Édité le ${nowStamp()}")
                    y = drawTableHeader(canvas, y)
                }
                if (idx % 2 == 1) {
                    canvas.drawRect(MARGIN, y, PAGE_W - MARGIN, y + 20f, altPaint)
                }
                textPaint.color = COLOR_MUTED
                canvas.drawText(trimText(prod.sku, 10), colX[0] + 5f, y + 13.5f, textPaint)
                textPaint.color = COLOR_INK
                canvas.drawText(trimText(prod.name, 26), colX[1] + 5f, y + 13.5f, textPaint)
                textPaint.color = COLOR_MUTED
                canvas.drawText(trimText(prod.category, 14), colX[2] + 5f, y + 13.5f, textPaint)

                numPaint.color = if (prod.isLowStock) COLOR_RED else COLOR_INK
                numPaint.typeface = if (prod.isLowStock) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                canvas.drawText("${prod.stockQty} ${trimText(prod.unit, 4)}", colX[4] - 5f, y + 13.5f, numPaint)

                numPaint.color = COLOR_INK
                numPaint.typeface = Typeface.DEFAULT
                canvas.drawText(Formatters.money(prod.purchasePrice, ""), colX[5] - 5f, y + 13.5f, numPaint)
                canvas.drawText(Formatters.money(prod.salePrice, ""), colX[6] - 5f, y + 13.5f, numPaint)
                numPaint.typeface = Typeface.DEFAULT_BOLD
                canvas.drawText(Formatters.money(prod.stockValue, ""), colX[7] - 5f, y + 13.5f, numPaint)
                numPaint.typeface = Typeface.DEFAULT

                canvas.drawLine(MARGIN, y + 20f, PAGE_W - MARGIN, y + 20f, linePaint)
                y += 20f
            }

            y += 10f
            if (y > PAGE_H - 72f) {
                drawFooter(canvas, pageNum)
                doc.finishPage(page)
                pageNum++
                page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNum).create())
                canvas = page.canvas
                y = drawHeader(canvas, "Rapport de Stock — Totaux", "Édité le ${nowStamp()}")
            }
            val totPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_PRIMARY
                textSize = 11f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.RIGHT
            }
            canvas.drawText("VALEUR TOTALE DU STOCK : ${Formatters.money(totalValue, currency)}", PAGE_W - MARGIN, y + 14f, totPaint)

            drawFooter(canvas, pageNum)
            doc.finishPage(page)
        }
    }

    // --- 2. SALES JOURNAL BY SELLER ---
    fun printSalesBySellerReport(
        context: Context,
        selectedSeller: Seller?,
        sellers: List<Seller>,
        sales: List<Sale>,
        loadingSlips: List<LoadingSlip>,
        currency: String,
    ) {
        val stamp = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
        val label = selectedSeller?.name ?: "Tous les vendeurs"
        printPdf(
            context = context,
            jobName = "DistriFlux - Journal de Ventes ($label)",
            fileName = "journal_ventes_$stamp.pdf",
        ) { doc ->
            val targetSellers = if (selectedSeller != null) listOf(selectedSeller) else sellers
            val filteredSales = if (selectedSeller != null) sales.filter { it.sellerId == selectedSeller.id } else sales
            val filteredSlips = loadingSlips.filter { it.isClosed && (selectedSeller == null || it.sellerId == selectedSeller.id) }

            val grandTotal = filteredSales.sumOf { it.totalAmount } + filteredSlips.sumOf { it.totalSoldValue }
            val grandCash = filteredSales.sumOf { it.cashAmount } + filteredSlips.sumOf { it.cashCollected }
            val grandCredit = filteredSales.sumOf { it.creditAmount } + filteredSlips.sumOf { it.creditSalesTotal }

            var pageNum = 1
            var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNum).create())
            var canvas = page.canvas
            var y = drawHeader(canvas, "Journal des Ventes par Vendeur", "Périmètre : $label • Édité le ${nowStamp()}")

            val boxGap = 10f
            val boxW = (CONTENT_W - boxGap * 2) / 3f
            drawSummaryBox(canvas, MARGIN, y, boxW, "CHIFFRE D'AFFAIRES", Formatters.money(grandTotal, currency), COLOR_PRIMARY)
            drawSummaryBox(canvas, MARGIN + boxW + boxGap, y, boxW, "ESPÈCES ENCAISSÉES", Formatters.money(grandCash, currency), COLOR_EMERALD)
            drawSummaryBox(canvas, MARGIN + (boxW + boxGap) * 2, y, boxW, "VENTES À CRÉDIT", Formatters.money(grandCredit, currency), COLOR_AMBER)
            y += 62f

            val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_PRIMARY
                textSize = 11.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_MUTED; textSize = 8.5f }
            val rowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_INK; textSize = 8.5f }
            val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_INK; textSize = 8.5f; textAlign = Paint.Align.RIGHT }
            val barPaint = Paint().apply { color = COLOR_BG_SOFT }
            val linePaint = Paint().apply { color = COLOR_BORDER; strokeWidth = 0.6f }
            val altPaint = Paint().apply { color = COLOR_ROW_ALT }

            fun newPageIfNeeded(minSpace: Float) {
                if (y + minSpace > PAGE_H - 48f) {
                    drawFooter(canvas, pageNum)
                    doc.finishPage(page)
                    pageNum++
                    page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNum).create())
                    canvas = page.canvas
                    y = drawHeader(canvas, "Journal des Ventes (suite)", "Périmètre : $label")
                }
            }

            if (targetSellers.isEmpty()) {
                canvas.drawText("Aucun vendeur enregistré.", MARGIN, y + 20f, rowPaint)
            } else {
                targetSellers.forEach { seller ->
                    val sSales = filteredSales.filter { it.sellerId == seller.id }
                    val sSlips = filteredSlips.filter { it.sellerId == seller.id }
                    val sTotal = sSales.sumOf { it.totalAmount } + sSlips.sumOf { it.totalSoldValue }
                    val sCash = sSales.sumOf { it.cashAmount } + sSlips.sumOf { it.cashCollected }
                    val sCredit = sSales.sumOf { it.creditAmount } + sSlips.sumOf { it.creditSalesTotal }

                    newPageIfNeeded(80f)
                    canvas.drawRect(MARGIN, y, PAGE_W - MARGIN, y + 28f, barPaint)
                    canvas.drawText(seller.name, MARGIN + 8f, y + 13f, sectionPaint)
                    canvas.drawText(
                        listOf(seller.vehicle, seller.routeZone).filter { it.isNotBlank() }.joinToString(" • ").ifBlank { "Vendeur" },
                        MARGIN + 8f,
                        y + 24f,
                        metaPaint,
                    )
                    numPaint.typeface = Typeface.DEFAULT_BOLD
                    numPaint.color = COLOR_PRIMARY
                    canvas.drawText("Total : ${Formatters.money(sTotal, currency)}", PAGE_W - MARGIN - 8f, y + 13f, numPaint)
                    numPaint.typeface = Typeface.DEFAULT
                    numPaint.color = COLOR_MUTED
                    canvas.drawText(
                        "Esp: ${Formatters.money(sCash, currency)}  |  Créd: ${Formatters.money(sCredit, currency)}",
                        PAGE_W - MARGIN - 8f,
                        y + 24f,
                        numPaint,
                    )
                    y += 32f

                    if (sSales.isEmpty() && sSlips.isEmpty()) {
                        canvas.drawText("Aucune opération enregistrée pour ce vendeur.", MARGIN + 8f, y + 12f, metaPaint)
                        y += 26f
                    } else {
                        // Combined entries
                        var idx = 0
                        sSales.forEach { sale ->
                            newPageIfNeeded(22f)
                            if (idx % 2 == 1) canvas.drawRect(MARGIN, y, PAGE_W - MARGIN, y + 19f, altPaint)
                            rowPaint.color = COLOR_MUTED
                            canvas.drawText(sale.dateStr, MARGIN + 6f, y + 13f, rowPaint)
                            rowPaint.color = COLOR_INK
                            canvas.drawText("VENTE • ${trimText(sale.reference, 14)}", MARGIN + 68f, y + 13f, rowPaint)
                            canvas.drawText(trimText(sale.clientName, 20), MARGIN + 195f, y + 13f, rowPaint)
                            numPaint.color = COLOR_EMERALD
                            canvas.drawText(Formatters.money(sale.cashAmount, ""), MARGIN + 385f, y + 13f, numPaint)
                            numPaint.color = if (sale.creditAmount > 0.01) COLOR_RED else COLOR_MUTED
                            canvas.drawText(Formatters.money(sale.creditAmount, ""), MARGIN + 455f, y + 13f, numPaint)
                            numPaint.color = COLOR_INK
                            numPaint.typeface = Typeface.DEFAULT_BOLD
                            canvas.drawText(Formatters.money(sale.totalAmount, ""), PAGE_W - MARGIN - 6f, y + 13f, numPaint)
                            numPaint.typeface = Typeface.DEFAULT
                            canvas.drawLine(MARGIN, y + 19f, PAGE_W - MARGIN, y + 19f, linePaint)
                            y += 19f
                            idx++
                        }
                        sSlips.forEach { slip ->
                            newPageIfNeeded(22f)
                            if (idx % 2 == 1) canvas.drawRect(MARGIN, y, PAGE_W - MARGIN, y + 19f, altPaint)
                            rowPaint.color = COLOR_MUTED
                            canvas.drawText(slip.dateStr, MARGIN + 6f, y + 13f, rowPaint)
                            rowPaint.color = COLOR_PRIMARY
                            canvas.drawText("TOURNÉE • ${trimText(slip.reference, 12)}", MARGIN + 68f, y + 13f, rowPaint)
                            rowPaint.color = COLOR_INK
                            canvas.drawText("${slip.totalSoldUnits} u. vendues", MARGIN + 195f, y + 13f, rowPaint)
                            numPaint.color = COLOR_EMERALD
                            canvas.drawText(Formatters.money(slip.cashCollected, ""), MARGIN + 385f, y + 13f, numPaint)
                            numPaint.color = if (slip.creditSalesTotal > 0.01) COLOR_RED else COLOR_MUTED
                            canvas.drawText(Formatters.money(slip.creditSalesTotal, ""), MARGIN + 455f, y + 13f, numPaint)
                            numPaint.color = COLOR_INK
                            numPaint.typeface = Typeface.DEFAULT_BOLD
                            canvas.drawText(Formatters.money(slip.totalSoldValue, ""), PAGE_W - MARGIN - 6f, y + 13f, numPaint)
                            numPaint.typeface = Typeface.DEFAULT
                            canvas.drawLine(MARGIN, y + 19f, PAGE_W - MARGIN, y + 19f, linePaint)
                            y += 19f
                            idx++
                        }
                        y += 14f
                    }
                }
            }

            drawFooter(canvas, pageNum)
            doc.finishPage(page)
        }
    }

    // --- 3. LOADING SLIP & RETURN AFTER ROUTE ---
    fun printLoadingSlip(context: Context, slip: LoadingSlip, currency: String) {
        val docTitle = if (slip.isClosed) {
            "Bon de Retour & Clôture Tournée"
        } else {
            "Bon de Chargement Journalier"
        }
        printPdf(
            context = context,
            jobName = "DistriFlux - ${slip.reference}",
            fileName = "${slip.reference}.pdf",
        ) { doc ->
            var pageNum = 1
            var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNum).create())
            var canvas = page.canvas
            var y = drawHeader(
                canvas = canvas,
                title = docTitle,
                subtitle = "Réf : ${slip.reference} • Date : ${slip.dateStr}",
                badge = if (slip.isClosed) "CLÔTURÉ" else "EN COURS",
                badgeColor = if (slip.isClosed) COLOR_EMERALD else COLOR_AMBER,
            )

            // Meta grid
            val boxW = (CONTENT_W - 10f) / 2f
            drawSummaryBox(canvas, MARGIN, y, boxW, "VENDEUR / LIVREUR", slip.sellerName, COLOR_PRIMARY)
            drawSummaryBox(
                canvas,
                MARGIN + boxW + 10f,
                y,
                boxW,
                "VÉHICULE & SECTEUR",
                listOf(slip.vehicle, slip.routeZone).filter { it.isNotBlank() }.joinToString(" • ").ifBlank { "—" },
                COLOR_INK,
            )
            y += 60f

            val barPaint = Paint().apply { color = COLOR_PRIMARY }
            val altPaint = Paint().apply { color = COLOR_ROW_ALT }
            val linePaint = Paint().apply { color = COLOR_BORDER; strokeWidth = 0.6f }
            val hPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE; textSize = 8.5f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val tPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_INK; textSize = 9f }
            val nPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_INK; textSize = 9f; textAlign = Paint.Align.RIGHT }

            fun drawSlipTableHeader(c: Canvas, yPos: Float): Float {
                c.drawRect(MARGIN, yPos, PAGE_W - MARGIN, yPos + 23f, barPaint)
                hPaint.textAlign = Paint.Align.LEFT
                c.drawText("Produit", MARGIN + 6f, yPos + 15f, hPaint)
                c.drawText("Unité", MARGIN + 195f, yPos + 15f, hPaint)
                hPaint.textAlign = Paint.Align.RIGHT
                c.drawText("P.U.", MARGIN + 280f, yPos + 15f, hPaint)
                c.drawText("Chargé", MARGIN + 332f, yPos + 15f, hPaint)
                if (slip.isClosed) {
                    c.drawText("Retour", MARGIN + 382f, yPos + 15f, hPaint)
                    c.drawText("Avarie", MARGIN + 430f, yPos + 15f, hPaint)
                    c.drawText("Vendu", MARGIN + 476f, yPos + 15f, hPaint)
                    c.drawText("Total", PAGE_W - MARGIN - 6f, yPos + 15f, hPaint)
                } else {
                    c.drawText("Retour", MARGIN + 410f, yPos + 15f, hPaint)
                    c.drawText("Valeur", PAGE_W - MARGIN - 6f, yPos + 15f, hPaint)
                }
                return yPos + 23f
            }

            y = drawSlipTableHeader(canvas, y)
            slip.items.forEachIndexed { idx, line ->
                if (y > PAGE_H - 130f) {
                    drawFooter(canvas, pageNum)
                    doc.finishPage(page)
                    pageNum++
                    page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNum).create())
                    canvas = page.canvas
                    y = drawHeader(canvas, "$docTitle (suite)", "Réf : ${slip.reference}")
                    y = drawSlipTableHeader(canvas, y)
                }
                if (idx % 2 == 1) canvas.drawRect(MARGIN, y, PAGE_W - MARGIN, y + 21f, altPaint)
                tPaint.color = COLOR_INK
                canvas.drawText(trimText(line.productName, 30), MARGIN + 6f, y + 14f, tPaint)
                tPaint.color = COLOR_MUTED
                canvas.drawText(trimText(line.unit, 8), MARGIN + 195f, y + 14f, tPaint)
                nPaint.color = COLOR_INK
                nPaint.typeface = Typeface.DEFAULT
                canvas.drawText(Formatters.money(line.unitPrice, ""), MARGIN + 280f, y + 14f, nPaint)
                nPaint.typeface = Typeface.DEFAULT_BOLD
                canvas.drawText(line.loadedQty.toString(), MARGIN + 332f, y + 14f, nPaint)
                if (slip.isClosed) {
                    nPaint.typeface = Typeface.DEFAULT
                    nPaint.color = COLOR_EMERALD
                    canvas.drawText(line.returnedQty.toString(), MARGIN + 382f, y + 14f, nPaint)
                    nPaint.color = if (line.damagedQty > 0) COLOR_RED else COLOR_MUTED
                    canvas.drawText(line.damagedQty.toString(), MARGIN + 430f, y + 14f, nPaint)
                    nPaint.color = COLOR_PRIMARY
                    nPaint.typeface = Typeface.DEFAULT_BOLD
                    canvas.drawText(line.soldQty.toString(), MARGIN + 476f, y + 14f, nPaint)
                    nPaint.color = COLOR_INK
                    canvas.drawText(Formatters.money(line.soldQty * line.unitPrice, ""), PAGE_W - MARGIN - 6f, y + 14f, nPaint)
                } else {
                    nPaint.color = COLOR_MUTED
                    nPaint.typeface = Typeface.DEFAULT
                    canvas.drawText("______", MARGIN + 410f, y + 14f, nPaint)
                    nPaint.color = COLOR_INK
                    nPaint.typeface = Typeface.DEFAULT_BOLD
                    canvas.drawText(Formatters.money(line.loadedQty * line.unitPrice, ""), PAGE_W - MARGIN - 6f, y + 14f, nPaint)
                }
                canvas.drawLine(MARGIN, y + 21f, PAGE_W - MARGIN, y + 21f, linePaint)
                y += 21f
            }

            y += 18f
            val sumRect = RectF(PAGE_W - MARGIN - 250f, y, PAGE_W - MARGIN, y + if (slip.isClosed) 108f else 48f)
            canvas.drawRoundRect(sumRect, 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_BG_SOFT })
            canvas.drawRoundRect(
                sumRect,
                8f,
                8f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = COLOR_BORDER
                    style = Paint.Style.STROKE
                    strokeWidth = 0.8f
                },
            )
            var sy = y + 20f
            fun drawSumLine(lbl: String, valStr: String, col: Int = COLOR_INK, bold: Boolean = false) {
                tPaint.color = COLOR_MUTED
                tPaint.typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                canvas.drawText(lbl, sumRect.left + 12f, sy, tPaint)
                nPaint.color = col
                nPaint.typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                canvas.drawText(valStr, sumRect.right - 12f, sy, nPaint)
                sy += 19f
            }
            drawSumLine("Valeur chargée", Formatters.money(slip.totalLoadedValue, currency), COLOR_PRIMARY, bold = !slip.isClosed)
            if (slip.isClosed) {
                drawSumLine("Vendu net", Formatters.money(slip.totalSoldValue, currency), COLOR_PRIMARY, bold = true)
                drawSumLine("Espèces encaissées", Formatters.money(slip.cashCollected, currency), COLOR_EMERALD)
                drawSumLine("Ventes à crédit", Formatters.money(slip.creditSalesTotal, currency), COLOR_AMBER)
                val vCol = when {
                    abs(slip.varianceAmount) < 0.01 -> COLOR_EMERALD
                    slip.varianceAmount < 0 -> COLOR_RED
                    else -> COLOR_PRIMARY
                }
                val vTxt = if (abs(slip.varianceAmount) < 0.01) "0 (Équilibré)" else Formatters.money(slip.varianceAmount, currency)
                drawSumLine("Écart de caisse", vTxt, vCol, bold = true)
            }

            if (slip.returnNotes.isNotBlank()) {
                val notePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_MUTED; textSize = 9f }
                canvas.drawText("Observations :", MARGIN, y + 16f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = COLOR_INK; textSize = 9.5f; typeface = Typeface.DEFAULT_BOLD
                })
                canvas.drawText(trimText(slip.returnNotes, 46), MARGIN, y + 32f, notePaint)
            }

            // Signature boxes
            val sigY = (y + if (slip.isClosed) 140f else 85f).coerceAtMost(PAGE_H - 120f)
            val sigW = (CONTENT_W - 24f) / 2f
            val sigPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_BORDER
                style = Paint.Style.STROKE
                strokeWidth = 0.8f
            }
            val sigLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_MUTED
                textSize = 9f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val leftSig = RectF(MARGIN, sigY, MARGIN + sigW, sigY + 68f)
            val rightSig = RectF(MARGIN + sigW + 24f, sigY, PAGE_W - MARGIN, sigY + 68f)
            canvas.drawRoundRect(leftSig, 6f, 6f, sigPaint)
            canvas.drawRoundRect(rightSig, 6f, 6f, sigPaint)
            canvas.drawText("Signature Magasinier / Dépôt", leftSig.left + 10f, leftSig.top + 16f, sigLabel)
            canvas.drawText("Signature Vendeur (${trimText(slip.sellerName, 18)})", rightSig.left + 10f, rightSig.top + 16f, sigLabel)

            drawFooter(canvas, pageNum)
            doc.finishPage(page)
        }
    }

    // --- 4. SUPERMARKET DELIVERY (SANS VALEUR) & SUPPLIER EQUIVALENT RECOVERY ---
    fun printSupermarketDelivery(context: Context, delivery: SupermarketDelivery) {
        val (docTitle, badgeLabel, badgeColor) = when (delivery.status) {
            "RECUPERE" -> Triple("Bon GMS & Compensation Clôturée", "RÉCUPÉRÉ", COLOR_EMERALD)
            "PARTIEL" -> Triple("Bon GMS — Récupération Partielle", "PARTIEL", COLOR_PRIMARY)
            else -> Triple("Bon de Livraison Grande Surface", "SANS VALEUR", COLOR_AMBER)
        }
        printPdf(
            context = context,
            jobName = "DistriFlux - ${delivery.reference}",
            fileName = "${delivery.reference}.pdf",
        ) { doc ->
            var pageNum = 1
            var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNum).create())
            var canvas = page.canvas
            var y = drawHeader(
                canvas = canvas,
                title = docTitle,
                subtitle = "Réf : ${delivery.reference} • Date : ${delivery.dateStr}",
                badge = badgeLabel,
                badgeColor = badgeColor,
            )

            val boxW = (CONTENT_W - 10f) / 2f
            drawSummaryBox(canvas, MARGIN, y, boxW, "GRANDE SURFACE LIVRÉE", delivery.storeName, COLOR_PRIMARY)
            drawSummaryBox(canvas, MARGIN + boxW + 10f, y, boxW, "FOURNISSEUR (COMPENSATION)", delivery.supplierName, COLOR_AMBER)
            y += 58f

            // Clear no-value notice
            val noticeRect = RectF(MARGIN, y, PAGE_W - MARGIN, y + 26f)
            canvas.drawRoundRect(noticeRect, 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FEF3C7") })
            val noticePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#92400E")
                textSize = 9f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            canvas.drawText(
                "LIVRAISON SANS VALEUR FINANCIÈRE — À RÉCUPÉRER EN MARCHANDISE ÉQUIVALENTE CHEZ LE FOURNISSEUR",
                MARGIN + 10f,
                y + 16.5f,
                noticePaint,
            )
            y += 38f

            val barPaint = Paint().apply { color = COLOR_PRIMARY }
            val altPaint = Paint().apply { color = COLOR_ROW_ALT }
            val linePaint = Paint().apply { color = COLOR_BORDER; strokeWidth = 0.6f }
            val hPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE; textSize = 8.5f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val tPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_INK; textSize = 9f }
            val nPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_INK; textSize = 9f; textAlign = Paint.Align.RIGHT }

            fun drawGmsHeader(c: Canvas, yPos: Float): Float {
                c.drawRect(MARGIN, yPos, PAGE_W - MARGIN, yPos + 23f, barPaint)
                hPaint.textAlign = Paint.Align.LEFT
                c.drawText("Produit", MARGIN + 6f, yPos + 15f, hPaint)
                c.drawText("Unité", MARGIN + 260f, yPos + 15f, hPaint)
                hPaint.textAlign = Paint.Align.RIGHT
                c.drawText("Livré", MARGIN + 365f, yPos + 15f, hPaint)
                c.drawText("Récupéré", MARGIN + 445f, yPos + 15f, hPaint)
                c.drawText("Restant dû", PAGE_W - MARGIN - 6f, yPos + 15f, hPaint)
                return yPos + 23f
            }

            y = drawGmsHeader(canvas, y)
            delivery.items.forEachIndexed { idx, line ->
                if (y > PAGE_H - 130f) {
                    drawFooter(canvas, pageNum)
                    doc.finishPage(page)
                    pageNum++
                    page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNum).create())
                    canvas = page.canvas
                    y = drawHeader(canvas, "$docTitle (suite)", "Réf : ${delivery.reference}")
                    y = drawGmsHeader(canvas, y)
                }
                if (idx % 2 == 1) canvas.drawRect(MARGIN, y, PAGE_W - MARGIN, y + 21f, altPaint)
                tPaint.color = COLOR_INK
                canvas.drawText(trimText(line.productName, 38), MARGIN + 6f, y + 14f, tPaint)
                tPaint.color = COLOR_MUTED
                canvas.drawText(trimText(line.unit, 10), MARGIN + 260f, y + 14f, tPaint)
                nPaint.color = COLOR_INK
                nPaint.typeface = Typeface.DEFAULT_BOLD
                canvas.drawText(line.deliveredQty.toString(), MARGIN + 365f, y + 14f, nPaint)
                nPaint.color = COLOR_EMERALD
                canvas.drawText(line.recoveredQty.toString(), MARGIN + 445f, y + 14f, nPaint)
                nPaint.color = if (line.remainingQty > 0L) COLOR_AMBER else COLOR_EMERALD
                canvas.drawText(line.remainingQty.toString(), PAGE_W - MARGIN - 6f, y + 14f, nPaint)
                nPaint.typeface = Typeface.DEFAULT
                canvas.drawLine(MARGIN, y + 21f, PAGE_W - MARGIN, y + 21f, linePaint)
                y += 21f
            }

            y += 16f
            val sumRect = RectF(PAGE_W - MARGIN - 250f, y, PAGE_W - MARGIN, y + 66f)
            canvas.drawRoundRect(sumRect, 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_BG_SOFT })
            canvas.drawRoundRect(
                sumRect,
                8f,
                8f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = COLOR_BORDER
                    style = Paint.Style.STROKE
                    strokeWidth = 0.8f
                },
            )
            var sy = y + 20f
            fun drawLine(lbl: String, valStr: String, col: Int) {
                tPaint.color = COLOR_MUTED
                tPaint.typeface = Typeface.DEFAULT
                canvas.drawText(lbl, sumRect.left + 12f, sy, tPaint)
                nPaint.color = col
                nPaint.typeface = Typeface.DEFAULT_BOLD
                canvas.drawText(valStr, sumRect.right - 12f, sy, nPaint)
                sy += 19f
            }
            drawLine("Total livré", "${delivery.totalDeliveredUnits} unités", COLOR_PRIMARY)
            drawLine("Total récupéré", "${delivery.totalRecoveredUnits} unités", COLOR_EMERALD)
            drawLine("Reste à récupérer", "${delivery.totalRemainingUnits} unités", if (delivery.totalRemainingUnits > 0L) COLOR_AMBER else COLOR_EMERALD)

            var noteY = y + 14f
            if (delivery.deliveryNotes.isNotBlank()) {
                canvas.drawText("Note livraison : ${trimText(delivery.deliveryNotes, 40)}", MARGIN, noteY, tPaint)
                noteY += 16f
            }
            if (delivery.recoveryNotes.isNotBlank()) {
                canvas.drawText("Note récup. : ${trimText(delivery.recoveryNotes, 42)}", MARGIN, noteY, tPaint)
            }

            val sigY = (y + 100f).coerceAtMost(PAGE_H - 120f)
            val sigW = (CONTENT_W - 24f) / 3f
            val sigPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_BORDER
                style = Paint.Style.STROKE
                strokeWidth = 0.8f
            }
            val sigLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_MUTED
                textSize = 8.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            listOf("Signature Magasinier", "Cachet Grande Surface", "Visa Fournisseur").forEachIndexed { i, title ->
                val sx = MARGIN + i * (sigW + 12f)
                val rect = RectF(sx, sigY, sx + sigW, sigY + 68f)
                canvas.drawRoundRect(rect, 6f, 6f, sigPaint)
                canvas.drawText(title, rect.left + 8f, rect.top + 16f, sigLabel)
            }

            drawFooter(canvas, pageNum)
            doc.finishPage(page)
        }
    }
}
