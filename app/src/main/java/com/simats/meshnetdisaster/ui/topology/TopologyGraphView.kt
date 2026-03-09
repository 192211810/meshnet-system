package com.simats.meshnetdisaster.ui.topology

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View
import com.simats.meshnetdisaster.data.entity.PeerEntity
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

class TopologyGraphView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private val peers: MutableList<PeerEntity> = mutableListOf()

    // connection line (connected)
    private val paintLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#4FC3F7") // bright blue
        strokeWidth = 5f
        style = Paint.Style.STROKE
    }

    // dashed line (seen but not connected)
    private val paintDashedLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#5C6B82")
        strokeWidth = 4f
        style = Paint.Style.STROKE
        pathEffect = DashPathEffect(floatArrayOf(16f, 12f), 0f)
    }

    // center node (this device)
    private val paintCenterNode = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF5252") // red
        style = Paint.Style.FILL
    }

    // connected peer
    private val paintConnectedNode = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#4CAF50") // green
        style = Paint.Style.FILL
    }

    // seen peer
    private val paintSeenNode = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#5C6B82") // gray blue
        style = Paint.Style.FILL
    }

    // text paint
    private val paintText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#EAF0FF")
        textSize = 30f
    }

    fun submitPeers(list: List<PeerEntity>) {
        peers.clear()
        peers.addAll(list.take(12))
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val cx = w / 2f
        val cy = h / 2f

        val centerRadius = min(w, h) * 0.08f

        // draw this device
        canvas.drawCircle(cx, cy, centerRadius, paintCenterNode)
        canvas.drawText("YOU", cx - 35f, cy + centerRadius + 40f, paintText)

        if (peers.isEmpty()) {
            paintText.alpha = 180
            canvas.drawText("No peers discovered", cx - 120f, cy - centerRadius - 30f, paintText)
            return
        }

        val ringRadius = min(w, h) * 0.33f
        val nodeRadius = min(w, h) * 0.06f

        val points = circlePoints(peers.size, cx, cy, ringRadius)

        peers.forEachIndexed { i, peer ->

            val pt = points[i]

            // draw connection line
            if (peer.isConnected) {
                canvas.drawLine(cx, cy, pt.x, pt.y, paintLine)
            } else {
                canvas.drawLine(cx, cy, pt.x, pt.y, paintDashedLine)
            }

            // draw node
            val paint = if (peer.isConnected) paintConnectedNode else paintSeenNode
            canvas.drawCircle(pt.x, pt.y, nodeRadius, paint)

            val label = peer.displayName.take(10)
                .ifBlank { peer.deviceId.takeLast(4) }

            canvas.drawText(
                label,
                pt.x - nodeRadius,
                pt.y + nodeRadius + 35f,
                paintText
            )
        }
    }

    private fun circlePoints(n: Int, cx: Float, cy: Float, r: Float): List<PointF> {
        val out = ArrayList<PointF>(n)
        val step = (2.0 * Math.PI) / n

        for (i in 0 until n) {
            val a = i * step - Math.PI / 2.0
            val x = (cx + r * cos(a)).toFloat()
            val y = (cy + r * sin(a)).toFloat()
            out.add(PointF(x, y))
        }

        return out
    }
}