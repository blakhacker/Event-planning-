package com.example.export

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.data.local.BillingOrderWithLines
import com.example.data.local.ChecklistItemEntity
import com.example.data.local.DimensionAnnotationEntity
import com.example.data.local.LedgerEntryWithRunningBalance
import com.example.data.local.ProjectEntity
import com.example.data.local.StructuralComponentEntity
import com.example.data.local.WorkerAccountSummary
import com.example.data.local.lineTotal
import com.example.model.BillingUnit
import com.example.model.ComponentCategory
import com.example.model.CurrencyFormatter
import com.example.model.LedgerCategory
import com.example.model.LedgerEntryType
import com.example.model.MaterialSummaryRow
import com.example.model.MeasurementUnit
import com.example.model.OverallFinanceOverview
import com.example.model.PaymentMode
import com.example.model.StockOptimizationSummary
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.hypot
import kotlin.math.min

data class GeneratedExportResult(
    val file: File,
    val mimeType: String,
    val displayName: String
)

object ReportExportGenerator {

    private const val SAFETY_DISCLAIMER =
        "STRUCTURAL ENGINEERING NOTICE: EventStruct is a geometric layout & material-quantity studio—not a load-bearing structural certification tool. Physical rigging, wind loads, bracing, and ballast must be verified by a qualified structural engineer prior to installation."

    private fun ensureExportDir(context: Context): File {
        return File(context.cacheDir, "exports").apply { mkdirs() }
    }

    private fun sanitizeFileName(raw: String): String {
        return raw.replace(Regex("[^A-Za-z0-9_-]"), "_").take(36).ifEmpty { "EventStruct" }
    }

    fun shareGeneratedExport(context: Context, result: GeneratedExportResult) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            result.file
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = result.mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, result.displayName)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, result.displayName).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    /**
     * 1. Printable 2D Structural Drawing PDF (Landscape A4 Architectural Sheet: 842 x 595 pt)
     */
    fun generate2DStructuralDrawingPdf(
        context: Context,
        project: ProjectEntity,
        components: List<StructuralComponentEntity>,
        dimensions: List<DimensionAnnotationEntity>,
        unit: MeasurementUnit,
        unitSymbol: String
    ): GeneratedExportResult {
        val fileName = "${sanitizeFileName(project.eventName)}_2D_Drawing_v${project.version}.pdf"
        val outFile = File(ensureExportDir(context), fileName)
        writePagesToPdfFile(
            outFile = outFile,
            pageW = 842,
            pageH = 595,
            pageRenderers = listOf { canvas ->
                drawArchitectural2DSheet(
                    canvas = canvas,
                    sheetW = 842f,
                    sheetH = 595f,
                    project = project,
                    components = components,
                    dimensions = dimensions,
                    unit = unit,
                    unitSymbol = unitSymbol
                )
            }
        )
        return GeneratedExportResult(outFile, "application/pdf", fileName)
    }

    /**
     * 2. High-Resolution 2D Drawing Image (PNG: 2200 x 1554 px)
     */
    fun generateHighRes2DImagePng(
        context: Context,
        project: ProjectEntity,
        components: List<StructuralComponentEntity>,
        dimensions: List<DimensionAnnotationEntity>,
        unit: MeasurementUnit,
        unitSymbol: String
    ): GeneratedExportResult {
        val w = 2200
        val h = 1554
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val scale = w / 842f
        canvas.save()
        canvas.scale(scale, scale)
        drawArchitectural2DSheet(
            canvas = canvas,
            sheetW = 842f,
            sheetH = 595f,
            project = project,
            components = components,
            dimensions = dimensions,
            unit = unit,
            unitSymbol = unitSymbol
        )
        canvas.restore()

        val fileName = "${sanitizeFileName(project.eventName)}_Plan_v${project.version}.png"
        val outFile = File(ensureExportDir(context), fileName)
        FileOutputStream(outFile).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
        return GeneratedExportResult(outFile, "image/png", fileName)
    }

    private fun drawArchitectural2DSheet(
        canvas: Canvas,
        sheetW: Float,
        sheetH: Float,
        project: ProjectEntity,
        components: List<StructuralComponentEntity>,
        dimensions: List<DimensionAnnotationEntity>,
        unit: MeasurementUnit,
        unitSymbol: String
    ) {
        canvas.drawColor(Color.WHITE)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(17, 17, 19)
            style = Paint.Style.STROKE
            strokeWidth = 1.6f
        }
        val thinPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(170, 170, 178)
            style = Paint.Style.STROKE
            strokeWidth = 0.6f
        }
        val textBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(17, 17, 19)
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textSize = 10f
        }
        val textReg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(55, 55, 62)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textSize = 8.5f
        }

        // Outer architectural sheet border
        canvas.drawRect(18f, 18f, sheetW - 18f, sheetH - 18f, borderPaint)
        canvas.drawRect(22f, 22f, sheetW - 22f, sheetH - 22f, thinPaint)

        // Right-hand Architectural Title Block & Legend Panel
        val panelX = sheetW - 215f
        canvas.drawLine(panelX, 22f, panelX, sheetH - 22f, borderPaint)

        var ty = 42f
        textBold.textSize = 13f
        canvas.drawText("EVENTSTRUCT", panelX + 12f, ty, textBold)
        ty += 14f
        textReg.textSize = 7.5f
        canvas.drawText("ARCHITECTURAL CAD & 3D STUDIO", panelX + 12f, ty, textReg)
        ty += 12f
        canvas.drawLine(panelX, ty, sheetW - 22f, ty, thinPaint)

        fun drawMetaRow(label: String, value: String) {
            ty += 14f
            textBold.textSize = 7.5f
            canvas.drawText(label, panelX + 12f, ty, textBold)
            ty += 11f
            textReg.textSize = 8.5f
            canvas.drawText(value.take(28), panelX + 12f, ty, textReg)
        }

        val dateStr = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
        drawMetaRow("PROJECT", project.eventName)
        drawMetaRow("CLIENT", project.clientName)
        drawMetaRow("VENUE", "${project.venueName} (${if (project.isOutdoor) "Outdoor" else "Indoor"})")
        drawMetaRow(
            "VENUE DIMENSIONS",
            "${unit.formatMm(project.venueLengthMm)} x ${unit.formatMm(project.venueWidthMm)} x ${unit.formatMm(project.availableHeightMm)} $unitSymbol"
        )
        drawMetaRow("COMPONENTS PLACED", "${components.size} Objects  |  Rev v${project.version}")
        drawMetaRow("REVIEW STATUS", project.reviewStatusKey)
        drawMetaRow("GENERATED", dateStr)

        ty += 14f
        canvas.drawLine(panelX, ty, sheetW - 22f, ty, thinPaint)
        ty += 15f
        textBold.textSize = 8.5f
        canvas.drawText("DRAWING LEGEND", panelX + 12f, ty, textBold)
        val legendItems = listOf(
            "■ Square Box Truss (Warren Web)",
            "☒ Vertical Support Pillar / Tower",
            "◯ Circular Truss / Chandelier",
            "□ Stage Deck / Backdrop / AV",
            "--- Pinned Dimension Annotation"
        )
        textReg.textSize = 7.5f
        for (li in legendItems) {
            ty += 13f
            canvas.drawText(li, panelX + 12f, ty, textReg)
        }

        // Drawing Viewport Area
        val drawLeft = 44f
        val drawTop = 44f
        val drawRight = panelX - 22f
        val drawBottom = sheetH - 58f
        val availW = drawRight - drawLeft
        val availH = drawBottom - drawTop

        val safeVenueL = project.venueLengthMm.coerceAtLeast(1000.0)
        val safeVenueW = project.venueWidthMm.coerceAtLeast(1000.0)
        val scale = min((availW / safeVenueL).toFloat(), (availH / safeVenueW).toFloat())
        val vW = (safeVenueL * scale).toFloat()
        val vH = (safeVenueW * scale).toFloat()
        val ox = drawLeft + (availW - vW) / 2f
        val oy = drawTop + (availH - vH) / 2f

        // Technical grid
        val gridStep = (project.gridSpacingMm.coerceAtLeast(762.0) * scale).toFloat()
        if (gridStep >= 10f) {
            val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(232, 232, 236)
                strokeWidth = 0.6f
            }
            var gx = ox + gridStep
            while (gx < ox + vW) {
                canvas.drawLine(gx, oy, gx, oy + vH, gridPaint)
                gx += gridStep
            }
            var gy = oy + gridStep
            while (gy < oy + vH) {
                canvas.drawLine(ox, gy, ox + vW, gy, gridPaint)
                gy += gridStep
            }
        }

        // Venue boundary & overall dimensions
        canvas.drawRect(ox, oy, ox + vW, oy + vH, borderPaint)
        textBold.textSize = 9f
        canvas.drawText(
            "L: ${unit.formatMm(project.venueLengthMm)} $unitSymbol",
            ox + vW / 2f - 30f,
            oy - 7f,
            textBold
        )
        canvas.save()
        canvas.rotate(-90f, ox - 8f, oy + vH / 2f)
        canvas.drawText(
            "W: ${unit.formatMm(project.venueWidthMm)} $unitSymbol",
            ox - 40f,
            oy + vH / 2f,
            textBold
        )
        canvas.restore()

        // Render components
        val compFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(26, 17, 17, 19)
            style = Paint.Style.FILL
        }
        val compStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(17, 17, 19)
            style = Paint.Style.STROKE
            strokeWidth = 1.2f
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(17, 17, 19)
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textSize = 6.5f
        }

        for (comp in components) {
            val cx = ox + (comp.xMm * scale).toFloat()
            val cy = oy + (comp.yMm * scale).toFloat()
            val cw = (comp.lengthMm * scale).toFloat().coerceAtLeast(4f)
            val ch = (comp.widthMm * scale).toFloat().coerceAtLeast(4f)
            val cat = ComponentCategory.fromKey(comp.category)

            canvas.save()
            canvas.rotate(comp.rotationDeg.toFloat(), cx, cy)
            if (cat == ComponentCategory.CIRCULAR_TRUSS || cat == ComponentCategory.CHANDELIER) {
                val r = cw / 2f
                canvas.drawCircle(cx, cy, r, compFill)
                canvas.drawCircle(cx, cy, r, compStroke)
                if (cat == ComponentCategory.CIRCULAR_TRUSS && r > 6f) {
                    canvas.drawCircle(cx, cy, (r - ch).coerceAtLeast(r * 0.65f), compStroke)
                }
            } else {
                val rect = RectF(cx - cw / 2f, cy - ch / 2f, cx + cw / 2f, cy + ch / 2f)
                canvas.drawRect(rect, compFill)
                canvas.drawRect(rect, compStroke)

                if (cat == ComponentCategory.SQUARE_BOX_TRUSS ||
                    cat == ComponentCategory.BEAM ||
                    cat == ComponentCategory.ROOF_FRAME
                ) {
                    val bays = (cw / ch.coerceAtLeast(6f)).toInt().coerceIn(2, 40)
                    val step = cw / bays
                    for (i in 0 until bays) {
                        val x0 = rect.left + i * step
                        val x1 = x0 + step
                        val y0 = if (i % 2 == 0) rect.top else rect.bottom
                        val y1 = if (i % 2 == 0) rect.bottom else rect.top
                        canvas.drawLine(x0, y0, x1, y1, compStroke)
                    }
                } else if (cat == ComponentCategory.PILLAR || cat == ComponentCategory.CORNER_JUNCTION) {
                    canvas.drawLine(rect.left, rect.top, rect.right, rect.bottom, compStroke)
                    canvas.drawLine(rect.left, rect.bottom, rect.right, rect.top, compStroke)
                }
            }
            if (cw >= 26f) {
                val shortDim = "${unit.formatMm(comp.lengthMm)}$unitSymbol"
                canvas.drawText(shortDim, cx - 12f, cy - ch / 2f - 2.5f, labelPaint)
            }
            canvas.restore()
        }

        // Pinned dimension lines
        val dimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(35, 35, 40)
            style = Paint.Style.STROKE
            strokeWidth = 1.0f
            pathEffect = DashPathEffect(floatArrayOf(5f, 3f), 0f)
        }
        for (d in dimensions) {
            val sx = ox + (d.startXMm * scale).toFloat()
            val sy = oy + (d.startYMm * scale).toFloat()
            val ex = ox + (d.endXMm * scale).toFloat()
            val ey = oy + (d.endYMm * scale).toFloat()
            canvas.drawLine(sx, sy, ex, ey, dimPaint)
            val distMm = hypot(d.endXMm - d.startXMm, d.endYMm - d.startYMm)
            canvas.drawText(
                "${unit.formatMm(distMm)} $unitSymbol",
                (sx + ex) / 2f - 14f,
                (sy + ey) / 2f - 4f,
                labelPaint
            )
        }

        // Bottom Safety Disclaimer Bar
        canvas.drawLine(22f, sheetH - 40f, panelX, sheetH - 40f, thinPaint)
        textReg.textSize = 6.6f
        canvas.drawText(SAFETY_DISCLAIMER.take(125), 28f, sheetH - 29f, textReg)
        if (SAFETY_DISCLAIMER.length > 125) {
            canvas.drawText(SAFETY_DISCLAIMER.substring(125), 28f, sheetH - 20f, textReg)
        }
    }

    /**
     * 3. Material Quantity Report PDF (Portrait A4: 595 x 842 pt)
     */
    fun generateMaterialQuantityReportPdf(
        context: Context,
        project: ProjectEntity,
        summaryRows: List<MaterialSummaryRow>,
        stockOptimization: StockOptimizationSummary,
        unit: MeasurementUnit,
        unitSymbol: String
    ): GeneratedExportResult {
        val lines = mutableListOf<Pair<String, Boolean>>()
        lines += "PROJECT: ${project.eventName}  |  CLIENT: ${project.clientName}" to true
        lines += "VENUE: ${project.venueName} (${unit.formatMm(project.venueLengthMm)} x ${unit.formatMm(project.venueWidthMm)} x ${unit.formatMm(project.availableHeightMm)} $unitSymbol)" to false
        lines += "REVIEW STATUS: ${project.reviewStatusKey}  |  STOCK ALLOCATED: ${if (project.isStockAllocated) "YES" else "NO"}" to false
        lines += "" to false

        val structural = summaryRows.filter { it.category.isStructural }
        val decorative = summaryRows.filter { !it.category.isStructural }

        lines += "A. STRUCTURAL MATERIALS (TRUSSES, PILLARS, ROOFS, STAGE)" to true
        if (structural.isEmpty()) {
            lines += "   No structural components placed." to false
        } else {
            for (r in structural) {
                val dims = "${unit.formatMm(r.lengthMm)} x ${unit.formatMm(r.widthMm)} x ${unit.formatMm(r.heightMm)} $unitSymbol"
                val audit = if (r.isOverridden) " [Manual Override from ${r.drawnCount}]" else ""
                lines += " • ${r.componentName} ($dims, ${r.materialGrade.key})  —  QTY: ${r.effectiveRequiredQty}$audit" to false
            }
        }

        lines += "" to false
        lines += "B. DECORATIVE, LIGHTING & FURNITURE ITEMS" to true
        if (decorative.isEmpty()) {
            lines += "   No decorative items placed." to false
        } else {
            for (r in decorative) {
                val dims = "${unit.formatMm(r.lengthMm)} x ${unit.formatMm(r.widthMm)} $unitSymbol"
                lines += " • ${r.componentName} ($dims)  —  QTY: ${r.effectiveRequiredQty}" to false
            }
        }

        lines += "" to false
        lines += "C. LINEAR TRUSS STOCK-LENGTH OPTIMIZATION" to true
        lines += " • Master Stock Length: ${unit.formatMm(stockOptimization.stockLengthMm)} $unitSymbol" to false
        lines += " • Total Linear Truss Run: ${unit.formatMm(stockOptimization.totalTrussLinearMm)} $unitSymbol" to false
        lines += " • Master Stock Bars Required: ${stockOptimization.stockPiecesNeeded} pcs (Offcut: ${unit.formatMm(stockOptimization.leftoverMm)} $unitSymbol / ${stockOptimization.wastagePercent}%)" to false

        val fileName = "${sanitizeFileName(project.eventName)}_Material_BOM.pdf"
        return writeTabularDocumentPdf(
            context = context,
            title = "MATERIAL QUANTITY & BOM REPORT",
            subtitle = "EventStruct — Exact Object-Counted Structural Bill of Materials",
            lines = lines,
            fileName = fileName
        )
    }

    /**
     * 4. Inventory Shortage Report PDF
     */
    fun generateInventoryShortageReportPdf(
        context: Context,
        project: ProjectEntity,
        summaryRows: List<MaterialSummaryRow>,
        unit: MeasurementUnit,
        unitSymbol: String
    ): GeneratedExportResult {
        val lines = mutableListOf<Pair<String, Boolean>>()
        lines += "PROJECT: ${project.eventName}  |  VENUE: ${project.venueName}" to true
        lines += "ALLOCATION STATUS: ${if (project.isStockAllocated) "CONFIRMED & DEDUCTED" else "ESTIMATE ONLY (NOT DEDUCTED)"}" to false
        lines += "" to false
        lines += "WAREHOUSE STOCK COMPARISON (REQUIRED vs AVAILABLE)" to true

        if (summaryRows.isEmpty()) {
            lines += " • No placed components to compare against warehouse inventory." to false
        } else {
            for (r in summaryRows) {
                val dims = "${unit.formatMm(r.lengthMm)} x ${unit.formatMm(r.widthMm)} $unitSymbol"
                val avail = r.availableInventoryQty
                val status = when {
                    avail == null -> "NOT TRACKED IN INVENTORY"
                    r.stockDelta != null && r.stockDelta!! < 0 -> "SHORTAGE: ${-r.stockDelta!!} pcs (Have $avail)"
                    else -> "SURPLUS: +${r.stockDelta} pcs (Have $avail)"
                }
                lines += " • ${r.componentName} [$dims] — Req: ${r.effectiveRequiredQty}  |  $status" to (r.stockDelta != null && r.stockDelta!! < 0)
            }
        }

        val fileName = "${sanitizeFileName(project.eventName)}_Shortage_Report.pdf"
        return writeTabularDocumentPdf(
            context = context,
            title = "WAREHOUSE INVENTORY SHORTAGE REPORT",
            subtitle = "EventStruct — Material Availability & Shortage Audit",
            lines = lines,
            fileName = fileName
        )
    }

    /**
     * 5. Project Information Sheet PDF
     */
    fun generateProjectInfoSheetPdf(
        context: Context,
        project: ProjectEntity,
        components: List<StructuralComponentEntity>,
        unit: MeasurementUnit,
        unitSymbol: String
    ): GeneratedExportResult {
        val lines = mutableListOf<Pair<String, Boolean>>()
        lines += "1. CLIENT & EVENT IDENTIFICATION" to true
        lines += " • Event / Project Name: ${project.eventName}" to false
        lines += " • Client Name: ${project.clientName}" to false
        lines += " • Structure Type: ${project.eventTypeKey}" to false
        lines += " • Event Date: ${project.eventDate.ifBlank { "TBD" }}" to false
        lines += "" to false
        lines += "2. VENUE PHYSICAL SPECIFICATIONS" to true
        lines += " • Venue Name & City: ${project.venueName} ${project.venueLocation}" to false
        lines += " • Environment: ${if (project.isOutdoor) "Outdoor (Wind & Ballast Verification Mandatory)" else "Indoor Hall"}" to false
        lines += " • Venue Length: ${unit.formatMm(project.venueLengthMm)} $unitSymbol (${project.venueLengthMm.toLong()} mm)" to false
        lines += " • Venue Width: ${unit.formatMm(project.venueWidthMm)} $unitSymbol (${project.venueWidthMm.toLong()} mm)" to false
        lines += " • Clear Height: ${unit.formatMm(project.availableHeightMm)} $unitSymbol (${project.availableHeightMm.toLong()} mm)" to false
        lines += "" to false
        lines += "3. STRUCTURAL SUMMARY & NOTES" to true
        lines += " • Total Placed Objects: ${components.size}  |  Active Revision: v${project.version}" to false
        lines += " • Structural Engineer Status: ${project.reviewStatusKey}" to true
        lines += " • Site & Rigging Notes: ${project.notes.ifBlank { "None recorded." }}" to false

        val fileName = "${sanitizeFileName(project.eventName)}_Project_Info.pdf"
        return writeTabularDocumentPdf(
            context = context,
            title = "PROJECT INFORMATION & RIGGING BRIEF",
            subtitle = "EventStruct — Technical Site Specification Sheet",
            lines = lines,
            fileName = fileName
        )
    }

    /**
     * 6. Project Execution Checklist PDF
     */
    fun generateChecklistPdf(
        context: Context,
        project: ProjectEntity,
        checklist: List<ChecklistItemEntity>
    ): GeneratedExportResult {
        val lines = mutableListOf<Pair<String, Boolean>>()
        lines += "PROJECT: ${project.eventName}  |  VENUE: ${project.venueName}  |  DATE: ${project.eventDate}" to true
        lines += "" to false
        lines += "SITE INSTALLATION & SAFETY EXECUTION STEPS" to true
        for (item in checklist) {
            val box = if (item.isCompleted) "[DONE]" else "[    ]"
            lines += " $box  ${item.title}" to item.isCompleted
        }

        val fileName = "${sanitizeFileName(project.eventName)}_Execution_Checklist.pdf"
        return writeTabularDocumentPdf(
            context = context,
            title = "INSTALLATION EXECUTION CHECKLIST",
            subtitle = "EventStruct — On-Site Production & Rigging Sign-Off",
            lines = lines,
            fileName = fileName
        )
    }

    /**
     * 7. Client Order / Bill PDF with Itemized Rates & Percentage Discount
     */
    fun generateOrderInvoicePdf(
        context: Context,
        orderWithLines: BillingOrderWithLines,
        paidAmount: Double
    ): GeneratedExportResult {
        val ord = orderWithLines.order
        val calc = orderWithLines.calculateBill(paidAmount)
        val lines = mutableListOf<Pair<String, Boolean>>()

        lines += "INVOICE / BILL NO: ${ord.invoiceNumber}   |   DATE: ${ord.orderDate}" to true
        lines += "ORDER / EVENT: ${ord.orderTitle}" to true
        lines += "CLIENT: ${ord.clientName}${if (ord.clientPhone.isNotBlank()) "  |  TEL: ${ord.clientPhone}" else ""}" to false
        if (ord.notes.isNotBlank()) {
            lines += "NOTES: ${ord.notes}" to false
        }
        lines += "" to false
        lines += "ITEMIZED BILLING BREAKDOWN" to true
        lines += "--------------------------------------------------------------------------------" to false

        orderWithLines.sortedLines.forEachIndexed { idx, line ->
            val unitText = BillingUnit.fromKey(line.unitKey).pdfLabel
            val qtyStr = CurrencyFormatter.formatQty(line.quantity)
            val rateStr = CurrencyFormatter.formatPdfAmount(line.unitPrice)
            val amtStr = CurrencyFormatter.formatPdfAmount(line.lineTotal)
            lines += "${idx + 1}. ${line.itemName}" to true
            lines += "    Qty: $qtyStr $unitText  x  Rate: $rateStr   =   $amtStr" to false
        }

        lines += "--------------------------------------------------------------------------------" to false
        lines += "SUBTOTAL:  ${CurrencyFormatter.formatPdfAmount(calc.subtotal)}" to false
        if (calc.discountPercent > 0.0) {
            val pctStr = CurrencyFormatter.formatQty(calc.discountPercent)
            lines += "DISCOUNT ($pctStr%):  - ${CurrencyFormatter.formatPdfAmount(calc.discountAmount)}" to false
        }
        lines += "NET TOTAL BILL AMOUNT:  ${CurrencyFormatter.formatPdfAmount(calc.netTotal)}" to true
        lines += "PAYMENTS RECEIVED:      ${CurrencyFormatter.formatPdfAmount(calc.paidAmount)}" to false
        lines += "BALANCE DUE:            ${CurrencyFormatter.formatPdfAmount(calc.balanceDue)}" to true

        val fileName = "${sanitizeFileName(ord.invoiceNumber)}_${sanitizeFileName(ord.clientName)}_Bill.pdf"
        return writeTabularDocumentPdf(
            context = context,
            title = "CLIENT ORDER & TAX / RENTAL BILL",
            subtitle = "EventStruct Billing Studio — ${ord.invoiceNumber}",
            lines = lines,
            fileName = fileName
        )
    }

    /**
     * 8. Detailed Payments, Expenses Running-Balance Ledger & Crew Labour Report PDF
     */
    fun generateLedgerAndLabourReportPdf(
        context: Context,
        overview: OverallFinanceOverview,
        ledgerEntriesNewestFirst: List<LedgerEntryWithRunningBalance>,
        workerSummaries: List<WorkerAccountSummary>
    ): GeneratedExportResult {
        val lines = mutableListOf<Pair<String, Boolean>>()
        val generatedOn = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())

        lines += "GENERATED ON: $generatedOn" to false
        lines += "FINANCIAL SUMMARY" to true
        lines += " • Total Billed Across Orders: ${CurrencyFormatter.formatPdfAmount(overview.totalBilled)}" to false
        lines += " • Total Payments Received (IN): ${CurrencyFormatter.formatPdfAmount(overview.totalPaymentsIn)}" to false
        lines += " • Total Expenses & Payouts (OUT): ${CurrencyFormatter.formatPdfAmount(overview.totalExpensesOut)}" to false
        lines += " • Net Ledger Balance: ${CurrencyFormatter.formatPdfAmount(overview.netLedgerBalance)}" to true
        lines += " • Client Receivables Pending: ${CurrencyFormatter.formatPdfAmount(overview.totalReceivableDue)}" to false
        lines += " • Total Labour Earned / Payable: ${CurrencyFormatter.formatPdfAmount(overview.totalLabourEarned)} / ${CurrencyFormatter.formatPdfAmount(overview.totalLabourPayable)}" to false
        lines += "" to false

        lines += "CHRONOLOGICAL DETAILED LEDGER (WITH RUNNING BALANCE)" to true
        lines += "--------------------------------------------------------------------------------" to false
        val chronological = ledgerEntriesNewestFirst.asReversed()
        if (chronological.isEmpty()) {
            lines += " No ledger transactions recorded." to false
        } else {
            chronological.forEachIndexed { idx, row ->
                val e = row.entry
                val dir = if (e.entryType == LedgerEntryType.PAYMENT_IN.name) "[IN +]" else "[OUT -]"
                val cat = LedgerCategory.fromKey(e.categoryKey).pdfLabel
                val mode = PaymentMode.fromKey(e.paymentModeKey).pdfLabel
                val amt = CurrencyFormatter.formatPdfAmount(e.amount)
                val bal = CurrencyFormatter.formatPdfAmount(row.runningBalanceAfter)
                lines += "${idx + 1}. ${e.entryDate}  $dir $amt  |  ${e.title} (${e.partyName})" to true
                lines += "    Category: $cat  |  Mode: $mode  |  Running Balance: $bal" to false
            }
        }

        lines += "" to false
        lines += "CREW / LABOUR DAY & NIGHT ATTENDANCE STATEMENT" to true
        lines += "--------------------------------------------------------------------------------" to false
        if (workerSummaries.isEmpty()) {
            lines += " No labour crew records added." to false
        } else {
            workerSummaries.forEachIndexed { idx, ws ->
                val w = ws.worker
                val dShifts = CurrencyFormatter.formatQty(ws.totalDayShifts)
                val nShifts = CurrencyFormatter.formatQty(ws.totalNightShifts)
                lines += "${idx + 1}. ${w.name} ${if (w.role.isNotBlank()) "(${w.role})" else ""}" to true
                lines += "    Rates: Day ${CurrencyFormatter.formatPdfAmount(w.dayRate)} / Night ${CurrencyFormatter.formatPdfAmount(w.nightRate)}  |  Shifts: $dShifts Day, $nShifts Night" to false
                lines += "    Earned: ${CurrencyFormatter.formatPdfAmount(ws.totalEarned)}  |  Paid: ${CurrencyFormatter.formatPdfAmount(ws.totalPaid)}  |  Payable: ${CurrencyFormatter.formatPdfAmount(ws.balancePayable)}" to false
            }
        }

        val fileName = "EventStruct_Detailed_Ledger_Labour_${SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())}.pdf"
        return writeTabularDocumentPdf(
            context = context,
            title = "DETAILED LEDGER & LABOUR COST STATEMENT",
            subtitle = "EventStruct — Payments, Expenses & Day/Night Crew Accounts",
            lines = lines,
            fileName = fileName
        )
    }

    private fun writeTabularDocumentPdf(
        context: Context,
        title: String,
        subtitle: String,
        lines: List<Pair<String, Boolean>>,
        fileName: String
    ): GeneratedExportResult {
        val pageW = 595
        val pageH = 842

        // Paginate lines deterministically
        val paginatedPages = mutableListOf<MutableList<Pair<String, Boolean>>>()
        var currentPageLines = mutableListOf<Pair<String, Boolean>>()
        var cursorY = 104f
        for (entry in lines) {
            val (text, _) = entry
            val neededH = if (text.isBlank()) 8f else (text.chunked(86).size * 15f)
            if (cursorY > pageH - 68f && currentPageLines.isNotEmpty()) {
                paginatedPages += currentPageLines
                currentPageLines = mutableListOf()
                cursorY = 104f
            }
            currentPageLines += entry
            cursorY += neededH
        }
        if (currentPageLines.isNotEmpty() || paginatedPages.isEmpty()) {
            paginatedPages += currentPageLines
        }

        val pageRenderers = paginatedPages.mapIndexed { idx, pageEntries ->
            val pNo = idx + 1
            val renderer: (Canvas) -> Unit = { canvas ->
                val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(17, 17, 19)
                    style = Paint.Style.STROKE
                    strokeWidth = 1.4f
                }
                val headerFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(17, 17, 19)
                    style = Paint.Style.FILL
                }
                val titleWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    textSize = 14f
                }
                val subWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(212, 212, 216)
                    typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
                    textSize = 8.5f
                }
                val rowBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(17, 17, 19)
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    textSize = 9.5f
                }
                val rowReg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(45, 45, 52)
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                    textSize = 9.0f
                }

                canvas.drawColor(Color.WHITE)
                canvas.drawRect(24f, 24f, pageW - 24f, pageH - 24f, borderPaint)
                canvas.drawRect(24f, 24f, pageW - 24f, 78f, headerFill)
                canvas.drawText(title, 38f, 49f, titleWhite)
                canvas.drawText("$subtitle  •  Page $pNo", 38f, 66f, subWhite)

                rowReg.textSize = 7.2f
                canvas.drawText(SAFETY_DISCLAIMER.take(102), 34f, pageH - 42f, rowReg)
                if (SAFETY_DISCLAIMER.length > 102) {
                    canvas.drawText(SAFETY_DISCLAIMER.substring(102), 34f, pageH - 31f, rowReg)
                }
                rowReg.textSize = 9.0f

                var y = 104f
                for ((text, bold) in pageEntries) {
                    if (text.isBlank()) {
                        y += 8f
                    } else {
                        val paint = if (bold) rowBold else rowReg
                        for (ch in text.chunked(86)) {
                            canvas.drawText(ch, 38f, y, paint)
                            y += 15f
                        }
                    }
                }
            }
            renderer
        }

        val outFile = File(ensureExportDir(context), fileName)
        writePagesToPdfFile(outFile, pageW, pageH, pageRenderers)
        return GeneratedExportResult(outFile, "application/pdf", fileName)
    }

    /**
     * Writes pages using Android's native vector PdfDocument on device, with a compliant
     * ISO 32000 %PDF-1.4 raster-stream fallback when native libpdfium handles are unavailable.
     */
    private fun writePagesToPdfFile(
        outFile: File,
        pageW: Int,
        pageH: Int,
        pageRenderers: List<(Canvas) -> Unit>
    ) {
        val doc = PdfDocument()
        try {
            pageRenderers.forEachIndexed { idx, renderPage ->
                val page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, idx + 1).create())
                renderPage(page.canvas)
                doc.finishPage(page)
            }
            FileOutputStream(outFile).use { doc.writeTo(it) }
            return
        } catch (_: IllegalStateException) {
            // Native libpdfium document handle unavailable (e.g., headless JVM test runtime)
        } finally {
            runCatching { doc.close() }
        }

        // Spec-compliant %PDF-1.4 writer embedding 2x high-DPI rendered page streams
        val scale = 2
        val bmpW = pageW * scale
        val bmpH = pageH * scale
        val jpegPages = pageRenderers.map { renderPage ->
            val bmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            canvas.scale(scale.toFloat(), scale.toFloat())
            renderPage(canvas)
            val jpegOut = ByteArrayOutputStream()
            bmp.compress(Bitmap.CompressFormat.JPEG, 92, jpegOut)
            bmp.recycle()
            jpegOut.toByteArray()
        }

        val totalObjs = 2 + jpegPages.size * 3
        val offsets = IntArray(totalObjs + 1)
        val pdfBytes = ByteArrayOutputStream()
        fun writeAscii(s: String) = pdfBytes.write(s.toByteArray(Charsets.US_ASCII))

        writeAscii("%PDF-1.4\n")
        offsets[1] = pdfBytes.size()
        writeAscii("1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n")

        val kidsRefs = jpegPages.indices.joinToString(" ") { "${3 + it * 3} 0 R" }
        offsets[2] = pdfBytes.size()
        writeAscii("2 0 obj\n<< /Type /Pages /Kids [$kidsRefs] /Count ${jpegPages.size} >>\nendobj\n")

        jpegPages.forEachIndexed { idx, jpeg ->
            val pageObj = 3 + idx * 3
            val contentObj = 4 + idx * 3
            val imgObj = 5 + idx * 3

            offsets[pageObj] = pdfBytes.size()
            writeAscii(
                "$pageObj 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 $pageW $pageH] " +
                    "/Resources << /XObject << /Im0 $imgObj 0 R >> >> /Contents $contentObj 0 R >>\nendobj\n"
            )

            val streamCmd = "q $pageW 0 0 $pageH 0 0 cm /Im0 Do Q\n".toByteArray(Charsets.US_ASCII)
            offsets[contentObj] = pdfBytes.size()
            writeAscii("$contentObj 0 obj\n<< /Length ${streamCmd.size} >>\nstream\n")
            pdfBytes.write(streamCmd)
            writeAscii("endstream\nendobj\n")

            offsets[imgObj] = pdfBytes.size()
            writeAscii(
                "$imgObj 0 obj\n<< /Type /XObject /Subtype /Image /Width $bmpW /Height $bmpH " +
                    "/ColorSpace /DeviceRGB /BitsPerComponent 8 /Filter /DCTDecode /Length ${jpeg.size} >>\nstream\n"
            )
            pdfBytes.write(jpeg)
            writeAscii("\nendstream\nendobj\n")
        }

        val xrefStart = pdfBytes.size()
        writeAscii("xref\n0 ${totalObjs + 1}\n0000000000 65535 f \n")
        for (objId in 1..totalObjs) {
            writeAscii(String.format(Locale.US, "%010d 00000 n \n", offsets[objId]))
        }
        writeAscii("trailer\n<< /Size ${totalObjs + 1} /Root 1 0 R >>\nstartxref\n$xrefStart\n%%EOF\n")

        FileOutputStream(outFile).use { it.write(pdfBytes.toByteArray()) }
    }
}
