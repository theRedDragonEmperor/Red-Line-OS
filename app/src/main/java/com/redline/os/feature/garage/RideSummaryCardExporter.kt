package com.redline.os.feature.garage

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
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
    val maxLeanDeg: Float,
    val accentHex: Long = 0xFFFF2A2A
)

/**
 * Renders a dark Tactical Motorsport ride summary PNG (1080x608)
 * and opens Android's native Share Sheet (WhatsApp / Instagram / etc.) via FileProvider.
 */
object RideSummaryCardExporter {

    fun shareRideCard(context: Context, summary: RideShareSummary): Boolean {
        val bmp = renderBitmap(summary)
        val dir = File(context.cacheDir, "shares").apply { mkdirs() }
        val file = File(dir, "redline_ride_summary.png")
        runCatching {
            file.outputStream().use { out ->
                bmp.compress(Bitmap.CompressFormat.PNG, 95, out)
            }
        }.onFailure { return false }

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(
                Intent.EXTRA_TEXT,
                "RedLine OS • ${summary.title} (${String.format(Locale.US, "%.1f km", summary.distanceKm)})"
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
            (s.accentHex and 0xFF).toInt()
        )

        // Obsidian background + subtle border
        canvas.drawColor(Color.parseColor("#070709"))
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#121217") }
        canvas.drawRoundRect(RectF(40f, 40f, w - 40f, h - 40f), 28f, 28f, cardPaint)
        val accentBar = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
        canvas.drawRoundRect(RectF(40f, 40f, w - 40f, 54f), 8f, 8f, accentBar)

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent
            textSize = 24f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.16f
        }
        canvas.drawText("REDLINE OS  •  RIDE SUMMARY", 86f, 120f, labelPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 52f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(s.title.take(26), 86f, 195f, titlePaint)

        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#9CA3AF")
            textSize = 26f
        }
        canvas.drawText(s.bikeName, 86f, 240f, subPaint)

        val stats = listOf(
            "DISTANCE" to String.format(Locale.US, "%.1f km", s.distanceKm),
            "MAX SPEED" to "${s.maxSpeedKmh.toInt()} km/h",
            "MAX LEAN" to "${s.maxLeanDeg.toInt()}°"
        )
        val statLbl = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#9CA3AF")
            textSize = 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val statVal = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 48f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        stats.forEachIndexed { idx, (k, v) ->
            val x = 86f + idx * 315f
            val box = RectF(x - 16f, 310f, x + 275f, 470f)
            val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1A1A22") }
            canvas.drawRoundRect(box, 20f, 20f, boxPaint)
            canvas.drawText(k, x + 10f, 365f, statLbl)
            canvas.drawText(v, x + 10f, 430f, statVal)
        }

        canvas.drawText("Track • Navigate • Ride Safe", 86f, 535f, subPaint)
        return bmp
    }
}
