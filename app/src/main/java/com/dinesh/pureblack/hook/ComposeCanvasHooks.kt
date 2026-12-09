package com.dinesh.pureblack.hook

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.dinesh.pureblack.color.DarkSurfaceFilter
import com.dinesh.pureblack.config.RemoteConfigClient
import com.dinesh.pureblack.model.AppMode
import io.github.libxposed.api.XposedInterface
import io.github.libxposed.api.XposedModule
import java.lang.reflect.Field
import java.lang.reflect.Method

/**
 * Hooks Jetpack Compose AndroidCanvas.drawRect & drawRoundRect solid fills without
 * requiring a compile-time Compose dependency. Strictly skips gradient/bitmap shaders
 * and color-filtered paints so images and media surfaces remain untouched.
 */
object ComposeCanvasHooks {

    private val hairlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1f
        color = DarkSurfaceFilter.HAIRLINE_COLOR
    }

    fun install(module: XposedModule, classLoader: ClassLoader) {
        val canvasCls = runCatching {
            classLoader.loadClass("androidx.compose.ui.graphics.AndroidCanvas")
        }.getOrNull() ?: return

        val paintInterface = runCatching {
            classLoader.loadClass("androidx.compose.ui.graphics.Paint")
        }.getOrNull() ?: return

        val asFrameworkPaint: Method? = runCatching {
            paintInterface.getMethod("asFrameworkPaint")
        }.getOrNull()

        val internalCanvasField: Field? = runCatching {
            canvasCls.getDeclaredField("internalCanvas").apply { isAccessible = true }
        }.getOrNull()

        // drawRect(left, top, right, bottom, paint)
        runCatching {
            val drawRect = canvasCls.getDeclaredMethod(
                "drawRect",
                Float::class.javaPrimitiveType,
                Float::class.javaPrimitiveType,
                Float::class.javaPrimitiveType,
                Float::class.javaPrimitiveType,
                paintInterface
            )
            module.hook(drawRect)
                .setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE)
                .intercept { chain ->
                    val cfg = RemoteConfigClient.current()
                    val fwPaint = extractSolidFrameworkPaint(chain.getArg(4), asFrameworkPaint)
                    if (fwPaint != null && DarkSurfaceFilter.shouldCrushToBlack(fwPaint.color, cfg)) {
                        val orig = fwPaint.color
                        fwPaint.color = Color.BLACK
                        try {
                            return@intercept chain.proceed()
                        } finally {
                            fwPaint.color = orig
                        }
                    }
                    chain.proceed()
                }
        }

        // drawRoundRect(left, top, right, bottom, radiusX, radiusY, paint)
        runCatching {
            val drawRoundRect = canvasCls.getDeclaredMethod(
                "drawRoundRect",
                Float::class.javaPrimitiveType,
                Float::class.javaPrimitiveType,
                Float::class.javaPrimitiveType,
                Float::class.javaPrimitiveType,
                Float::class.javaPrimitiveType,
                Float::class.javaPrimitiveType,
                paintInterface
            )
            module.hook(drawRoundRect)
                .setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE)
                .intercept { chain ->
                    val cfg = RemoteConfigClient.current()
                    val fwPaint = extractSolidFrameworkPaint(chain.getArg(6), asFrameworkPaint)
                    if (fwPaint != null && DarkSurfaceFilter.shouldCrushToBlack(fwPaint.color, cfg)) {
                        val orig = fwPaint.color
                        fwPaint.color = Color.BLACK
                        val result = try {
                            chain.proceed()
                        } finally {
                            fwPaint.color = orig
                        }

                        // Draw subtle 1px hairline border on rounded cards in HAIRLINE mode
                        if (cfg.mode == AppMode.PURE_BLACK_HAIRLINE && internalCanvasField != null) {
                            val left = chain.getArg(0) as? Float ?: 0f
                            val top = chain.getArg(1) as? Float ?: 0f
                            val right = chain.getArg(2) as? Float ?: 0f
                            val bottom = chain.getArg(3) as? Float ?: 0f
                            val rx = chain.getArg(4) as? Float ?: 0f
                            val ry = chain.getArg(5) as? Float ?: 0f
                            if (rx > 0f && ry > 0f && (right - left) > 24f && (bottom - top) > 24f) {
                                val nativeCanvas = runCatching {
                                    internalCanvasField.get(chain.thisObject) as? Canvas
                                }.getOrNull()
                                nativeCanvas?.drawRoundRect(left, top, right, bottom, rx, ry, hairlinePaint)
                            }
                        }
                        return@intercept result
                    }
                    chain.proceed()
                }
        }
    }

    private fun extractSolidFrameworkPaint(composePaint: Any?, asFrameworkPaint: Method?): Paint? {
        if (composePaint == null || asFrameworkPaint == null) return null
        val paint = runCatching { asFrameworkPaint.invoke(composePaint) as? Paint }.getOrNull() ?: return null
        if (paint.shader != null || paint.colorFilter != null) return null
        if (paint.style != Paint.Style.FILL && paint.style != Paint.Style.FILL_AND_STROKE) return null
        return paint
    }
}
