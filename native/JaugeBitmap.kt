package com.lunikapp.manette_batterie

import android.graphics.*

object JaugeBitmap {
    fun creer(niveau: Int): Bitmap {
        val t = 200
        val bmp = Bitmap.createBitmap(t, t, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val r = RectF(16f, 16f, t - 16f, t - 16f)
        val piste = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 18f
            strokeCap = Paint.Cap.ROUND
            color = 0x1AFFFFFF
        }
        c.drawArc(r, 0f, 360f, false, piste)
        if (niveau >= 0) {
            val v = niveau / 100f
            val couleur = when {
                v > 0.5f -> 0xFF4ADE80.toInt()
                v > 0.2f -> 0xFFFBBF24.toInt()
                else -> 0xFFF87171.toInt()
            }
            val arc = Paint(piste).apply { color = couleur }
            c.drawArc(r, -90f, 360f * v, false, arc)
        }
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
            textSize = 56f
        }
        c.drawText(if (niveau >= 0) "$niveau%" else "-", t / 2f, t / 2f + 20f, p)
        return bmp
    }
}
