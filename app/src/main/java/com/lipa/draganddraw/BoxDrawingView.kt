package com.lipa.draganddraw

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PointF
import android.os.Bundle
import android.os.Parcelable
import android.util.AttributeSet
import android.util.Log
import android.view.MotionEvent
import android.view.View
import kotlin.math.atan2

private const val TAG = "BoxDrawingView"
private const val PARENT_STATE_KEY = "parent_state"
private const val BOX_STARTS_KEY = "box_starts"
private const val BOX_ENDS_KEY = "box_ends"
private const val BOX_ANGLES_KEY = "box_angles"

class BoxDrawingView(context: Context, attrs:
AttributeSet? = null) :
    View(context, attrs) {

    private var currentBox: Box? = null
    private val boxes = mutableListOf<Box>()

    private var primaryPointerId = MotionEvent.INVALID_POINTER_ID
    private var secondaryPointerId = MotionEvent.INVALID_POINTER_ID
    private var initialSecondaryPoint: PointF? = null

    private val boxPaint = Paint().apply {
        color = 0x22ff0000.toInt()
    }
    private val backgroundPaint = Paint().apply {
        color = 0xfff8efe0.toInt()
    }

    init {
        isFocusable = true
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
        updateAccessibilityDescription()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        updateAccessibilityDescription()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        var action = ""
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                action = "ACTION_DOWN"
                val index = event.actionIndex
                primaryPointerId = event.getPointerId(index)
                val current = PointF(event.getX(index), event.getY(index))

                currentBox = Box(current).also {
                    boxes.add(it)
                }
            }

            MotionEvent.ACTION_POINTER_DOWN -> {
                action = "ACTION_POINTER_DOWN"
                if (secondaryPointerId == MotionEvent.INVALID_POINTER_ID && currentBox != null) {
                    val index = event.actionIndex
                    secondaryPointerId = event.getPointerId(index)
                    initialSecondaryPoint = PointF(event.getX(index), event.getY(index))
                }
            }

            MotionEvent.ACTION_MOVE -> {
                action = "ACTION_MOVE"
                if (primaryPointerId != MotionEvent.INVALID_POINTER_ID) {
                    val primaryIndex = event.findPointerIndex(primaryPointerId)
                    if (primaryIndex != -1) {
                        val current = PointF(event.getX(primaryIndex), event.getY(primaryIndex))
                        updateCurrentBox(current)
                    }
                }

                if (secondaryPointerId != MotionEvent.INVALID_POINTER_ID) {
                    val secondaryIndex = event.findPointerIndex(secondaryPointerId)
                    val box = currentBox
                    val initPoint = initialSecondaryPoint

                    if (secondaryIndex != -1 && box != null && initPoint != null) {
                        val currentSecondary = PointF(event.getX(secondaryIndex), event.getY(secondaryIndex))
                        val startAngle = atan2(
                            (initPoint.y - box.centerY).toDouble(),
                            (initPoint.x - box.centerX).toDouble()
                        )
                        val currentAngle = atan2(
                            (currentSecondary.y - box.centerY).toDouble(),
                            (currentSecondary.x - box.centerX).toDouble()
                        )
                        box.angle = Math.toDegrees(currentAngle - startAngle).toFloat()
                    }
                }
                invalidate()
            }

            MotionEvent.ACTION_POINTER_UP -> {
                action = "ACTION_POINTER_UP"
                val index = event.actionIndex
                val pointerId = event.getPointerId(index)
                if (pointerId == secondaryPointerId) {
                    secondaryPointerId = MotionEvent.INVALID_POINTER_ID
                    initialSecondaryPoint = null
                } else if (pointerId == primaryPointerId) {
                    primaryPointerId = MotionEvent.INVALID_POINTER_ID
                }
            }

            MotionEvent.ACTION_UP -> {
                action = "ACTION_UP"
                currentBox = null
                primaryPointerId = MotionEvent.INVALID_POINTER_ID
                secondaryPointerId = MotionEvent.INVALID_POINTER_ID
                initialSecondaryPoint = null
                updateAccessibilityDescription()
            }

            MotionEvent.ACTION_CANCEL -> {
                action = "ACTION_CANCEL"
                currentBox = null
                primaryPointerId = MotionEvent.INVALID_POINTER_ID
                secondaryPointerId = MotionEvent.INVALID_POINTER_ID
                initialSecondaryPoint = null
                updateAccessibilityDescription()
            }
        }

        Log.i(TAG, "$action at x=${event.x}, y=${event.y}")

        return true
    }

    private fun updateCurrentBox(current: PointF) {
        currentBox?.let {
            it.end = current
            invalidate()
        }
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawPaint(backgroundPaint)

        for (box in boxes) {
            canvas.save()
            canvas.rotate(box.angle, box.centerX, box.centerY)
            canvas.drawRect(box.left, box.top, box.right, box.bottom, boxPaint)
            canvas.restore()
        }
    }

    private fun updateAccessibilityDescription() {
        if (boxes.isEmpty()) {
            contentDescription = context.getString(R.string.canvas_empty_description)
            return
        }

        val viewArea = width * height
        var coveredArea = 0f

        if (viewArea > 0) {
            for (box in boxes) {
                val boxWidth = box.right - box.left
                val boxHeight = box.bottom - box.top
                coveredArea += boxWidth * boxHeight
            }
        }

        val percentage = if (viewArea > 0) {
            ((coveredArea / viewArea) * 100).toInt().coerceIn(0, 100)
        } else {
            0
        }

        contentDescription = resources.getQuantityString(
            R.plurals.canvas_summary_description,
            boxes.size,
            boxes.size,
            percentage
        )
    }

    override fun onSaveInstanceState(): Parcelable {
        val state = Bundle()
        state.putParcelable(PARENT_STATE_KEY, super.onSaveInstanceState())

        val starts = ArrayList<PointF>()
        val ends = ArrayList<PointF>()
        val angles = FloatArray(boxes.size)

        for (i in boxes.indices) {
            starts.add(boxes[i].start)
            ends.add(boxes[i].end)
            angles[i] = boxes[i].angle
        }

        state.putParcelableArrayList(BOX_STARTS_KEY, starts)
        state.putParcelableArrayList(BOX_ENDS_KEY, ends)
        state.putFloatArray(BOX_ANGLES_KEY, angles)

        return state
    }

    override fun onRestoreInstanceState(state: Parcelable?) {
        if (state is Bundle) {
            super.onRestoreInstanceState(state.getParcelable(PARENT_STATE_KEY))

            val starts = state.getParcelableArrayList<PointF>(BOX_STARTS_KEY)
            val ends = state.getParcelableArrayList<PointF>(BOX_ENDS_KEY)
            val angles = state.getFloatArray(BOX_ANGLES_KEY)

            if (starts != null && ends != null && angles != null) {
                boxes.clear()
                for (i in starts.indices) {
                    val box = Box(starts[i]).apply {
                        end = ends[i]
                        angle = angles[i]
                    }
                    boxes.add(box)
                }
                updateAccessibilityDescription()
            }
        } else {
            super.onRestoreInstanceState(state)
        }
    }
}