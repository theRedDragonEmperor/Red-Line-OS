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
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(
                Intent.EXTRA_TEXT,
                "RedLine OS • ${summary.title} (${String.format(Locale.US, "%.1f km • avg %.0f km/h", summary.distanceKm, summary.avgSpeedKmh)})",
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
        return when (s.format) {
            RideCardFormat.STORY_9_16 -> renderStoryBitmap(s, accent)
            RideCardFormat.LANDSCAPE_16_9 -> renderLandscapeBitmap(s, accent)
        }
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
        canvas.drawText(riderLine.take(36), 104f, 306f, subPaint)

        // Hero Tactical Map Frame (tall dramatic Instagram Story center)
        val mapRect = RectF(96f, 358f, w - 96f, 1088f)
        drawTacticalMapPanel(canvas, mapRect, s.routePoints, accent, badgeScale = 1.15f)

        // 2x3 Detailed Telemetry Grid (NO Peak Lean)
        val durStr = formatDuration(s.elapsedSec)
        val climbStr = if (s.climbM >= 1f) "+${s.climbM.toInt()} m" else "—"
        val peakAltStr = if (s.peakAltM >= 1f) "${s.peakAltM.toInt()} m" else "—"

        val tiles = listOf(
            Triple("DISTANCE", String.format(Locale.US, "%.1f", s.distanceKm), "KM"),
            Triple("MAX SPEED", "${s.maxSpeedKmh.toInt()}", "KM/H"),
            Triple("AVG SPEED", "${s.avgSpeedKmh.toInt()}", "KM/H"),
            Triple("DURATION", durStr, "TIME"),
            Triple("ELEV GAIN", climbStr, "CLIMB"),
            Triple("PEAK ALT", peakAltStr, "ALT"),
        )
        val gridTop = 1138f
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

        // Bottom Distance & Avg Speed Pill Footer
        drawPillFooter(
            canvas = canvas,
            left = 96f,
            right = w - 96f,
            centerY = 1712f,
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

        // Left Column: Header + 2x2 Detailed Stats (NO Peak Lean)
        canvas.drawText("REDLINE OS  •  DEBRIEF", 66f, 88f, makeBoldPaint(accent, 20f, letterSpacing = 0.16f))
        canvas.drawText(s.title.take(19), 66f, 144f, makeBoldPaint(Color.WHITE, 44f))
        canvas.drawText(riderLine.take(36), 66f, 178f, makePaint("#94A3B8".toColorInt(), 19f))

        val durStr = formatDuration(s.elapsedSec)
        val tiles = listOf(
            Triple("DISTANCE", String.format(Locale.US, "%.1f", s.distanceKm), "KM"),
            Triple("MAX SPEED", "${s.maxSpeedKmh.toInt()}", "KM/H"),
            Triple("AVG SPEED", "${s.avgSpeedKmh.toInt()}", "KM/H"),
            Triple("DURATION", durStr, if (s.climbM >= 1f) "+${s.climbM.toInt()}m" else "TIME"),
        )
        val colGap = 14f
        val rowGap = 14f
        val tileW = (470f - colGap) / 2f
        val tileH = 112f
        tiles.forEachIndexed { idx, (label, value, unit) ->
            val col = idx % 2
            val row = idx / 2
            val left = 66f + (col * (tileW + colGap))
            val top = 212f + (row * (tileH + rowGap))
            drawStatTile(
                canvas = canvas,
                rect = RectF(left, top, left + tileW, top + tileH),
                label = label,
                value = value,
                unit = unit,
                highlightColor = if (idx == 0) accent else Color.WHITE,
                valueSize = 36f,
            )
        }

        // Right Column: Tactical Radar Map Panel + START/FINISH Flags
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
}
