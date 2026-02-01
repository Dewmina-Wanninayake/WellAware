package com.example.wellaware_the_app

import android.content.Context
import android.graphics.*
import android.graphics.drawable.Drawable
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat

class WaterBottleView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val waterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = ContextCompat.getColor(context, R.color.Tertiary) // Tertiary color for water
    }
    private val waterPath = Path()
    private var bottleOutlineDrawable: Drawable? = null

    // Bitmap and Canvas for the actual bottle shape (the mask)
    private var bottleShapeBitmap: Bitmap? = null
    private var bottleShapeCanvas: Canvas? = null
    private val bottleShapePaint = Paint(Paint.ANTI_ALIAS_FLAG)

    var fillPercentage: Float = 0.0f
        set(value) {
            field = value.coerceIn(0f, 1f)
            invalidate()
        }

    init {
        // Load the drawable (e.g., ic_water_bottle_outline)
        bottleOutlineDrawable = ContextCompat.getDrawable(context, R.drawable.ic_water_bottle_outline)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)

        if (w > 0 && h > 0) {
            // Set bounds for the drawable
            bottleOutlineDrawable?.setBounds(0, 0, w, h)

            // 1. Create a bitmap that contains *only the solid fill* of the bottle shape.
            bottleShapeBitmap?.recycle()
            // We use ARGB_8888 for high quality if the drawable contains color/transparency
            bottleShapeBitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            bottleShapeCanvas = Canvas(bottleShapeBitmap!!)

            // Draw the drawable to the temporary canvas/bitmap.
            // This captures the exact shape of your bottle image.
            bottleOutlineDrawable?.draw(bottleShapeCanvas!!)
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val w = width.toFloat()
        val h = height.toFloat()

        // 1. Draw the bottle outline image first
        bottleOutlineDrawable?.draw(canvas)

        // 2. Prepare the water layer
        if (fillPercentage > 0 && bottleShapeBitmap != null) {

            val fillHeight = h * fillPercentage
            val waterLevelY = h - fillHeight


            canvas.saveLayer(0f, 0f, w, h, null) // Start a new drawing layer


            waterPath.reset()
            waterPath.addRect(0f, waterLevelY, w, h, Path.Direction.CW)
            canvas.drawPath(waterPath, waterPaint)


            bottleShapePaint.xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
            canvas.drawBitmap(bottleShapeBitmap!!, 0f, 0f, bottleShapePaint)


            bottleShapePaint.xfermode = null
            canvas.restore()
        }
    }
}