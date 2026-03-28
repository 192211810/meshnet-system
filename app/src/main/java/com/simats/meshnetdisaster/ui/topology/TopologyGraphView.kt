package com.simats.meshnetdisaster.ui.topology

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import com.simats.meshnetdisaster.data.entity.PeerEntity
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

class TopologyGraphView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private val peers: MutableList<PeerEntity> = mutableListOf()
    private var pulsePhase: Float = 0f

    private val pulseAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 2200L
        repeatCount = ValueAnimator.INFINITE
        interpolator = LinearInterpolator()
        addUpdateListener {
            pulsePhase = it.animatedValue as Float
            invalidate()
        }
    }

    // Background grid / geometry
    private val paintGrid = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#15253B")
        strokeWidth = 1.4f
        style = Paint.Style.STROKE
    }

    private val paintOrbit = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#1E3553")
        strokeWidth = 1.8f
        style = Paint.Style.STROKE
    }

    // Line glow
    private val paintLineGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#334FC3F7")
        strokeWidth = 10f
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        maskFilter = BlurMaskFilter(12f, BlurMaskFilter.Blur.NORMAL)
    }

    // Connected line
    private val paintLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#6ED8FF")
        strokeWidth = 4.5f
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    // Seen-only dashed line
    private val paintDashedLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#40506B")
        strokeWidth = 3f
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        pathEffect = DashPathEffect(floatArrayOf(14f, 10f), 0f)
    }

    // Center glow
    private val paintCenterGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#66FF5A5F")
        style = Paint.Style.FILL
        maskFilter = BlurMaskFilter(28f, BlurMaskFilter.Blur.NORMAL)
    }

    // Center node
    private val paintCenterNode = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF5A5F")
        style = Paint.Style.FILL
    }

    // Connected glow
    private val paintConnectedGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#6656C271")
        style = Paint.Style.FILL
        maskFilter = BlurMaskFilter(22f, BlurMaskFilter.Blur.NORMAL)
    }

    // Connected node
    private val paintConnectedNode = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#56C271")
        style = Paint.Style.FILL
    }

    // Seen node
    private val paintSeenNode = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#5C6B82")
        style = Paint.Style.FILL
    }

    private val paintConnectedRing = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#A7DFFFE9")
        strokeWidth = 2.5f
        style = Paint.Style.STROKE
    }

    private val paintSignalDot = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#A8E8FF")
        style = Paint.Style.FILL
    }

    private val paintText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#EAF0FF")
        textSize = 28f
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    private val paintSubText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#9FB0CF")
        textSize = 21f
        textAlign = Paint.Align.CENTER
    }

    fun submitPeers(list: List<PeerEntity>) {
        peers.clear()
        peers.addAll(list.take(12))
        invalidate()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (!pulseAnimator.isStarted) pulseAnimator.start()
    }

    override fun onDetachedFromWindow() {
        pulseAnimator.cancel()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val cx = w / 2f
        val cy = h / 2f
        val minSide = min(w, h)

        val centerRadius = minSide * 0.09f
        val nodeRadius = minSide * 0.05f
        val pulse = 1f + (0.08f * kotlin.math.sin((pulsePhase * 2f * Math.PI)).toFloat())

        drawBackgroundGeometry(canvas, w, h, cx, cy)

        // YOU node
        canvas.drawCircle(cx, cy, centerRadius * 1.45f * pulse, paintCenterGlow)
        canvas.drawCircle(cx, cy, centerRadius, paintCenterNode)
        canvas.drawText("YOU", cx, cy + centerRadius + 42f, paintText)

        if (peers.isEmpty()) {
            canvas.drawText("No peers discovered", cx, cy - 10f, paintText)
            canvas.drawText("Scan nearby devices to build the mesh", cx, cy + 28f, paintSubText)
            return
        }

        val connectedPeers = peers.filter { it.isConnected }
        val seenPeers = peers.filter { !it.isConnected }

        val connectedRadius = minSide * 0.28f
        val seenRadius = minSide * 0.39f

        // Orbit rings
        canvas.drawCircle(cx, cy, connectedRadius, paintOrbit)
        if (seenPeers.isNotEmpty()) {
            canvas.drawCircle(cx, cy, seenRadius, paintOrbit)
        }

        val connectedPoints = circlePoints(connectedPeers.size, cx, cy, connectedRadius)
        val seenPoints = circlePoints(
            seenPeers.size,
            cx,
            cy,
            seenRadius,
            startAngleOffset = Math.PI / 6.0
        )

        connectedPeers.forEachIndexed { index, peer ->
            val p = connectedPoints[index]
            drawPeerNode(
                canvas = canvas,
                centerX = cx,
                centerY = cy,
                x = p.x,
                y = p.y,
                radius = nodeRadius,
                peer = peer,
                connected = true
            )
        }

        seenPeers.forEachIndexed { index, peer ->
            val p = seenPoints[index]
            drawPeerNode(
                canvas = canvas,
                centerX = cx,
                centerY = cy,
                x = p.x,
                y = p.y,
                radius = nodeRadius * 0.92f,
                peer = peer,
                connected = false
            )
        }
    }

    private fun drawBackgroundGeometry(
        canvas: Canvas,
        w: Float,
        h: Float,
        cx: Float,
        cy: Float
    ) {
        val step = 44f

        // faint grid
        var x = 0f
        while (x <= w) {
            canvas.drawLine(x, 0f, x, h, paintGrid)
            x += step
        }

        var y = 0f
        while (y <= h) {
            canvas.drawLine(0f, y, w, y, paintGrid)
            y += step
        }

        // crosshair lines
        canvas.drawLine(cx, 0f, cx, h, paintGrid)
        canvas.drawLine(0f, cy, w, cy, paintGrid)

        // faint diagonal tech lines
        canvas.drawLine(cx - 180f, cy - 180f, cx + 180f, cy + 180f, paintGrid)
        canvas.drawLine(cx + 180f, cy - 180f, cx - 180f, cy + 180f, paintGrid)
    }

    private fun drawPeerNode(
        canvas: Canvas,
        centerX: Float,
        centerY: Float,
        x: Float,
        y: Float,
        radius: Float,
        peer: PeerEntity,
        connected: Boolean
    ) {
        if (connected) {
            canvas.drawLine(centerX, centerY, x, y, paintLineGlow)
            canvas.drawLine(centerX, centerY, x, y, paintLine)
            drawSignalDot(canvas, centerX, centerY, x, y)
            canvas.drawCircle(
                x,
                y,
                radius * 1.42f * (1f + 0.05f * kotlin.math.sin((pulsePhase * 2f * Math.PI)).toFloat()),
                paintConnectedGlow
            )
            canvas.drawCircle(x, y, radius, paintConnectedNode)
            canvas.drawCircle(x, y, radius + 6f, paintConnectedRing)
        } else {
            canvas.drawLine(centerX, centerY, x, y, paintDashedLine)
            canvas.drawCircle(x, y, radius, paintSeenNode)
        }

        val label = peer.displayName
            .ifBlank { peer.deviceId.takeLast(4) }
            .take(12)

        val shortNode = peer.nodeId?.take(6)

        canvas.drawText(label, x, y + radius + 34f, paintSubText)

        if (!shortNode.isNullOrBlank()) {
            canvas.drawText(shortNode, x, y + radius + 58f, paintSubText)
        }
    }

    private fun drawSignalDot(
        canvas: Canvas,
        sx: Float,
        sy: Float,
        ex: Float,
        ey: Float
    ) {
        val t = pulsePhase
        val x = sx + (ex - sx) * t
        val y = sy + (ey - sy) * t
        canvas.drawCircle(x, y, 4.8f, paintSignalDot)
    }

    private fun circlePoints(
        n: Int,
        cx: Float,
        cy: Float,
        r: Float,
        startAngleOffset: Double = 0.0
    ): List<PointF> {
        if (n <= 0) return emptyList()

        if (n == 1) {
            return listOf(PointF(cx, cy - r))
        }

        val out = ArrayList<PointF>(n)
        val step = (2.0 * Math.PI) / n

        for (i in 0 until n) {
            val a = i * step - Math.PI / 2.0 + startAngleOffset
            val x = (cx + r * cos(a)).toFloat()
            val y = (cy + r * sin(a)).toFloat()
            out.add(PointF(x, y))
        }

        return out
    }
}