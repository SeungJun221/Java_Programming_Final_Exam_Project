package edu.kmu.campustaxi

import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import kotlin.math.roundToInt

class VehicleApproachOverlay(context: Context, attrs: AttributeSet?) : View(context, attrs) {
    private val density = resources.displayMetrics.density
    private val taxi = ContextCompat.getDrawable(context, R.drawable.ic_taxi_on_map)
    private val routePath = Path()
    private val routePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xff8c5d1b.toInt()
        style = Paint.Style.STROKE
        strokeWidth = 3 * density
        strokeCap = Paint.Cap.ROUND
        pathEffect = DashPathEffect(floatArrayOf(6 * density, 5 * density), 0f)
    }
    private var map: MapLibreMap? = null
    private var position: LatLng? = null
    private var route = emptyList<LatLng>()
    private val cameraListener = MapLibreMap.OnCameraMoveListener {
        if (position != null) invalidate()
    }

    fun setMap(map: MapLibreMap?) {
        this.map?.removeOnCameraMoveListener(cameraListener)
        this.map = map
        map?.addOnCameraMoveListener(cameraListener)
        invalidate()
    }

    fun showVehicle(position: LatLng?, route: List<LatLng>) {
        this.position = position
        this.route = route
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val position = position ?: return
        val projection = map?.projection ?: return
        routePath.rewind()
        route.forEachIndexed { index, waypoint ->
            val screen = projection.toScreenLocation(waypoint)
            if (index == 0) routePath.moveTo(screen.x, screen.y) else routePath.lineTo(screen.x, screen.y)
        }
        canvas.drawPath(routePath, routePaint)

        val taxi = taxi ?: return
        val screen = projection.toScreenLocation(position)
        val x = screen.x.roundToInt()
        val y = screen.y.roundToInt()
        val half = taxi.intrinsicWidth / 2
        taxi.setBounds(x - half, y - half, x + half, y + half)
        taxi.draw(canvas)
    }
}
