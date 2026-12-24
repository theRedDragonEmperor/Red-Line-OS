package com.redline.os.feature.garage

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import androidx.core.content.FileProvider
import java.io.File
import java.util.Locale

data class RideShareSummary(
    val title: String,
    val bikeName: String,
    val distanceKm: Double,
    val maxSpeedKmh: Float,
    val routePoints: List<Pair<Double, Double>> = emptyList(),
    val accentHex: Long = 0xFFFF2A2A,
)

/**
 * Renders a sleek Tactical Motorsport ride summary PNG (1080x608) featuring:
 * - Ride title, bike name & Distance / Max Speed telemetry (Peak Lean intentionally removed)
 * - Minimalist Strava-style glowing route outline with green Start & crimson Finish dots
 * Opens Android's native Share Sheet (WhatsApp / Instagram / etc.) via FileProvider.
 */
object RideSummaryCardExporter {

    private const val MAX_ROUTE_PTS = 160

    fun shareRideCard(context: Context, summary: RideShareSummary): Boolean {
        val bmp = renderBitmap(summary)
        val dir = File(context.cacheDir, "shares").apply { mkdirs() }
        val file = File(dir, "redline_ride_summary.png")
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
                "RedLine OS • ${summary.title} (${String.format(Locale.US, "%.1f km", summary.distanceKm)})",
            )
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(shareIntent, "Share Ride Card")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { context.startActivity(chooser); true }.getOrDefault(false)
    }

    private fun renderBitmap(s: RideShareSummary): Bitmap {
        val w = 1080
        val h = 608
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val accent = Color.rgb(
            ((s.accentHex shr 16) and 0xFF).toInt(),
            ((s.accentHex shr 8) and 0xFF).toInt(),
            (s.accentHex and 0xFF).toInt(),
        )

        // Obsidian card base + top accent bar
        canvas.drawColor(Color.parseColor("#070709"))
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#11131A") }
        canvas.drawRoundRect(RectF(36f, 36f, w - 36f, h - 36f), 28f, 28f, cardPaint)
        val cardStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = Color.argb(48, 255, 255, 255)
        }
        canvas.drawRoundRect(RectF(36f, 36f, w - 36f, h - 36f), 28f, 28f, cardStroke)
        val accentBar = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
        canvas.drawRoundRect(RectF(36f, 36f, w - 36f, 48f), 8f, 8f, accentBar)

        // Left Column: Title, Bike & 2 Clean Stats (Distance + Max Speed — Peak Lean removed)
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent
            textSize = 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.16f
        }
        canvas.drawText("REDLINE OS  •  RIDE SUMMARY", 82f, 112f, labelPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 46f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(s.title.take(20), 82f, 178f, titlePaint)

        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#9CA3AF")
            textSize = 24f
        }
        canvas.drawText(s.bikeName.take(30), 82f, 218f, subPaint)

        val statLbl = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#9CA3AF")
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.10f
        }
        val statVal = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 48f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#191C26") }

        val stats = listOf(
            "DISTANCE" to String.format(Locale.US, "%.1f km", s.distanceKm),
            "MAX SPEED" to "${s.maxSpeedKmh.toInt()} km/h",
        )
        stats.forEachIndexed { idx, (k, v) ->
            val top = 266f + idx * 124f
            canvas.drawRoundRect(RectF(82f, top, 515f, top + 106f), 18f, 18f, boxPaint)
            canvas.drawText(k, 112f, top + 38f, statLbl)
            canvas.drawText(v, 112f, top + 84f, statVal)
        }

        // Right Column: Minimalist Strava-Style Glowing Route Outline
        val mapRect = RectF(552f, 88f, w - 76f, h - 98f)
        val mapBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0B0D13") }
        canvas.drawRoundRect(mapRect, 22f, 22f, mapBgPaint)
        val mapBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = Color.argb(60, Color.red(accent), Color.green(accent), Color.blue(accent))
        }
        canvas.drawRoundRect(mapRect, 22f, 22f, mapBorder)

        val routeBadgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#94A3B8")
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.14f
        }
        canvas.drawText("TRAVELLED ROUTE", mapRect.left + 26f, mapRect.top + 38f, routeBadgePaint)

        drawMinimalGlowingRoute(canvas, mapRect, s.routePoints, accent)

        canvas.drawText("Track • Navigate • Ride Safe", 82f, h - 62f, subPaint)
        return bmp
    }

    private fun drawMinimalGlowingRoute(
        canvas: Canvas,
        rect: RectF,
        rawPoints: List<Pair<Double, Double>>,
        accent: Int,
    ) {
        if (rawPoints.size < 2) {
            val emptyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#64748B")
                textSize = 22f
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("No GPS trace recorded", rect.centerX(), rect.centerY() + 12f, emptyPaint)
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

        val padX = 48f
        val padTop = 74f
        val padBottom = 46f
        val drawW = (rect.width() - padX * 2f).coerceAtLeast(10f)
        val drawH = (rect.height() - padTop - padBottom).coerceAtLeast(10f)
        val latSpan = (maxLat - minLat).coerceAtLeast(0.0001)
        val lngSpan = (maxLng - minLng).coerceAtLeast(0.0001)
        val scale = minOf(drawW / lngSpan.toFloat(), drawH / latSpan.toFloat())
        val offsetX = rect.left + padX + (drawW - (lngSpan.toFloat() * scale)) / 2f
        val offsetY = (drawH - (latSpan.toFloat() * scale)) / 2f

        fun toX(lng: Double) = offsetX + ((lng - minLng).toFloat() * scale)
        fun toY(lat: Double) = rect.bottom - padBottom - offsetY - ((lat - minLat).toFloat() * scale)

        val path = Path()
        pts.forEachIndexed { idx, (lat, lng) ->
            val x = toX(lng)
            val y = toY(lat)
            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }

        // Soft wide outer glow + medium accent stroke + crisp bright white inner core
        val outerGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 22f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            color = Color.argb(62, Color.red(accent), Color.green(accent), Color.blue(accent))
        }
        val midGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 10f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            color = accent
        }
        val coreLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3.5f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            color = Color.WHITE
        }
        canvas.drawPath(path, outerGlow)
        canvas.drawPath(path, midGlow)
        canvas.drawPath(path, coreLine)

        // Start (emerald green) & Finish (crimson red) endpoint dots
        val startX = toX(pts.first().second)
        val startY = toY(pts.first().first)
        val endX = toX(pts.last().second)
        val endY = toY(pts.last().first)

        val haloStart = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(95, 34, 197, 94) }
        val dotStart = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(34, 197, 94) }
        val haloEnd = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(95, 239, 68, 68) }
        val dotEnd = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(239, 68, 68) }
        val ringWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = Color.WHITE
        }

        canvas.drawCircle(startX, startY, 15f, haloStart)
        canvas.drawCircle(startX, startY, 8.5f, dotStart)
        canvas.drawCircle(startX, startY, 8.5f, ringWhite)

        canvas.drawCircle(endX, endY, 15f, haloEnd)
        canvas.drawCircle(endX, endY, 8.5f, dotEnd)
        canvas.drawCircle(endX, endY, 8.5f, ringWhite)
    }
}
