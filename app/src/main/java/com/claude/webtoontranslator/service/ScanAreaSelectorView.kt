package com.claude.webtoontranslator.service

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Canvas
import android.view.MotionEvent
import android.view.View
import kotlin.math.max
import kotlin.math.min

    internal class ScanAreaSelectorView(
        context: android.content.Context
    ) : View(context) {

        var onSelectionComplete:
                ((Rect) -> Unit)? = null

        var onSelectionCancelled:
                (() -> Unit)? = null

        private val paint =
            Paint(Paint.ANTI_ALIAS_FLAG)

        private val borderPaint =
            Paint(Paint.ANTI_ALIAS_FLAG)

        private var startX = 0f
        private var startY = 0f

        private var currentX = 0f
        private var currentY = 0f

        private var selecting = false

        init {

            setBackgroundColor(
                Color.argb(
                    80,
                    0,
                    0,
                    0
                )
            )

            paint.color =
                Color.argb(
                    70,
                    0,
                    0,
                    0
                )

            borderPaint.color =
                Color.WHITE

            borderPaint.style =
                Paint.Style.STROKE

            borderPaint.strokeWidth = 4f
        }

        override fun onDraw(
            canvas: android.graphics.Canvas
        ) {

            super.onDraw(canvas)

            if (!selecting) {

                paint.color =
                    Color.argb(
                        70,
                        0,
                        0,
                        0
                    )

                canvas.drawRect(
                    0f,
                    0f,
                    width.toFloat(),
                    height.toFloat(),
                    paint
                )

                return
            }

            val left =
                min(
                    startX,
                    currentX
                )

            val top =
                min(
                    startY,
                    currentY
                )

            val right =
                max(
                    startX,
                    currentX
                )

            val bottom =
                max(
                    startY,
                    currentY
                )

            paint.color =
                Color.argb(
                    45,
                    255,
                    255,
                    255
                )

            canvas.drawRect(
                left,
                top,
                right,
                bottom,
                paint
            )

            canvas.drawRect(
                left,
                top,
                right,
                bottom,
                borderPaint
            )
        }

        override fun onTouchEvent(
            event: MotionEvent
        ): Boolean {

            when (event.action) {

                MotionEvent.ACTION_DOWN -> {

                    startX =
                        event.x

                    startY =
                        event.y

                    currentX =
                        event.x

                    currentY =
                        event.y

                    selecting = true

                    invalidate()

                    return true
                }

                MotionEvent.ACTION_MOVE -> {

                    currentX =
                        event.x

                    currentY =
                        event.y

                    invalidate()

                    return true
                }

                MotionEvent.ACTION_UP -> {

                    currentX =
                        event.x

                    currentY =
                        event.y

                    val left =
                        min(
                            startX,
                            currentX
                        ).toInt()

                    val top =
                        min(
                            startY,
                            currentY
                        ).toInt()

                    val right =
                        max(
                            startX,
                            currentX
                        ).toInt()

                    val bottom =
                        max(
                            startY,
                            currentY
                        ).toInt()

                    selecting = false

                    invalidate()

                    if (
                        right - left >= 20 &&
                        bottom - top >= 20
                    ) {

                        onSelectionComplete?.invoke(
                            Rect(
                                left,
                                top,
                                right,
                                bottom
                            )
                        )

                    } else {

                        onSelectionCancelled?.invoke()
                    }

                    return true
                }

                MotionEvent.ACTION_CANCEL -> {

                    selecting = false

                    invalidate()

                    onSelectionCancelled?.invoke()

                    return true
                }
            }

            return true
        }
    }

