package com.dinesh.pureblack.hook

import android.app.Activity
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.PorterDuff
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.util.Log
import android.view.SurfaceView
import android.view.TextureView
import android.view.View
import android.view.Window
import android.webkit.WebView
import android.widget.ImageView
import android.widget.VideoView
import com.dinesh.pureblack.color.DarkSurfaceFilter
import com.dinesh.pureblack.config.RemoteConfigClient
import com.dinesh.pureblack.model.AppMode
import io.github.libxposed.api.XposedInterface
import io.github.libxposed.api.XposedModule

object SurfaceHooks {

    private const val TAG = "PureBlackSurface"

    fun install(module: XposedModule, packageName: String, classLoader: ClassLoader) {
        hookActivityLifecycle(module, packageName)
        hookWindowSurfaces(module)
        hookColorDrawable(module)
        hookGradientDrawable(module)
        hookMaterialShapeDrawable(module, classLoader)
        hookViewBackgrounds(module)
        hookCanvasDrawColor(module)
    }

    private fun isMediaView(view: View): Boolean {
        if (view is ImageView || view is SurfaceView || view is TextureView ||
            view is VideoView || view is WebView
        ) {
            return true
        }
        val name = view.javaClass.name
        return name.contains("PlayerView") ||
            name.contains("ExoPlayer") ||
            name.contains("CameraView") ||
            name.contains("PreviewView") ||
            name.contains("MediaView") ||
            name.contains("GLSurfaceView")
    }

    private fun hookActivityLifecycle(module: XposedModule, packageName: String) {
        runCatching {
            val onResume = Activity::class.java.getDeclaredMethod("onResume")
            module.hook(onResume)
                .setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE)
                .intercept { chain ->
                    val activity = chain.thisObject as? Activity
                    val result = chain.proceed()
                    if (activity != null) {
                        val cfg = RemoteConfigClient.refreshIfStale(activity, packageName)
                        if (cfg.isEnabled) {
                            @Suppress("DEPRECATION")
                            runCatching {
                                activity.window?.let { w ->
                                    w.statusBarColor = Color.BLACK
                                    w.navigationBarColor = Color.BLACK
                                }
                            }
                        }
                    }
                    result
                }
        }.onFailure {
            module.log(Log.WARN, TAG, "Activity.onResume hook failed", it)
        }
    }

    private fun hookWindowSurfaces(module: XposedModule) {
        runCatching {
            val method = Window::class.java.getDeclaredMethod("setBackgroundDrawable", Drawable::class.java)
            module.hook(method)
                .setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE)
                .intercept { chain ->
                    val cfg = RemoteConfigClient.current()
                    if (cfg.isEnabled) {
                        val drawable = chain.getArg(0) as? Drawable
                        if (drawable is ColorDrawable &&
                            DarkSurfaceFilter.shouldCrushToBlack(drawable.color, cfg)
                        ) {
                            return@intercept chain.proceed(arrayOf<Any?>(ColorDrawable(Color.BLACK)))
                        }
                    }
                    chain.proceed()
                }
        }

        for (barMethodName in listOf("setStatusBarColor", "setNavigationBarColor")) {
            runCatching {
                val method = Window::class.java.getDeclaredMethod(barMethodName, Int::class.javaPrimitiveType)
                module.hook(method)
                    .setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE)
                    .intercept { chain ->
                        if (RemoteConfigClient.current().isEnabled) {
                            return@intercept chain.proceed(arrayOf<Any?>(Color.BLACK))
                        }
                        chain.proceed()
                    }
            }
        }
    }

    private fun hookColorDrawable(module: XposedModule) {
        runCatching {
            val ctor = ColorDrawable::class.java.getDeclaredConstructor(Int::class.javaPrimitiveType)
            module.hook(ctor)
                .setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE)
                .intercept { chain ->
                    val cfg = RemoteConfigClient.current()
                    val color = chain.getArg(0) as? Int
                    if (color != null && DarkSurfaceFilter.shouldCrushToBlack(color, cfg)) {
                        return@intercept chain.proceed(arrayOf<Any?>(Color.BLACK))
                    }
                    chain.proceed()
                }
        }

        runCatching {
            val setColor = ColorDrawable::class.java.getDeclaredMethod("setColor", Int::class.javaPrimitiveType)
            module.hook(setColor)
                .setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE)
                .intercept { chain ->
                    val cfg = RemoteConfigClient.current()
                    val color = chain.getArg(0) as? Int
                    if (color != null && DarkSurfaceFilter.shouldCrushToBlack(color, cfg)) {
                        return@intercept chain.proceed(arrayOf<Any?>(Color.BLACK))
                    }
                    chain.proceed()
                }
        }
    }

    private fun hookGradientDrawable(module: XposedModule) {
        runCatching {
            val setColorInt = GradientDrawable::class.java.getDeclaredMethod("setColor", Int::class.javaPrimitiveType)
            module.hook(setColorInt)
                .setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE)
                .intercept { chain ->
                    val cfg = RemoteConfigClient.current()
                    val color = chain.getArg(0) as? Int
                    if (color != null && DarkSurfaceFilter.shouldCrushToBlack(color, cfg)) {
                        val res = chain.proceed(arrayOf<Any?>(Color.BLACK))
                        if (cfg.mode == AppMode.PURE_BLACK_HAIRLINE) {
                            applyGradientHairlineIfCard(chain.thisObject as? GradientDrawable)
                        }
                        return@intercept res
                    }
                    chain.proceed()
                }
        }

        runCatching {
            val setColorCsl = GradientDrawable::class.java.getDeclaredMethod("setColor", ColorStateList::class.java)
            module.hook(setColorCsl)
                .setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE)
                .intercept { chain ->
                    val cfg = RemoteConfigClient.current()
                    val csl = chain.getArg(0) as? ColorStateList
                    if (csl != null && DarkSurfaceFilter.shouldCrushToBlack(csl.defaultColor, cfg)) {
                        val res = chain.proceed(arrayOf<Any?>(ColorStateList.valueOf(Color.BLACK)))
                        if (cfg.mode == AppMode.PURE_BLACK_HAIRLINE) {
                            applyGradientHairlineIfCard(chain.thisObject as? GradientDrawable)
                        }
                        return@intercept res
                    }
                    chain.proceed()
                }
        }
    }

    private fun applyGradientHairlineIfCard(drawable: GradientDrawable?) {
        if (drawable == null) return
        runCatching {
            val isRounded = drawable.cornerRadius > 0f ||
                (drawable.cornerRadii?.any { it > 0f } == true)
            if (isRounded) {
                drawable.setStroke(1, DarkSurfaceFilter.HAIRLINE_COLOR)
            }
        }
    }

    private fun hookMaterialShapeDrawable(module: XposedModule, classLoader: ClassLoader) {
        runCatching {
            val cls = classLoader.loadClass("com.google.android.material.shape.MaterialShapeDrawable")
            val setFillColor = cls.getDeclaredMethod("setFillColor", ColorStateList::class.java)
            val setStroke = runCatching {
                cls.getDeclaredMethod("setStroke", Float::class.javaPrimitiveType, Int::class.javaPrimitiveType)
            }.getOrNull()
            val getElevation = runCatching { cls.getDeclaredMethod("getElevation") }.getOrNull()

            module.hook(setFillColor)
                .setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE)
                .intercept { chain ->
                    val cfg = RemoteConfigClient.current()
                    val csl = chain.getArg(0) as? ColorStateList
                    if (csl != null && DarkSurfaceFilter.shouldCrushToBlack(csl.defaultColor, cfg)) {
                        val res = chain.proceed(arrayOf<Any?>(ColorStateList.valueOf(Color.BLACK)))
                        if (cfg.mode == AppMode.PURE_BLACK_HAIRLINE && setStroke != null) {
                            val instance = chain.thisObject
                            val elev = (getElevation?.invoke(instance) as? Float) ?: 0f
                            if (elev > 0f) {
                                runCatching { setStroke.invoke(instance, 1f, DarkSurfaceFilter.HAIRLINE_COLOR) }
                            }
                        }
                        return@intercept res
                    }
                    chain.proceed()
                }
        }
    }

    private fun hookViewBackgrounds(module: XposedModule) {
        runCatching {
            val setBgColor = View::class.java.getDeclaredMethod("setBackgroundColor", Int::class.javaPrimitiveType)
            module.hook(setBgColor)
                .setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE)
                .intercept { chain ->
                    val view = chain.thisObject as? View
                    if (view != null && isMediaView(view)) {
                        return@intercept chain.proceed()
                    }
                    val cfg = RemoteConfigClient.current()
                    val color = chain.getArg(0) as? Int
                    if (color != null && DarkSurfaceFilter.shouldCrushToBlack(color, cfg)) {
                        return@intercept chain.proceed(arrayOf<Any?>(Color.BLACK))
                    }
                    chain.proceed()
                }
        }

        // Handles XML-inflated backgrounds & View.setBackground(Drawable)
        @Suppress("DEPRECATION")
        runCatching {
            val setBgDrawable = View::class.java.getDeclaredMethod("setBackgroundDrawable", Drawable::class.java)
            module.hook(setBgDrawable)
                .setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE)
                .intercept { chain ->
                    val view = chain.thisObject as? View
                    if (view != null && isMediaView(view)) {
                        return@intercept chain.proceed()
                    }
                    val cfg = RemoteConfigClient.current()
                    if (cfg.isEnabled) {
                        val drawable = chain.getArg(0)
                        if (drawable is ColorDrawable &&
                            DarkSurfaceFilter.shouldCrushToBlack(drawable.color, cfg)
                        ) {
                            return@intercept chain.proceed(arrayOf<Any?>(ColorDrawable(Color.BLACK)))
                        }
                    }
                    chain.proceed()
                }
        }
    }

    private fun hookCanvasDrawColor(module: XposedModule) {
        runCatching {
            val drawColor1 = Canvas::class.java.getDeclaredMethod("drawColor", Int::class.javaPrimitiveType)
            module.hook(drawColor1)
                .setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE)
                .intercept { chain ->
                    val cfg = RemoteConfigClient.current()
                    val color = chain.getArg(0) as? Int
                    if (color != null && DarkSurfaceFilter.shouldCrushToBlack(color, cfg)) {
                        return@intercept chain.proceed(arrayOf<Any?>(Color.BLACK))
                    }
                    chain.proceed()
                }
        }

        runCatching {
            val drawColor2 = Canvas::class.java.getDeclaredMethod(
                "drawColor",
                Int::class.javaPrimitiveType,
                PorterDuff.Mode::class.java
            )
            module.hook(drawColor2)
                .setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE)
                .intercept { chain ->
                    val cfg = RemoteConfigClient.current()
                    val color = chain.getArg(0) as? Int
                    if (color != null && DarkSurfaceFilter.shouldCrushToBlack(color, cfg)) {
                        return@intercept chain.proceed(arrayOf<Any?>(Color.BLACK, chain.getArg(1)))
                    }
                    chain.proceed()
                }
        }
    }
}
