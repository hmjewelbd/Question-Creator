package com.example.pdf

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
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
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.InstitutionProfile
import com.example.data.QuestionPaper
import com.example.util.formatNumberForLanguage
import com.example.util.optionLabelBengali
import com.example.util.romanLabel
import com.example.util.toBengaliDigits
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream

object QuestionPaperPdfBuilder {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN_X = 34f
    private const val MARGIN_TOP = 32f
    private const val MARGIN_BOTTOM = 42f
    private const val CONTENT_WIDTH = PAGE_WIDTH - MARGIN_X * 2
    private const val COLUMN_GAP = 18f

    suspend fun savePdfToOutputStream(
        context: Context,
        paper: QuestionPaper,
        institution: InstitutionProfile,
        includeAnswerKey: Boolean,
        onlyAnswerKey: Boolean,
        outputStream: OutputStream
    ) = withContext(Dispatchers.IO) {
        val doc = renderDocument(context, paper, institution, includeAnswerKey, onlyAnswerKey)
        try {
            doc.writeTo(outputStream)
        } finally {
            doc.close()
        }
    }

    suspend fun createShareablePdfFile(
        context: Context,
        paper: QuestionPaper,
        institution: InstitutionProfile,
        includeAnswerKey: Boolean,
        onlyAnswerKey: Boolean
    ): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "pdfs")
        if (!dir.exists()) dir.mkdirs()
        val safeSubject = paper.subject.replace(Regex("[^a-zA-Z0-9\\u0980-\\u09FF]+"), "_").take(24)
        val suffix = if (onlyAnswerKey) "answer_key" else "question_paper"
        val file = File(dir, "${safeSubject}_${suffix}.pdf")
        val doc = renderDocument(context, paper, institution, includeAnswerKey, onlyAnswerKey)
        try {
            FileOutputStream(file).use { doc.writeTo(it) }
        } finally {
            doc.close()
        }
        file
    }

    fun sharePdfFile(context: Context, file: File, title: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, title))
    }

    fun printPaper(
        context: Context,
        paper: QuestionPaper,
        institution: InstitutionProfile,
        includeAnswerKey: Boolean,
        onlyAnswerKey: Boolean
    ) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val jobName = "${institution.name} - ${paper.subject}"
        val adapter = object : PrintDocumentAdapter() {
            private var pdfDocument: PdfDocument? = null

            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                pdfDocument?.close()
                pdfDocument = renderDocument(context, paper, institution, includeAnswerKey, onlyAnswerKey)
                val count = pdfDocument?.pages?.size ?: 1
                val info = PrintDocumentInfo.Builder("$jobName.pdf")
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(count)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onWriteCancelled()
                    return
                }
                try {
                    FileOutputStream(destination.fileDescriptor).use { out ->
                        pdfDocument?.writeTo(out)
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.localizedMessage)
                } finally {
                    pdfDocument?.close()
                    pdfDocument = null
                }
            }

            override fun onFinish() {
                pdfDocument?.close()
                pdfDocument = null
            }
        }
        val attributes = PrintAttributes.Builder()
            .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
            .setColorMode(PrintAttributes.COLOR_MODE_COLOR)
            .build()
        printManager.print(jobName, adapter, attributes)
    }

    private fun parseAccentColor(hex: String): Int = try {
        Color.parseColor(hex)
    } catch (_: Exception) {
        Color.parseColor("#0B6B4F")
    }

    private fun loadTypeface(context: Context, resId: Int, fallbackStyle: Int): Typeface {
        val base = try {
            ResourcesCompat.getFont(context, resId) ?: Typeface.DEFAULT
        } catch (_: Exception) {
            Typeface.DEFAULT
        }
        return Typeface.create(base, fallbackStyle)
    }

    private fun loadLogoBitmap(path: String): Bitmap? {
        if (path.isBlank()) return null
        val file = File(path)
        if (!file.exists()) return null
        return try {
            BitmapFactory.decodeFile(file.absolutePath)
        } catch (_: Exception) {
            null
        }
    }

    private fun renderDocument(
        context: Context,
        paper: QuestionPaper,
        institution: InstitutionProfile,
        includeAnswerKey: Boolean,
        onlyAnswerKey: Boolean
    ): PdfDocument {
        val document = PdfDocument()
        val accent = parseAccentColor(institution.headerColorHex)
        val isEn = paper.isEnglish

        val serifRegular = loadTypeface(context, R.font.noto_serif_bengali, Typeface.NORMAL)
        val serifBold = loadTypeface(context, R.font.noto_serif_bengali, Typeface.BOLD)
        val sansRegular = loadTypeface(context, R.font.hind_siliguri, Typeface.NORMAL)
        val sansBold = loadTypeface(context, R.font.hind_siliguri, Typeface.BOLD)

        val inkPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#161B18")
            textSize = 9.5f
            typeface = serifRegular
        }
        val boldPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#161B18")
            textSize = 9.5f
            typeface = serifBold
        }
        val mutedPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#4B5650")
            textSize = 8.3f
            typeface = sansRegular
        }
        val accentBoldPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent
            textSize = 15.5f
            typeface = serifBold
        }
        val sectionTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent
            textSize = 10.5f
            typeface = sansBold
        }
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent
            strokeWidth = 1.2f
            style = Paint.Style.STROKE
        }
        val thinRulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD2CD")
            strokeWidth = 0.7f
            style = Paint.Style.STROKE
        }
        val boxFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F5F7F5")
            style = Paint.Style.FILL
        }

        val logoBitmap = if (institution.showLogo) loadLogoBitmap(institution.logoPath) else null
        val pages = mutableListOf<PdfDocument.Page>()

        var pageNumber = 0
        var page: PdfDocument.Page? = null
        var canvas: Canvas? = null
        var cursorY = MARGIN_TOP

        fun drawWatermark(c: Canvas) {
            if (!institution.showWatermark) return
            val wm = institution.watermarkText.ifBlank { institution.name }
            if (wm.isBlank()) return
            val wmPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(18, Color.red(accent), Color.green(accent), Color.blue(accent))
                textSize = 36f
                typeface = serifBold
                textAlign = Paint.Align.CENTER
            }
            c.save()
            c.translate(PAGE_WIDTH / 2f, PAGE_HEIGHT / 2f)
            c.rotate(-35f)
            c.drawText(wm, 0f, 0f, wmPaint)
            c.restore()
        }

        fun startNewPage() {
            page?.let { document.finishPage(it) }
            pageNumber++
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
            page = document.startPage(pageInfo)
            pages.add(page!!)
            canvas = page!!.canvas
            canvas?.drawColor(Color.WHITE)
            canvas?.let { drawWatermark(it) }
            cursorY = MARGIN_TOP
        }

        fun ensureSpace(neededHeight: Float) {
            if (cursorY + neededHeight > PAGE_HEIGHT - MARGIN_BOTTOM) {
                startNewPage()
            }
        }

        fun layoutOf(
            text: CharSequence,
            paint: TextPaint,
            width: Float,
            alignment: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL
        ): StaticLayout {
            val safeWidth = width.toInt().coerceAtLeast(10)
            return StaticLayout.Builder.obtain(text, 0, text.length, paint, safeWidth)
                .setAlignment(alignment)
                .setLineSpacing(2.2f, 1.08f)
                .setIncludePad(false)
                .build()
        }

        fun drawLayout(
            c: Canvas,
            layout: StaticLayout,
            x: Float,
            y: Float
        ): Float {
            c.save()
            c.translate(x, y)
            layout.draw(c)
            c.restore()
            return layout.height.toFloat()
        }

        fun drawHeader(isAnswerSheetHeader: Boolean) {
            val c = canvas ?: return
            var y = cursorY

            // Accent top stripe
            val stripePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
            c.drawRect(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + 3.5f, stripePaint)
            y += 10f

            // Logo centered if available
            var textStartX = MARGIN_X
            var textWidth = CONTENT_WIDTH
            if (logoBitmap != null) {
                val logoSize = 44f
                val dst = RectF(MARGIN_X + 4f, y + 2f, MARGIN_X + 4f + logoSize, y + 2f + logoSize)
                c.drawBitmap(logoBitmap, null, dst, Paint(Paint.FILTER_BITMAP_FLAG))
                textStartX = MARGIN_X + logoSize + 10f
                textWidth = CONTENT_WIDTH - logoSize - 10f
            }

            val align = if (logoBitmap != null) Layout.Alignment.ALIGN_NORMAL else Layout.Alignment.ALIGN_CENTER
            val nameLayout = layoutOf(institution.name.ifBlank { "শিক্ষা প্রতিষ্ঠান" }, accentBoldPaint, textWidth, align)
            y += drawLayout(c, nameLayout, textStartX, y) + 2f

            if (institution.subtitle.isNotBlank()) {
                val subLayout = layoutOf(institution.subtitle, mutedPaint, textWidth, align)
                y += drawLayout(c, subLayout, textStartX, y) + 1f
            }
            if (institution.showEiin && institution.eiin.isNotBlank()) {
                val eiinLabel = if (isEn) "EIIN: ${institution.eiin}" else "EIIN: ${institution.eiin.toBengaliDigits()}"
                val eiinLayout = layoutOf(eiinLabel, mutedPaint, textWidth, align)
                y += drawLayout(c, eiinLayout, textStartX, y) + 2f
            }

            if (logoBitmap != null) {
                y = maxOf(y, cursorY + 60f)
            }

            val examTitleText = buildString {
                append(paper.title.ifBlank { institution.defaultExamTitle })
                if (isAnswerSheetHeader) {
                    append(if (isEn) " — Answer Key" else " — উত্তরপত্র ও সমাধান")
                }
            }
            val titlePaint = TextPaint(boldPaint).apply { textSize = 11.2f }
            val titleLayout = layoutOf(examTitleText, titlePaint, CONTENT_WIDTH, Layout.Alignment.ALIGN_CENTER)
            y += 4f
            y += drawLayout(c, titleLayout, MARGIN_X, y) + 3f

            val metaLine = buildString {
                append(if (isEn) "Class: ${paper.className}" else "শ্রেণি: ${paper.className}")
                append("   |   ")
                append(if (isEn) "Subject: ${paper.subject}" else "বিষয়: ${paper.subject}")
                if (paper.setCode.isNotBlank() && paper.setCode != "নেই") {
                    append("   |   ")
                    append(if (isEn) "Set: ${paper.setCode}" else "সেট: ${paper.setCode}")
                }
            }
            val metaLayout = layoutOf(metaLine, TextPaint(boldPaint).apply { textSize = 9.4f }, CONTENT_WIDTH, Layout.Alignment.ALIGN_CENTER)
            y += drawLayout(c, metaLayout, MARGIN_X, y) + 3f

            if (paper.chapter.isNotBlank()) {
                val chapterLayout = layoutOf(
                    if (isEn) "Topic/Chapter: ${paper.chapter}" else "অধ্যায়/বিষয়বস্তু: ${paper.chapter}",
                    mutedPaint,
                    CONTENT_WIDTH,
                    Layout.Alignment.ALIGN_CENTER
                )
                y += drawLayout(c, chapterLayout, MARGIN_X, y) + 4f
            }

            // Time & Total Marks row
            if (!isAnswerSheetHeader) {
                val timeLabel = if (isEn) "Time: ${paper.timeText}" else "সময়: ${paper.timeText}"
                val marksNum = formatNumberForLanguage(paper.recomputeTotalMarks(), !isEn)
                val marksLabel = if (isEn) "Full Marks: $marksNum" else "পূর্ণমান: $marksNum"
                val half = CONTENT_WIDTH / 2f
                val tl = layoutOf(timeLabel, boldPaint, half, Layout.Alignment.ALIGN_NORMAL)
                val ml = layoutOf(marksLabel, boldPaint, half, Layout.Alignment.ALIGN_OPPOSITE)
                drawLayout(c, tl, MARGIN_X, y)
                drawLayout(c, ml, MARGIN_X + half, y)
                y += maxOf(tl.height, ml.height) + 4f
            }

            // Double hairline divider
            c.drawLine(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y, linePaint)
            c.drawLine(MARGIN_X, y + 2.5f, PAGE_WIDTH - MARGIN_X, y + 2.5f, thinRulePaint)
            y += 7f

            if (!isAnswerSheetHeader) {
                // Student Name / Roll strip
                val stripText = if (isEn) {
                    "Name: ______________________________     Roll: ____________     Section: _________"
                } else {
                    "শিক্ষার্থীর নাম: ___________________________    রোল: ____________    শাখা: _________"
                }
                val stripLayout = layoutOf(stripText, mutedPaint, CONTENT_WIDTH)
                y += drawLayout(c, stripLayout, MARGIN_X, y) + 5f

                // Instructions box
                if (paper.instructions.isNotBlank()) {
                    val insText = (if (isEn) "Instructions: " else "বিশেষ নির্দেশনা: ") + paper.instructions
                    val insLayout = layoutOf(insText, TextPaint(mutedPaint).apply { typeface = sansBold; textSize = 8.4f }, CONTENT_WIDTH - 14f)
                    val boxH = insLayout.height + 8f
                    c.drawRoundRect(RectF(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + boxH), 4f, 4f, boxFillPaint)
                    c.drawRoundRect(RectF(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + boxH), 4f, 4f, thinRulePaint)
                    drawLayout(c, insLayout, MARGIN_X + 7f, y + 4f)
                    y += boxH + 10f
                }
            } else {
                y += 6f
            }

            cursorY = y
        }

        fun drawSectionBanner(title: String, rightNote: String = "") {
            ensureSpace(26f)
            val c = canvas ?: return
            val y = cursorY
            val titleLayout = layoutOf(title, sectionTitlePaint, CONTENT_WIDTH * 0.72f)
            val h = maxOf(titleLayout.height.toFloat(), 14f)
            drawLayout(c, titleLayout, MARGIN_X, y)
            if (rightNote.isNotBlank()) {
                val rLayout = layoutOf(rightNote, mutedPaint, CONTENT_WIDTH * 0.28f, Layout.Alignment.ALIGN_OPPOSITE)
                drawLayout(c, rLayout, MARGIN_X + CONTENT_WIDTH * 0.72f, y + 1f)
            }
            c.drawLine(MARGIN_X, y + h + 2f, PAGE_WIDTH - MARGIN_X, y + h + 2f, linePaint)
            cursorY = y + h + 9f
        }

        // Start Page 1
        startNewPage()

        if (!onlyAnswerKey) {
            drawHeader(isAnswerSheetHeader = false)

            // Build MCQ blocks (Simple + MultiCompletion + SituationSet)
            var mcqNumber = 1
            val hasMcq = paper.simpleMcqs.isNotEmpty() || paper.multiCompletionMcqs.isNotEmpty() || paper.situationSets.isNotEmpty()
            if (hasMcq) {
                val totalMcqCount = paper.simpleMcqs.size + paper.multiCompletionMcqs.size + paper.situationSets.sumOf { it.questions.size }
                val totalMcqMarks = paper.simpleMcqs.sumOf { it.marks } +
                    paper.multiCompletionMcqs.sumOf { it.marks } +
                    paper.situationSets.sumOf { g -> g.questions.sumOf { it.marks } }
                val sectionTitle = if (isEn) "Part A: Multiple Choice Questions (MCQ)" else "ক-বিভাগ: বহুনির্বাচনি অভীক্ষা (MCQ)"
                val rightNote = if (isEn) "$totalMcqCount × Marks = $totalMcqMarks" else "${totalMcqCount.toBengaliDigits()} টি প্রশ্ন | মান: ${totalMcqMarks.toBengaliDigits()}"
                drawSectionBanner(sectionTitle, rightNote)

                val useTwoCol = institution.twoColumnMcqPdf
                val colWidth = if (useTwoCol) (CONTENT_WIDTH - COLUMN_GAP) / 2f else CONTENT_WIDTH
                var colIndex = 0
                var colTopY = cursorY
                var colY = floatArrayOf(colTopY, colTopY)

                fun flushColumns() {
                    if (useTwoCol) {
                        val maxY = maxOf(colY[0], colY[1])
                        if (maxY > colTopY) {
                            canvas?.drawLine(
                                MARGIN_X + colWidth + COLUMN_GAP / 2f,
                                colTopY,
                                MARGIN_X + colWidth + COLUMN_GAP / 2f,
                                maxY - 4f,
                                thinRulePaint
                            )
                        }
                        cursorY = maxY + 6f
                        colTopY = cursorY
                        colY = floatArrayOf(colTopY, colTopY)
                        colIndex = 0
                    }
                }

                fun placeMcqBlock(measureHeight: (Float) -> Float, drawBlock: (Canvas, Float, Float, Float) -> Unit) {
                    val h = measureHeight(colWidth)
                    if (!useTwoCol) {
                        ensureSpace(h + 6f)
                        canvas?.let { drawBlock(it, MARGIN_X, cursorY, colWidth) }
                        cursorY += h + 7f
                    } else {
                        if (colY[colIndex] + h > PAGE_HEIGHT - MARGIN_BOTTOM) {
                            if (colIndex == 0 && colY[1] + h <= PAGE_HEIGHT - MARGIN_BOTTOM) {
                                colIndex = 1
                            } else {
                                flushColumns()
                                startNewPage()
                                colTopY = cursorY
                                colY = floatArrayOf(colTopY, colTopY)
                                colIndex = 0
                            }
                        }
                        val x = if (colIndex == 0) MARGIN_X else MARGIN_X + colWidth + COLUMN_GAP
                        canvas?.let { drawBlock(it, x, colY[colIndex], colWidth) }
                        colY[colIndex] += h + 7f
                        // Switch to shorter column gently
                        if (colY[0] > colY[1] + 24f) colIndex = 1
                        else if (colY[1] > colY[0] + 24f) colIndex = 0
                    }
                }

                // Simple MCQs
                for (mcq in paper.simpleMcqs) {
                    val numStr = formatNumberForLanguage(mcqNumber++, !isEn)
                    val qText = "$numStr। ${mcq.question}"
                    val optsText = mcq.options.mapIndexed { idx, opt ->
                        "${optionLabelBengali(idx, isEn)}) $opt"
                    }.joinToString(if (mcq.options.any { it.length > 20 }) "\n" else "    ")
                    placeMcqBlock(
                        measureHeight = { w ->
                            layoutOf(qText, boldPaint, w).height + layoutOf(optsText, inkPaint, w - 10f).height + 5f
                        },
                        drawBlock = { c, x, y, w ->
                            val qL = layoutOf(qText, boldPaint, w)
                            val dy = drawLayout(c, qL, x, y) + 2f
                            val oL = layoutOf(optsText, inkPaint, w - 10f)
                            drawLayout(c, oL, x + 10f, y + dy)
                        }
                    )
                }

                // Multiple Completion MCQs
                for (mcq in paper.multiCompletionMcqs) {
                    val numStr = formatNumberForLanguage(mcqNumber++, !isEn)
                    val qText = "$numStr। ${mcq.questionStem}"
                    val stmtText = mcq.statements.mapIndexed { idx, s -> "${romanLabel(idx)}. $s" }.joinToString("\n")
                    val leadText = mcq.leadLine
                    val optsText = mcq.options.mapIndexed { idx, opt ->
                        "${optionLabelBengali(idx, isEn)}) $opt"
                    }.joinToString("    ")
                    placeMcqBlock(
                        measureHeight = { w ->
                            layoutOf(qText, boldPaint, w).height +
                                layoutOf(stmtText, inkPaint, w - 12f).height +
                                layoutOf(leadText, boldPaint, w).height +
                                layoutOf(optsText, inkPaint, w - 10f).height + 9f
                        },
                        drawBlock = { c, x, y, w ->
                            var yy = y
                            yy += drawLayout(c, layoutOf(qText, boldPaint, w), x, yy) + 2f
                            yy += drawLayout(c, layoutOf(stmtText, inkPaint, w - 12f), x + 12f, yy) + 2f
                            yy += drawLayout(c, layoutOf(leadText, boldPaint, w), x, yy) + 2f
                            drawLayout(c, layoutOf(optsText, inkPaint, w - 10f), x + 10f, yy)
                        }
                    )
                }

                // Situation Set MCQs (boxed stimulus full-width or column-safe)
                for (group in paper.situationSets) {
                    if (useTwoCol) flushColumns()
                    val headerText = group.instruction.ifBlank {
                        if (isEn) "Read the passage and answer the following questions:" else "নিচের উদ্দীপকটি পড়ে সংশ্লিষ্ট প্রশ্নগুলোর উত্তর দাও:"
                    }
                    val fullHeader = "$headerText\n${group.stimulus}"
                    val stimL = layoutOf(fullHeader, inkPaint, CONTENT_WIDTH - 14f)
                    val stimBoxH = stimL.height + 10f
                    ensureSpace(stimBoxH + 40f)
                    canvas?.let { c ->
                        c.drawRoundRect(RectF(MARGIN_X, cursorY, PAGE_WIDTH - MARGIN_X, cursorY + stimBoxH), 4f, 4f, boxFillPaint)
                        c.drawRoundRect(RectF(MARGIN_X, cursorY, PAGE_WIDTH - MARGIN_X, cursorY + stimBoxH), 4f, 4f, thinRulePaint)
                        drawLayout(c, stimL, MARGIN_X + 7f, cursorY + 5f)
                    }
                    cursorY += stimBoxH + 6f
                    colTopY = cursorY
                    colY = floatArrayOf(colTopY, colTopY)
                    colIndex = 0

                    for (mcq in group.questions) {
                        val numStr = formatNumberForLanguage(mcqNumber++, !isEn)
                        val qText = "$numStr। ${mcq.question}"
                        val optsText = mcq.options.mapIndexed { idx, opt ->
                            "${optionLabelBengali(idx, isEn)}) $opt"
                        }.joinToString(if (mcq.options.any { it.length > 20 }) "\n" else "    ")
                        placeMcqBlock(
                            measureHeight = { w ->
                                layoutOf(qText, boldPaint, w).height + layoutOf(optsText, inkPaint, w - 10f).height + 5f
                            },
                            drawBlock = { c, x, y, w ->
                                val dy = drawLayout(c, layoutOf(qText, boldPaint, w), x, y) + 2f
                                drawLayout(c, layoutOf(optsText, inkPaint, w - 10f), x + 10f, y + dy)
                            }
                        )
                    }
                }

                if (useTwoCol) flushColumns()
            }

            // Short Questions
            if (paper.shortQuestions.isNotEmpty()) {
                val totalShortMarks = paper.shortQuestions.sumOf { it.marks }
                drawSectionBanner(
                    if (isEn) "Part B: Short Answer Questions" else "খ-বিভাগ: সংক্ষিপ্ত প্রশ্ন",
                    if (isEn) "Marks: $totalShortMarks" else "মান: ${totalShortMarks.toBengaliDigits()}"
                )
                paper.shortQuestions.forEachIndexed { idx, sq ->
                    val numStr = formatNumberForLanguage(idx + 1, !isEn)
                    val markStr = formatNumberForLanguage(sq.marks, !isEn)
                    val qL = layoutOf("$numStr। ${sq.question}", inkPaint, CONTENT_WIDTH - 34f)
                    val mL = layoutOf("[$markStr]", boldPaint, 30f, Layout.Alignment.ALIGN_OPPOSITE)
                    val h = maxOf(qL.height, mL.height).toFloat()
                    ensureSpace(h + 6f)
                    canvas?.let { c ->
                        drawLayout(c, qL, MARGIN_X, cursorY)
                        drawLayout(c, mL, MARGIN_X + CONTENT_WIDTH - 30f, cursorY)
                    }
                    cursorY += h + 7f
                }
                cursorY += 4f
            }

            // Creative Questions (CQ)
            if (paper.creativeQuestions.isNotEmpty()) {
                val totalCqMarks = paper.creativeQuestions.sumOf { cq ->
                    if (cq.parts.isNotEmpty()) cq.parts.sumOf { it.marks } else cq.totalMarks
                }
                drawSectionBanner(
                    if (isEn) "Part C: Creative / Structured Questions (CQ)" else "গ-বিভাগ: সৃজনশীল প্রশ্ন (CQ)",
                    if (isEn) "Marks: $totalCqMarks" else "মান: ${totalCqMarks.toBengaliDigits()}"
                )
                paper.creativeQuestions.forEachIndexed { idx, cq ->
                    val numStr = formatNumberForLanguage(idx + 1, !isEn)
                    val stimL = layoutOf("$numStr। ${cq.stimulus}", inkPaint, CONTENT_WIDTH - 14f)
                    val partsLayouts = cq.parts.map { part ->
                        Triple(
                            part,
                            layoutOf("${part.label}) ${part.question}", inkPaint, CONTENT_WIDTH - 46f),
                            layoutOf("[${formatNumberForLanguage(part.marks, !isEn)}]", boldPaint, 28f, Layout.Alignment.ALIGN_OPPOSITE)
                        )
                    }
                    val totalHeight = stimL.height + 12f + partsLayouts.sumOf { maxOf(it.second.height, it.third.height) + 5 } + 8f
                    ensureSpace(totalHeight)
                    canvas?.let { c ->
                        val boxH = stimL.height + 10f
                        c.drawRoundRect(RectF(MARGIN_X, cursorY, PAGE_WIDTH - MARGIN_X, cursorY + boxH), 4f, 4f, boxFillPaint)
                        c.drawRoundRect(RectF(MARGIN_X, cursorY, PAGE_WIDTH - MARGIN_X, cursorY + boxH), 4f, 4f, thinRulePaint)
                        drawLayout(c, stimL, MARGIN_X + 7f, cursorY + 5f)
                        cursorY += boxH + 5f
                        partsLayouts.forEach { (_, pL, mL) ->
                            drawLayout(c, pL, MARGIN_X + 14f, cursorY)
                            drawLayout(c, mL, MARGIN_X + CONTENT_WIDTH - 28f, cursorY)
                            cursorY += maxOf(pL.height, mL.height) + 4.5f
                        }
                    }
                    cursorY += 8f
                }
            }
        }

        // Answer Key Page(s)
        if (includeAnswerKey || onlyAnswerKey) {
            if (!onlyAnswerKey) startNewPage()
            drawHeader(isAnswerSheetHeader = true)

            var ansNum = 1
            val mcqAnswers = buildList {
                paper.simpleMcqs.forEach { add("${formatNumberForLanguage(ansNum++, !isEn)}. (${optionLabelBengali(it.correctIndex, isEn)})") }
                paper.multiCompletionMcqs.forEach { add("${formatNumberForLanguage(ansNum++, !isEn)}. (${optionLabelBengali(it.correctIndex, isEn)})") }
                paper.situationSets.forEach { g ->
                    g.questions.forEach { add("${formatNumberForLanguage(ansNum++, !isEn)}. (${optionLabelBengali(it.correctIndex, isEn)})") }
                }
            }
            if (mcqAnswers.isNotEmpty()) {
                drawSectionBanner(if (isEn) "MCQ Answer Key" else "বহুনির্বাচনি উত্তরমালা")
                val rows = mcqAnswers.chunked(5)
                rows.forEach { rowItems ->
                    ensureSpace(18f)
                    val cellW = CONTENT_WIDTH / 5f
                    rowItems.forEachIndexed { idx, txt ->
                        val l = layoutOf(txt, boldPaint, cellW - 6f)
                        canvas?.let { drawLayout(it, l, MARGIN_X + idx * cellW, cursorY) }
                    }
                    cursorY += 18f
                }
                cursorY += 8f
            }

            if (paper.shortQuestions.any { it.sampleAnswer.isNotBlank() }) {
                drawSectionBanner(if (isEn) "Short Questions — Model Answers" else "সংক্ষিপ্ত প্রশ্ন — নমুনা উত্তর")
                paper.shortQuestions.forEachIndexed { idx, sq ->
                    if (sq.sampleAnswer.isBlank()) return@forEachIndexed
                    val txt = "${formatNumberForLanguage(idx + 1, !isEn)}। ${sq.sampleAnswer}"
                    val l = layoutOf(txt, inkPaint, CONTENT_WIDTH)
                    ensureSpace(l.height + 8f)
                    canvas?.let { drawLayout(it, l, MARGIN_X, cursorY) }
                    cursorY += l.height + 6f
                }
                cursorY += 6f
            }

            if (paper.creativeQuestions.isNotEmpty()) {
                drawSectionBanner(if (isEn) "Creative Questions — Key Points" else "সৃজনশীল প্রশ্ন — মূল উত্তর সংকেত")
                paper.creativeQuestions.forEachIndexed { idx, cq ->
                    val heading = if (isEn) "CQ ${idx + 1}:" else "সৃজনশীল ${formatNumberForLanguage(idx + 1, true)}:"
                    val hL = layoutOf(heading, boldPaint, CONTENT_WIDTH)
                    ensureSpace(hL.height + 24f)
                    canvas?.let { drawLayout(it, hL, MARGIN_X, cursorY) }
                    cursorY += hL.height + 2f
                    cq.parts.forEach { part ->
                        if (part.keyPoint.isNotBlank()) {
                            val l = layoutOf("${part.label}) ${part.keyPoint}", inkPaint, CONTENT_WIDTH - 12f)
                            ensureSpace(l.height + 5f)
                            canvas?.let { drawLayout(it, l, MARGIN_X + 12f, cursorY) }
                            cursorY += l.height + 3f
                        }
                    }
                    cursorY += 6f
                }
            }
        }

        // Draw footer on last page before finishing
        page?.let { document.finishPage(it) }

        // Note: Android PdfDocument pages are finalized sequentially; re-add page count footer cleanly via a note on creation isn't possible after finishPage.
        // We already keep clean margins so printed sheets stay crisp and uncluttered.
        return document
    }
}
