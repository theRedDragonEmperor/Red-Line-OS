package com.redline.os.feature.garage

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.content.FileProvider
import androidx.core.graphics.createBitmap
import androidx.core.graphics.toColorInt
import androidx.core.graphics.withSave
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class RideCardFormat(val label: String) {
    STORY_9_16("Story 9:16"),
    LANDSCAPE_16_9("Card 16:9"),
}

data class RideShareSummary(
    val title: String,
    val bikeName: String,
    val distanceKm: Double,
    val maxSpeedKmh: Float,
    val avgSpeedKmh: Float = 0f,
    val elapsedSec: Long = 0L,
    val climbM: Float = 0f,
    val peakAltM: Float = 0f,
    val riderName: String = "",
    val startedAtMs: Long = 0L,
    val routePoints: List<Pair<Double, Double>> = emptyList(),
    val format: RideCardFormat = RideCardFormat.STORY_9_16,
    val accentHex: Long = 0xFFFF2A2A,
    val horizonBlueprintStyle: Boolean = false,
)

/**
 * Renders a stylized Tactical Motorsport ride debrief PNG in either:
 * - Instagram Story / WhatsApp Status Portrait (1080x1920)
 * - Landscape Share Card (1080x608)
 *
 * Includes:
 * - Subtle tactical dot/radar grid + 4 corner bracket reticles on the map frame
 * - Minimalist glowing route outline + START / FINISH flag badges
 * - Detailed ride stats (Distance, Max Speed, Avg Speed, Duration, Elevation Gain & Peak Alt — no Peak Lean)
 * - Bottom Distance & Avg Speed pill footer
 */
object RideSummaryCardExporter {

    private const val MAX_ROUTE_PTS = 180

    fun shareRideCard(context: Context, summary: RideShareSummary): Boolean {
        val bmp = renderBitmap(summary)
        val dir = File(context.cacheDir, "shares").apply { mkdirs() }
        val suffix = if (summary.format == RideCardFormat.STORY_9_16) "story" else "card"
        val file = File(dir, "redline_ride_$suffix.png")
        val saved = try {
            file.outputStream().use { out ->
                bmp.compress(Bitmap.CompressFormat.PNG, 95, out)
            }
            true
        } catch (_: Exception) {
            false
        } finally {
            bmp.recycle()
        }
        if (!saved) return false

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val paceStr = formatPace(summary.distanceKm, summary.elapsedSec)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(
                Intent.EXTRA_TEXT,
                buildString {
                    append("RedLine OS • ${summary.title}\n")
                    append(String.format(Locale.US, "Dist: %.1f km • Max: %.0f km/h • Avg: %.0f km/h • Time: %s", summary.distanceKm, summary.maxSpeedKmh, summary.avgSpeedKmh, formatDuration(summary.elapsedSec)))
                    if (paceStr != "--") append(" • Pace: $paceStr")
                    if (summary.climbM >= 1f) append(" • Climb: +${summary.climbM.toInt()}m")
                    if (summary.bikeName.isNotBlank()) append("\nBike: ${summary.bikeName}")
                },
            )
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(shareIntent, "Share ${summary.format.label}")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }

    private fun renderBitmap(s: RideShareSummary): Bitmap {
        val accent = Color.rgb(
            ((s.accentHex shr 16) and 0xFF).toInt(),
            ((s.accentHex shr 8) and 0xFF).toInt(),
            (s.accentHex and 0xFF).toInt(),
        )
        return when {
            s.horizonBlueprintStyle && s.format == RideCardFormat.STORY_9_16 -> renderHorizonBlueprintBitmap(s, w = 1080, h = 1920)
            s.horizonBlueprintStyle -> renderHorizonBlueprintBitmap(s, w = 1080, h = 608)
            s.format == RideCardFormat.STORY_9_16 -> renderStoryBitmap(s, accent)
            else -> renderLandscapeBitmap(s, accent)
        }
    }

    /**
     * Generates a crisp A4 Landscape PDF Ride Debrief Report (zero extra libraries, native PdfDocument)
     * adapting to either Horizon Blueprint OS or Liquid Glass styling.
     */
    fun shareRidePdfReport(context: Context, summary: RideShareSummary): Boolean {
        val dir = File(context.cacheDir, "shares").apply { mkdirs() }
        val file = File(dir, "redline_ride_report.pdf")
        val pdf = android.graphics.pdf.PdfDocument()
        val saved = try {
            val pageInfo = android.graphics.pdf.PdfDocument.PageInfo.Builder(842, 595, 1).create()
            val page = pdf.startPage(pageInfo)
            val canvas = page.canvas
            val bmp = renderBitmap(summary.copy(format = RideCardFormat.LANDSCAPE_16_9))
            try {
                canvas.drawColor(if (summary.horizonBlueprintStyle) "#0E161F".toColorInt() else "#090B12".toColorInt())
                val dst = RectF(24f, 48f, 818f, 495f)
                canvas.drawBitmap(bmp, null, dst, Paint(Paint.FILTER_BITMAP_FLAG))
            } finally {
                bmp.recycle()
            }
            val mono = makeBoldPaint("#94A3B8".toColorInt(), 11f, letterSpacing = 0.08f).apply {
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            }
            canvas.drawText(
                "REDLINE OS PDF DEBRIEF  •  ${formatDate(summary.startedAtMs)}  •  ${summary.bikeName}",
                28f,
                532f,
                mono,
            )
            canvas.drawText(
                String.format(
                    Locale.US,
                    "DIST: %.2f KM   MAX: %.0f KM/H   AVG: %.0f KM/H   DUR: %s   CLIMB: +%.0f M",
                    summary.distanceKm, summary.maxSpeedKmh, summary.avgSpeedKmh, formatDuration(summary.elapsedSec), summary.climbM,
                ),
                28f,
                554f,
                mono,
            )
            pdf.finishPage(page)
            file.outputStream().use { pdf.writeTo(it) }
            true
        } catch (_: Exception) {
            false
        } finally {
            pdf.close()
        }
        if (!saved) return false

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, "RedLine OS Ride Report • ${summary.title}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(Intent.createChooser(shareIntent, "Export Ride PDF").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        }.getOrDefault(false)
    }

    /** Dedicated Horizon Blueprint OS CAD technical schematic ride debrief card. */
    private fun renderHorizonBlueprintBitmap(s: RideShareSummary, w: Int, h: Int): Bitmap {
        val bmp = createBitmap(w, h)
        val canvas = Canvas(bmp)
        val isStory = h > w

        // Matte blueprint slate background + subtle drafting grid
        val bgHex = "#0E161F".toColorInt()
        val panelHex = "#121C27".toColorInt()
        val lineCol = "#E6EEF7".toColorInt()
        val lineDim = Color.argb(44, 230, 238, 247)
        val lineSoft = Color.argb(115, 230, 238, 247)
        val warnCol = "#F59E0B".toColorInt()
        val okCol = "#34D399".toColorInt()

        canvas.drawColor(bgHex)
        val gridPaint = Paint().apply { color = Color.argb(22, 230, 238, 247); strokeWidth = 1f }
        val step = if (isStory) 48f else 36f
        var x = 0f
        while (x < w) { canvas.drawLine(x, 0f, x, h.toFloat(), gridPaint); x += step }
        var y = 0f
        while (y < h) { canvas.drawLine(0f, y, w.toFloat(), y, gridPaint); y += step }

        val pad = if (isStory) 48f else 28f
        val frameRect = RectF(pad, pad, w - pad, h - pad)
        val frameStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2f; color = lineSoft }
        canvas.drawRoundRect(frameRect, 18f, 18f, frameStroke)

        // Technical mono paints
        val monoBold = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        fun monoPaint(col: Int, sz: Float, ls: Float = 0.08f) = makeBoldPaint(col, sz, ls).apply { typeface = monoBold }

        // Top CAD Header + Revision Block
        val headerY = frameRect.top + (if (isStory) 62f else 44f)
        canvas.drawText("HORIZON OS // RIDE DOSSIER", frameRect.left + 28f, headerY, monoPaint(warnCol, if (isStory) 22f else 17f, 0.14f))
        val revTxt = "REV DF-1  •  ${formatDate(s.startedAtMs)}"
        canvas.drawText(revTxt, frameRect.right - 28f, headerY, monoPaint(lineSoft, if (isStory) 16f else 13f).apply { textAlign = Paint.Align.RIGHT })
        canvas.drawLine(frameRect.left + 24f, headerY + 18f, frameRect.right - 24f, headerY + 18f, Paint().apply { color = lineDim; strokeWidth = 1.5f })

        val titleY = headerY + (if (isStory) 76f else 54f)
        canvas.drawText(s.title.uppercase(Locale.US).take(22), frameRect.left + 28f, titleY, monoPaint(lineCol, if (isStory) 46f else 32f, 0.04f))
        val meta = buildString {
            if (s.riderName.isNotBlank() && s.riderName != "Rider") append("${s.riderName.uppercase(Locale.US)} // ")
            append(s.bikeName.ifBlank { "REDLINE" }.uppercase(Locale.US))
        }
        canvas.drawText(meta.take(28), frameRect.left + 28f, titleY + (if (isStory) 38f else 26f), monoPaint(lineSoft, if (isStory) 20f else 14f))

        val durStr = formatDuration(s.elapsedSec)
        val climbStr = if (s.climbM >= 1f) "+${s.climbM.toInt()}M" else "--"
        val peakStr = if (s.peakAltM >= 1f) "${s.peakAltM.toInt()}M" else "--"
        val paceStr = formatPace(s.distanceKm, s.elapsedSec).uppercase(Locale.US)
        val badge = rideCardBadge(s).uppercase(Locale.US)
        val stats = listOf(
            Triple("DIST", String.format(Locale.US, "%.1f", s.distanceKm), "KM"),
            Triple("TOP SPD", "${s.maxSpeedKmh.toInt()}", "KM/H"),
            Triple("AVG SPD", "${s.avgSpeedKmh.toInt()}", "KM/H"),
            Triple("DURATION", durStr, "TIME"),
            Triple("CLIMB", climbStr, "ELEV"),
            Triple("PEAK ALT", peakStr, "ALT"),
        )

        if (isStory) {
            val badgePaint = monoPaint(okCol, 18f, 0.12f).apply { textAlign = Paint.Align.RIGHT }
            canvas.drawText("[ $badge ]", frameRect.right - 28f, titleY + 38f, badgePaint)

            val mapRect = RectF(frameRect.left + 28f, titleY + 72f, frameRect.right - 28f, 1080f)
            canvas.drawRoundRect(mapRect, 14f, 14f, Paint().apply { color = panelHex })
            canvas.drawRoundRect(mapRect, 14f, 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.6f; color = lineSoft })
            drawGlowingRouteWithFlags(canvas, mapRect, s.routePoints, warnCol, 1.05f)
            canvas.drawText("TRACE // VECTOR PLOT (${s.routePoints.size} PTS)", mapRect.left + 22f, mapRect.top + 36f, monoPaint(lineSoft, 16f))

            val gridTop = 1122f
            val colGap = 20f
            val rowGap = 20f
            val cellW = (frameRect.width() - 56f - colGap) / 2f
            val cellH = 148f
            stats.forEachIndexed { idx, (lbl, v, u) ->
                val col = idx % 2
                val row = idx / 2
                val r = RectF(frameRect.left + 28f + col * (cellW + colGap), gridTop + row * (cellH + rowGap), frameRect.left + 28f + col * (cellW + colGap) + cellW, gridTop + row * (cellH + rowGap) + cellH)
                canvas.drawRoundRect(r, 12f, 12f, Paint().apply { color = panelHex })
                canvas.drawRoundRect(r, 12f, 12f, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.4f; color = if (idx == 0) warnCol else lineSoft })
                canvas.drawText(lbl, r.left + 24f, r.top + 36f, monoPaint(lineSoft, 18f))
                canvas.drawText(v, r.left + 24f, r.top + 104f, monoPaint(if (idx == 0) warnCol else if (idx == 2) okCol else lineCol, 50f, 0.02f))
                canvas.drawText(u, r.right - 22f, r.top + 104f, monoPaint(lineSoft, 18f).apply { textAlign = Paint.Align.RIGHT })
            }
            val stripY = gridTop + 3 * (cellH + rowGap) + 22f
            canvas.drawText("PACE $paceStr  •  POINTS ${s.routePoints.size}  •  BIKE ${s.bikeName.ifBlank { "REDLINE" }.uppercase(Locale.US).take(18)}", w / 2f, stripY, monoPaint(lineSoft, 17f, 0.09f).apply { textAlign = Paint.Align.CENTER })
            canvas.drawText("REDLINE OS  •  HORIZON BLUEPRINT SCHEMATIC  •  RIDE SAFE", w / 2f, frameRect.bottom - 42f, monoPaint(lineSoft, 18f, 0.14f).apply { textAlign = Paint.Align.CENTER })
        } else {
            val badgePaint = monoPaint(okCol, 14f, 0.1f).apply { textAlign = Paint.Align.RIGHT }
            canvas.drawText("[ $badge ]", frameRect.right - 28f, titleY + 20f, badgePaint)

            val leftW = 486f
            val colGap = 10f
            val rowGap = 10f
            val cellW = (leftW - colGap) / 2f
            val cellH = 108f
            stats.forEachIndexed { idx, (lbl, v, u) ->
                val col = idx % 2
                val row = idx / 2
                val r = RectF(frameRect.left + 28f + col * (cellW + colGap), titleY + 44f + row * (cellH + rowGap), frameRect.left + 28f + col * (cellW + colGap) + cellW, titleY + 44f + row * (cellH + rowGap) + cellH)
                canvas.drawRoundRect(r, 10f, 10f, Paint().apply { color = panelHex })
                canvas.drawRoundRect(r, 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.4f; color = if (idx == 0) warnCol else lineSoft })
                canvas.drawText(lbl, r.left + 14f, r.top + 24f, monoPaint(lineSoft, 12.5f))
                canvas.drawText(v, r.left + 14f, r.top + 66f, monoPaint(if (idx == 0) warnCol else if (idx == 2) okCol else lineCol, 28f, 0.02f))
                canvas.drawText(u, r.right - 12f, r.top + 66f, monoPaint(lineSoft, 11.5f).apply { textAlign = Paint.Align.RIGHT })
            }
            val mapRect = RectF(frameRect.left + 530f, titleY + 44f, frameRect.right - 28f, titleY + 44f + 3 * cellH + 2 * rowGap)
            canvas.drawRoundRect(mapRect, 12f, 12f, Paint().apply { color = panelHex })
            canvas.drawRoundRect(mapRect, 12f, 12f, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.4f; color = lineSoft })
            drawGlowingRouteWithFlags(canvas, mapRect, s.routePoints, warnCol, 0.85f)
            canvas.drawText("VECTOR // ${s.routePoints.size} PTS", mapRect.left + 16f, mapRect.top + 28f, monoPaint(lineSoft, 13f))
            canvas.drawText("PACE $paceStr  •  ELEV $climbStr  •  PEAK $peakStr  •  HORIZON BLUEPRINT OS", frameRect.left + 28f, frameRect.bottom - 20f, monoPaint(lineSoft, 12.5f, 0.09f))
        }

        return bmp
    }

    private fun renderStoryBitmap(s: RideShareSummary, accent: Int): Bitmap {
        val w = 1080
        val h = 1920
        val bmp = createBitmap(w, h)
        val canvas = Canvas(bmp)

        drawAtmosphericBackground(canvas, w.toFloat(), h.toFloat(), accent)

        val outerRect = RectF(52f, 84f, w - 52f, h - 84f)
        drawOuterCardShell(canvas, outerRect, accent, radius = 44f)

        val dateStr = formatDate(s.startedAtMs)
        val riderLine = buildString {
            if (s.riderName.isNotBlank() && s.riderName != "Rider") append("${s.riderName}  •  ")
            append(s.bikeName.ifBlank { "RedLine OS" })
        }

        // Top Eyebrow & Pill Date
        val eyebrowPaint = makeBoldPaint(accent, 26f, letterSpacing = 0.18f)
        canvas.drawText("REDLINE OS  •  TELEMETRY DEBRIEF", 104f, 174f, eyebrowPaint)

        val datePaint = makePaint("#94A3B8".toColorInt(), 24f).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText(dateStr, w - 104f, 174f, datePaint)

        // Ride Title & Rider/Bike Metadata
        val titlePaint = makeBoldPaint(Color.WHITE, 64f)
        canvas.drawText(s.title.take(18), 104f, 258f, titlePaint)
        val subPaint = makePaint("#CBD5E1".toColorInt(), 30f)
        canvas.drawText(riderLine.take(30), 104f, 306f, subPaint)

        // Hero Tactical Map Frame (tall dramatic Instagram Story center)
        val mapRect = RectF(96f, 358f, w - 96f, 1088f)
        drawTacticalMapPanel(canvas, mapRect, s.routePoints, accent, badgeScale = 1.15f)

        val durStr = formatDuration(s.elapsedSec)
        val climbStr = if (s.climbM >= 1f) "+${s.climbM.toInt()} m" else "—"
        val peakAltStr = if (s.peakAltM >= 1f) "${s.peakAltM.toInt()} m" else "—"
        val paceStr = formatPace(s.distanceKm, s.elapsedSec)
        val badge = rideCardBadge(s)

        val badgePaint = makeBoldPaint("#F59E0B".toColorInt(), 22f, letterSpacing = 0.12f).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText(badge.uppercase(Locale.US), w - 104f, 306f, badgePaint)

        val tiles = listOf(
            Triple("DISTANCE", String.format(Locale.US, "%.1f", s.distanceKm), "KM"),
            Triple("MAX SPEED", "${s.maxSpeedKmh.toInt()}", "KM/H"),
            Triple("AVG SPEED", "${s.avgSpeedKmh.toInt()}", "KM/H"),
            Triple("DURATION", durStr, "TIME"),
            Triple("ELEV GAIN", climbStr, "CLIMB"),
            Triple("PEAK ALT", peakAltStr, "ALT"),
        )
        val gridTop = 1132f
        val colGap = 24f
        val rowGap = 22f
        val tileW = (w - 192f - colGap) / 2f
        val tileH = 148f

        tiles.forEachIndexed { idx, (label, value, unit) ->
            val col = idx % 2
            val row = idx / 2
            val left = 96f + (col * (tileW + colGap))
            val top = gridTop + (row * (tileH + rowGap))
            drawStatTile(
                canvas = canvas,
                rect = RectF(left, top, left + tileW, top + tileH),
                label = label,
                value = value,
                unit = unit,
                highlightColor = if (idx == 0) accent else Color.WHITE,
                valueSize = 54f,
            )
        }

        val metaLine = makePaint("#94A3B8".toColorInt(), 23f).apply {
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.08f
        }
        canvas.drawText("PACE: $paceStr   •   ${s.routePoints.size} GPS PTS   •   ${s.bikeName.ifBlank { "REDLINE OS" }}", w / 2f, 1656f, metaLine)

        drawPillFooter(
            canvas = canvas,
            left = 96f,
            right = w - 96f,
            centerY = 1718f,
            distanceKm = s.distanceKm,
            avgSpeedKmh = s.avgSpeedKmh,
            accent = accent,
            compact = false,
        )

        val brandFooter = makePaint("#64748B".toColorInt(), 24f).apply {
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.14f
        }
        canvas.drawText("REDLINE OS  •  TRACK  •  NAVIGATE  •  RIDE SAFE", w / 2f, 1796f, brandFooter)

        return bmp
    }

    private fun renderLandscapeBitmap(s: RideShareSummary, accent: Int): Bitmap {
        val w = 1080
        val h = 608
        val bmp = createBitmap(w, h)
        val canvas = Canvas(bmp)

        drawAtmosphericBackground(canvas, w.toFloat(), h.toFloat(), accent)

        val outerRect = RectF(28f, 28f, w - 28f, h - 28f)
        drawOuterCardShell(canvas, outerRect, accent, radius = 30f)

        val dateStr = formatDate(s.startedAtMs)
        val riderLine = buildString {
            if (s.riderName.isNotBlank() && s.riderName != "Rider") append("${s.riderName} • ")
            append(s.bikeName.ifBlank { "RedLine OS" })
            append(" • $dateStr")
        }

        canvas.drawText("REDLINE OS  •  ${rideCardBadge(s).uppercase(Locale.US)}", 66f, 84f, makeBoldPaint(accent, 19f, letterSpacing = 0.14f))
        canvas.drawText(s.title.take(22), 66f, 134f, makeBoldPaint(Color.WHITE, 40f))
        canvas.drawText(riderLine.take(44), 66f, 166f, makePaint("#94A3B8".toColorInt(), 18f))

        val durStr = formatDuration(s.elapsedSec)
        val climbStr = if (s.climbM >= 1f) "+${s.climbM.toInt()}m" else "—"
        val peakAltStr = if (s.peakAltM >= 1f) "${s.peakAltM.toInt()}m" else "—"
        val paceStr = formatPace(s.distanceKm, s.elapsedSec)
        val tiles = listOf(
            Triple("DISTANCE", String.format(Locale.US, "%.1f", s.distanceKm), "KM"),
            Triple("MAX SPEED", "${s.maxSpeedKmh.toInt()}", "KM/H"),
            Triple("AVG SPEED", "${s.avgSpeedKmh.toInt()}", "KM/H"),
            Triple("DURATION", durStr, "TIME"),
            Triple("ELEV GAIN", climbStr, "CLIMB"),
            Triple("PACE", paceStr, peakAltStr),
        )
        val colGap = 12f
        val rowGap = 11f
        val tileW = (476f - colGap) / 2f
        val tileH = 92f
        tiles.forEachIndexed { idx, (label, value, unit) ->
            val col = idx % 2
            val row = idx / 2
            val left = 66f + (col * (tileW + colGap))
            val top = 192f + (row * (tileH + rowGap))
            drawStatTile(
                canvas = canvas,
                rect = RectF(left, top, left + tileW, top + tileH),
                label = label,
                value = value,
                unit = unit,
                highlightColor = if (idx == 0) accent else Color.WHITE,
                valueSize = 29f,
            )
        }

        val mapRect = RectF(564f, 68f, w - 64f, h - 118f)
        drawTacticalMapPanel(canvas, mapRect, s.routePoints, accent, badgeScale = 0.88f)

        // Pill Footer across bottom of card
        drawPillFooter(
            canvas = canvas,
            left = 66f,
            right = w - 64f,
            centerY = h - 72f,
            distanceKm = s.distanceKm,
            avgSpeedKmh = s.avgSpeedKmh,
            accent = accent,
            compact = true,
        )

        return bmp
    }

    private fun drawAtmosphericBackground(canvas: Canvas, w: Float, h: Float, accent: Int) {
        val bgPaint = Paint().apply {
            shader = LinearGradient(
                0f, 0f, w, h,
                intArrayOf("#05060A".toColorInt(), "#0B0E17".toColorInt(), "#06070B".toColorInt()),
                null,
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, w, h, bgPaint)

        // Soft accent ambient glow top-left
        val glow1 = Paint().apply {
            shader = RadialGradient(
                w * 0.16f, h * 0.12f, w * 0.65f,
                intArrayOf(Color.argb(60, Color.red(accent), Color.green(accent), Color.blue(accent)), Color.TRANSPARENT),
                null,
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, w, h, glow1)

        // Subtle cool cyan ambient depth bottom-right
        val glow2 = Paint().apply {
            shader = RadialGradient(
                w * 0.88f, h * 0.82f, w * 0.60f,
                intArrayOf(Color.argb(44, 56, 189, 248), Color.TRANSPARENT),
                null,
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, w, h, glow2)
    }

    private fun drawOuterCardShell(canvas: Canvas, rect: RectF, accent: Int, radius: Float) {
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(226, 15, 18, 28)
        }
        canvas.drawRoundRect(rect, radius, radius, cardPaint)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
            shader = LinearGradient(
                rect.left, rect.top, rect.right, rect.bottom,
                intArrayOf(
                    Color.argb(145, 255, 255, 255),
                    Color.argb(40, 255, 255, 255),
                    Color.argb(120, Color.red(accent), Color.green(accent), Color.blue(accent)),
                ),
                null,
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRoundRect(rect, radius, radius, borderPaint)

        // Crisp top racing accent bar
        val barRect = RectF(rect.left + 84f, rect.top, rect.right - 84f, rect.top + 8f)
        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
        canvas.drawRoundRect(barRect, 4f, 4f, barPaint)
    }

    private fun drawStatTile(
        canvas: Canvas,
        rect: RectF,
        label: String,
        value: String,
        unit: String,
        highlightColor: Int,
        valueSize: Float,
    ) {
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(215, 22, 27, 40) }
        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.6f
            color = Color.argb(48, 255, 255, 255)
        }
        canvas.drawRoundRect(rect, 22f, 22f, bg)
        canvas.drawRoundRect(rect, 22f, 22f, border)

        val lblPaint = makeBoldPaint("#94A3B8".toColorInt(), if (valueSize > 44f) 21f else 15f, letterSpacing = 0.12f)
        val unitPaint = makeBoldPaint("#64748B".toColorInt(), if (valueSize > 44f) 18f else 13f, letterSpacing = 0.08f).apply {
            textAlign = Paint.Align.RIGHT
        }
        val valPaint = makeBoldPaint(highlightColor, valueSize)

        val padX = if (valueSize > 44f) 28f else 20f
        canvas.drawText(label, rect.left + padX, rect.top + (if (valueSize > 44f) 46f else 34f), lblPaint)
        canvas.drawText(unit, rect.right - padX, rect.top + (if (valueSize > 44f) 46f else 34f), unitPaint)
        canvas.drawText(value, rect.left + padX, rect.bottom - (if (valueSize > 44f) 34f else 24f), valPaint)
    }

    private fun drawTacticalMapPanel(
        canvas: Canvas,
        rect: RectF,
        rawPoints: List<Pair<Double, Double>>,
        accent: Int,
        badgeScale: Float,
    ) {
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(235, 8, 11, 18) }
        canvas.drawRoundRect(rect, 28f, 28f, bg)

        canvas.withSave {
            val clipPath = Path().apply { addRoundRect(rect, 28f, 28f, Path.Direction.CW) }
            clipPath(clipPath)

            // Subtle tactical dot grid
            val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(30, 148, 163, 184) }
            val step = 36f * badgeScale
            var gx = rect.left + step / 2f
            while (gx < rect.right) {
                var gy = rect.top + step / 2f
                while (gy < rect.bottom) {
                    drawCircle(gx, gy, 1.8f, dotPaint)
                    gy += step
                }
                gx += step
            }

            // Concentric radar rings centered behind the route trace
            val radarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 1.4f
                color = Color.argb(28, 56, 189, 248)
            }
            val minDim = minOf(rect.width(), rect.height())
            drawCircle(rect.centerX(), rect.centerY(), minDim * 0.22f, radarPaint)
            drawCircle(rect.centerX(), rect.centerY(), minDim * 0.36f, radarPaint)
            drawCircle(rect.centerX(), rect.centerY(), minDim * 0.50f, radarPaint)

            // Subtle crosshair axes
            val axisPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                strokeWidth = 1f
                color = Color.argb(22, 148, 163, 184)
            }
            drawLine(rect.left + 20f, rect.centerY(), rect.right - 20f, rect.centerY(), axisPaint)
            drawLine(rect.centerX(), rect.top + 20f, rect.centerX(), rect.bottom - 20f, axisPaint)

            // Minimalist Strava-style glowing route trace + START / FINISH flags
            drawGlowingRouteWithFlags(this, rect, rawPoints, accent, badgeScale)
        }

        // Outer subtle map border
        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.8f
            color = Color.argb(56, Color.red(accent), Color.green(accent), Color.blue(accent))
        }
        canvas.drawRoundRect(rect, 28f, 28f, border)

        // 4 Tactical Corner Bracket Reticles
        val bLen = 28f * badgeScale
        val bPad = 14f
        val reticle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4f
            strokeCap = Paint.Cap.ROUND
            color = accent
        }
        // Top-left
        canvas.drawLine(rect.left + bPad, rect.top + bPad, rect.left + bPad + bLen, rect.top + bPad, reticle)
        canvas.drawLine(rect.left + bPad, rect.top + bPad, rect.left + bPad, rect.top + bPad + bLen, reticle)
        // Top-right
        canvas.drawLine(rect.right - bPad, rect.top + bPad, rect.right - bPad - bLen, rect.top + bPad, reticle)
        canvas.drawLine(rect.right - bPad, rect.top + bPad, rect.right - bPad, rect.top + bPad + bLen, reticle)
        // Bottom-left
        canvas.drawLine(rect.left + bPad, rect.bottom - bPad, rect.left + bPad + bLen, rect.bottom - bPad, reticle)
        canvas.drawLine(rect.left + bPad, rect.bottom - bPad, rect.left + bPad, rect.bottom - bPad - bLen, reticle)
        // Bottom-right
        canvas.drawLine(rect.right - bPad, rect.bottom - bPad, rect.right - bPad - bLen, rect.bottom - bPad, reticle)
        canvas.drawLine(rect.right - bPad, rect.bottom - bPad, rect.right - bPad, rect.bottom - bPad - bLen, reticle)

        // Top-left eyebrow & bottom-right GPS point count tag
        canvas.drawText(
            "TRAVELLED ROUTE",
            rect.left + 32f,
            rect.top + (42f * badgeScale),
            makeBoldPaint("#CBD5E1".toColorInt(), 17f * badgeScale, letterSpacing = 0.14f),
        )
        if (rawPoints.size >= 2) {
            val ptsPaint = makeBoldPaint("#64748B".toColorInt(), 15f * badgeScale, letterSpacing = 0.08f).apply {
                textAlign = Paint.Align.RIGHT
            }
            canvas.drawText(
                "GPS • ${rawPoints.size} PTS",
                rect.right - 32f,
                rect.bottom - (26f * badgeScale),
                ptsPaint,
            )
        }
    }

    private fun drawGlowingRouteWithFlags(
        canvas: Canvas,
        rect: RectF,
        rawPoints: List<Pair<Double, Double>>,
        accent: Int,
        badgeScale: Float,
    ) {
        if (rawPoints.size < 2) {
            val emptyPaint = makePaint("#64748B".toColorInt(), 22f * badgeScale).apply {
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("No GPS trace recorded", rect.centerX(), rect.centerY() + 8f, emptyPaint)
            return
        }

        val pts = if (rawPoints.size <= MAX_ROUTE_PTS) {
            rawPoints
        } else {
            val stride = (rawPoints.size - 1).toFloat() / (MAX_ROUTE_PTS - 1).toFloat()
            List(MAX_ROUTE_PTS) { i -> rawPoints[(i * stride).toInt().coerceIn(0, rawPoints.lastIndex)] }
        }

        var minLat = Double.MAX_VALUE
        var maxLat = -Double.MAX_VALUE
        var minLng = Double.MAX_VALUE
        var maxLng = -Double.MAX_VALUE
        for ((lat, lng) in pts) {
            if (lat < minLat) minLat = lat
            if (lat > maxLat) maxLat = lat
            if (lng < minLng) minLng = lng
            if (lng > maxLng) maxLng = lng
        }

        val padX = 64f * badgeScale
        val padTop = 92f * badgeScale
        val padBottom = 74f * badgeScale
        val drawW = (rect.width() - (padX * 2f)).coerceAtLeast(16f)
        val drawH = (rect.height() - padTop - padBottom).coerceAtLeast(16f)
        val latSpan = (maxLat - minLat).coerceAtLeast(0.0001)
        val lngSpan = (maxLng - minLng).coerceAtLeast(0.0001)
        val scale = minOf(drawW / lngSpan.toFloat(), drawH / latSpan.toFloat())
        val offsetX = rect.left + padX + ((drawW - (lngSpan.toFloat() * scale)) / 2f)
        val offsetY = (drawH - (latSpan.toFloat() * scale)) / 2f

        fun toX(lng: Double) = offsetX + ((lng - minLng).toFloat() * scale)
        fun toY(lat: Double) = rect.bottom - padBottom - offsetY - ((lat - minLat).toFloat() * scale)

        val path = Path()
        pts.forEachIndexed { idx, (lat, lng) ->
            val x = toX(lng)
            val y = toY(lat)
            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }

        val outerGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 24f * badgeScale
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            color = Color.argb(66, Color.red(accent), Color.green(accent), Color.blue(accent))
        }
        val midGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 10f * badgeScale
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            color = accent
        }
        val coreLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3.6f * badgeScale
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            color = Color.WHITE
        }
        canvas.drawPath(path, outerGlow)
        canvas.drawPath(path, midGlow)
        canvas.drawPath(path, coreLine)

        // Start (emerald) & Finish (crimson) flag dots + mini pill badges
        val startX = toX(pts.first().second)
        val startY = toY(pts.first().first)
        val endX = toX(pts.last().second)
        val endY = toY(pts.last().first)

        drawEndpointFlag(canvas, rect, startX, startY, "START", Color.rgb(34, 197, 94), placeAbove = true, badgeScale)
        drawEndpointFlag(canvas, rect, endX, endY, "FINISH", Color.rgb(239, 68, 68), placeAbove = false, badgeScale)
    }

    private fun drawEndpointFlag(
        canvas: Canvas,
        bounds: RectF,
        cx: Float,
        cy: Float,
        label: String,
        color: Int,
        placeAbove: Boolean,
        badgeScale: Float,
    ) {
        val halo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = Color.argb(95, Color.red(color), Color.green(color), Color.blue(color))
        }
        val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
        val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            this.color = Color.WHITE
        }
        canvas.drawCircle(cx, cy, 14f * badgeScale, halo)
        canvas.drawCircle(cx, cy, 7.5f * badgeScale, dot)
        canvas.drawCircle(cx, cy, 7.5f * badgeScale, ring)

        val pillW = (if (label == "START") 82f else 90f) * badgeScale
        val pillH = 28f * badgeScale
        val rawLeft = cx - pillW / 2f
        val left = rawLeft.coerceIn(bounds.left + 20f, bounds.right - pillW - 20f)
        val rawTop = if (placeAbove) cy - pillH - (14f * badgeScale) else cy + (14f * badgeScale)
        val top = rawTop.coerceIn(bounds.top + 52f, bounds.bottom - pillH - 42f)
        val pillRect = RectF(left, top, left + pillW, top + pillH)

        val pillBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = Color.argb(230, 12, 16, 26)
        }
        val pillStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            this.color = color
        }
        canvas.drawRoundRect(pillRect, pillH / 2f, pillH / 2f, pillBg)
        canvas.drawRoundRect(pillRect, pillH / 2f, pillH / 2f, pillStroke)

        val txtPaint = makeBoldPaint(color, 13f * badgeScale, letterSpacing = 0.08f).apply {
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(label, pillRect.centerX(), pillRect.centerY() + (4.5f * badgeScale), txtPaint)
    }

    private fun drawPillFooter(
        canvas: Canvas,
        left: Float,
        right: Float,
        centerY: Float,
        distanceKm: Double,
        avgSpeedKmh: Float,
        accent: Int,
        compact: Boolean,
    ) {
        val h = if (compact) 46f else 68f
        val rect = RectF(left, centerY - h / 2f, right, centerY + h / 2f)
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(225, 22, 26, 38) }
        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.8f
            color = Color.argb(72, Color.red(accent), Color.green(accent), Color.blue(accent))
        }
        canvas.drawRoundRect(rect, h / 2f, h / 2f, bg)
        canvas.drawRoundRect(rect, h / 2f, h / 2f, border)

        val fontSize = if (compact) 18f else 25f
        val pad = if (compact) 26f else 38f
        val yText = centerY + (fontSize * 0.34f)
        val leftTxt = String.format(Locale.US, "DIST  %.1f KM", distanceKm)
        val rightTxt = String.format(Locale.US, "AVG  %.0f KM/H", avgSpeedKmh)
        val midTxt = if (compact) "REDLINE OS  •  RIDE SAFE" else "●  LOGGED LIVE"

        canvas.drawText(leftTxt, rect.left + pad, yText, makeBoldPaint(accent, fontSize, letterSpacing = 0.08f))
        canvas.drawText(
            midTxt,
            rect.centerX(),
            yText,
            makeBoldPaint("#64748B".toColorInt(), if (compact) 14f else 19f, letterSpacing = 0.12f).apply {
                textAlign = Paint.Align.CENTER
            },
        )
        canvas.drawText(
            rightTxt,
            rect.right - pad,
            yText,
            makeBoldPaint(Color.rgb(52, 211, 153), fontSize, letterSpacing = 0.08f).apply {
                textAlign = Paint.Align.RIGHT
            },
        )
    }

    private fun makePaint(color: Int, size: Float): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        textSize = size
    }

    private fun makeBoldPaint(color: Int, size: Float, letterSpacing: Float = 0f): Paint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            textSize = size
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            this.letterSpacing = letterSpacing
        }

    private fun formatDuration(sec: Long): String {
        val safe = sec.coerceAtLeast(0L)
        val hrs = safe / 3600L
        val mins = (safe % 3600L) / 60L
        val s = safe % 60L
        return if (hrs > 0L) String.format(Locale.US, "%dh %02dm", hrs, mins)
        else String.format(Locale.US, "%02d:%02d", mins, s)
    }

    private fun formatDate(epochMs: Long): String {
        val ts = if (epochMs > 0L) epochMs else System.currentTimeMillis()
        return SimpleDateFormat("dd MMM yyyy • HH:mm", Locale.US).format(Date(ts)).uppercase(Locale.US)
    }

    private fun formatPace(distanceKm: Double, elapsedSec: Long): String {
        if (distanceKm < 0.2 || elapsedSec <= 10L) return "--"
        val secPerKm = (elapsedSec / distanceKm).toLong().coerceIn(1L, 99 * 60L)
        return String.format(Locale.US, "%d:%02d/km", secPerKm / 60L, secPerKm % 60L)
    }

    private fun rideCardBadge(s: RideShareSummary): String = when {
        s.distanceKm >= 100.0 -> "Century Run"
        s.climbM >= 500f -> "Summit Run"
        s.distanceKm >= 40.0 -> "Long Haul"
        s.avgSpeedKmh >= 55f -> "Highway Run"
        s.distanceKm >= 10.0 -> "Road Cruiser"
        else -> "Quick Spin"
    }
}
