/*
 * Copyright 2026 Proify, Tomakino
 * Licensed under the Apache License, Version 2.0
 * http://www.apache.org/licenses/LICENSE-2.0
 */

@file:Suppress("unused")

package io.github.proify.lyricon.xposed.systemui.hook

import android.content.ContentResolver
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.View
import io.github.libxposed.api.XposedInterface
import io.github.libxposed.api.XposedModule
import io.github.proify.lyricon.xposed.logger.YLog
import java.lang.reflect.Method
import java.util.Collections
import java.util.WeakHashMap
import java.util.concurrent.CopyOnWriteArrayList

/** 监听超级岛显隐，歌词展示期间通过插件自身的窗口状态机临时关闭超级岛。 */
object XiaomiIslandHooker {
    private const val TAG = "XiaomiIslandHooker"
    private const val ISLAND_PKG_PREFIX = "miui.systemui.dynamicisland"
    private const val ISLAND_CONTENT_CLASS =
        "miui.systemui.dynamicisland.window.content.DynamicIslandContentView"

    private const val ISLAND_WINDOW_CLASS =
        "miui.systemui.dynamicisland.window.DynamicIslandWindowView"

    private val listeners = CopyOnWriteArrayList<IslandStateChangeListener>()

    /** 插件报告的内容显示状态 */
    @Volatile
    var isShowing: Boolean = false
        private set

    @Volatile
    private var hideByLyric = false

    private var lastNotifiedShowing: Boolean? = null

    private class IslandController(val applyHidden: Method, val isHidden: Method, val getState: Method)

    private val controllers = WeakHashMap<Any, IslandController>()
    private val hookedMethods = mutableSetOf<Method>()
    private val hookStateLock = Any()
    private val contentClassLoaders =
        Collections.newSetFromMap(WeakHashMap<ClassLoader, Boolean>())

    private val handler = Handler(Looper.getMainLooper())
    private var pendingHideRunnable: Runnable? = null
    private const val HIDE_DEBOUNCE_MS = 250L

    private var module: XposedModule? = null
    private var attachHookHandle: XposedInterface.HookHandle? = null

    /* --------------- 诊断（Settings.Global，adb 可实时读取） --------------- */
    private const val DIAG_KEY = "lyricon_island_diag"
    /** Settings.Global 写入是 Binder IPC，热路径上防抖合并 */
    private const val DIAG_PUBLISH_DEBOUNCE_MS = 500L

    private var contentResolver: ContentResolver? = null
    private var diagPublishScheduled = false

    private fun publishDiag() {
        val resolver = contentResolver ?: return
        if (diagPublishScheduled) return
        diagPublishScheduled = true
        handler.postDelayed({
            diagPublishScheduled = false
            runCatching { Settings.Global.putString(resolver, DIAG_KEY, dumpStatus()) }
        }, DIAG_PUBLISH_DEBOUNCE_MS)
    }

    fun isSupported(): Boolean {
        val supported = isXiaomiFamilyDevice() && detectHyperOsMajor() >= 3
        if (!supported) {
            YLog.info(
                TAG,
                "Not supported: xiaomiFamily=${isXiaomiFamilyDevice()} " +
                        "hyperOsMajor=${detectHyperOsMajor()} brand=${Build.BRAND}"
            )
        }
        return supported
    }

    fun initialize(module: XposedModule, classLoader: ClassLoader, context: Context? = null) {
        this.module = module
        contentResolver = context?.contentResolver ?: contentResolver

        if (attachHookHandle == null) {
            // 全局 View.onAttachedToWindow：任一灵动岛视图 attach 时自举拿到插件 ClassLoader
            val onAttached = View::class.java.getDeclaredMethod("onAttachedToWindow")
            @Suppress("ObjectLiteralToLambda")
            attachHookHandle = module.hook(onAttached)
                .intercept(object : XposedInterface.Hooker {
                    override fun intercept(chain: XposedInterface.Chain): Any? {
                        val result = chain.proceed()
                        val view = chain.thisObject as? View ?: return result
                        val name = view.javaClass.name
                        if (name.startsWith(ISLAND_PKG_PREFIX)) {
                            hookIslandContentClass(view.javaClass.classLoader)
                            if (name == ISLAND_WINDOW_CLASS) {
                                view.post { if (view.isAttachedToWindow) bindController(view, module) }
                            }
                        }
                        return result
                    }
                })
        }

        hookAppReturn(module, classLoader)
        // SystemUI 主 ClassLoader 一般加载不到插件类，失败无妨，等自举
        hookIslandContentClass(classLoader)
        publishDiag()
        YLog.info(TAG, "Initialized (HyperOS major=${detectHyperOsMajor()})")
    }

    // SystemUI 在获取退出动画目标时独立查询岛，隐藏插件窗口并不会取消该目标。
    private fun hookAppReturn(module: XposedModule, classLoader: ClassLoader) {
        runCatching {
            val query = classLoader.loadClass(
                "com.android.systemui.statusbar.notification.DynamicIslandPluginController"
            ).getDeclaredMethod(
                "requestHasIslandInAppOrMiniWindow", Int::class.javaPrimitiveType,
                String::class.java, String::class.java
            )
            if (query.returnType != Boolean::class.javaObjectType &&
                query.returnType != Boolean::class.javaPrimitiveType) return
            synchronized(controllers) {
                if (query in hookedMethods) return
                module.hook(query).intercept { chain ->
                    if (hideByLyric && chain.args[2] == "extra_reason_return_from_app") false
                    else chain.proceed()
                }
                hookedMethods.add(query)
            }
        }.onFailure { YLog.info(TAG, "App return query unavailable: $it") }
    }

    /** 用给定 ClassLoader hook DynamicIslandContentView 的显隐方法（仅一次） */
    private fun hookIslandContentClass(classLoader: ClassLoader?) {
        if (classLoader == null) return
        val mod = module ?: return

        synchronized(hookStateLock) {
            if (!contentClassLoaders.contains(classLoader)) {
                val clazz = runCatching { classLoader.loadClass(ISLAND_CONTENT_CLASS) }.getOrNull()
                    ?: return
                val show = runCatching { clazz.getDeclaredMethod("showIslandLayout") }
                    .getOrNull() ?: return
                val hide = runCatching { clazz.getDeclaredMethod("hideIslandLayout") }
                    .getOrNull() ?: return
                mod.hook(show).intercept { chain ->
                    val result = chain.proceed()
                    isShowing = true
                    notifyIfChanged()
                    publishDiag()
                    result
                }
                mod.hook(hide).intercept { chain ->
                    val result = chain.proceed()
                    isShowing = false
                    notifyIfChanged()
                    publishDiag()
                    result
                }
                contentClassLoaders.add(classLoader)
            }
        }
    }

    private fun bindController(view: View, module: XposedModule) {
        runCatching {
            val controller = view.javaClass.getMethod("getWindowViewController").invoke(view) ?: return
            val type = controller.javaClass
            synchronized(controllers) {
                if (controller in controllers) return
                val getState = type.getMethod("getWindowState")
                val stateType = getState.returnType
                val isHidden = stateType.getMethod("isTempHidden", Integer::class.java)
                val applyHidden = type.getDeclaredMethod("applyTempHidden", Boolean::class.javaPrimitiveType, Boolean::class.javaPrimitiveType)
                applyHidden.isAccessible = true

                // 新岛和已有岛分别查询内容视图、属性两种重载；不能只发送一次收起事件。
                for (method in stateType.declaredMethods) {
                    if (method.name != "isTempHidden" || method.returnType != Boolean::class.javaPrimitiveType ||
                        method in hookedMethods) continue
                    module.hook(method).intercept { chain ->
                        if (hideByLyric) true else chain.proceed()
                    }
                    hookedMethods.add(method)
                }
                if (applyHidden !in hookedMethods) {
                    module.hook(applyHidden).intercept { chain ->
                        if (hideByLyric && chain.args[0] == false) chain.proceed(arrayOf(true, false))
                        else chain.proceed()
                    }
                    hookedMethods.add(applyHidden)
                }
                val target = IslandController(applyHidden, isHidden, getState)
                controllers[controller] = target
                if (hideByLyric) applyState(controller, target)
            }
        }.onFailure { YLog.error(TAG, "Cannot bind island window controller", it) }
        publishDiag()
    }

    private fun applyState(controller: Any, target: IslandController) {
        try {
            // 恢复时查询插件当前状态，保留锁屏、控制中心等系统自己的收起条件。
            val hidden = hideByLyric || target.isHidden.invoke(target.getState.invoke(controller), null) as Boolean
            target.applyHidden.invoke(controller, hidden, false)
        } catch (e: ReflectiveOperationException) {
            YLog.error(TAG, "Cannot update island state", e)
        }
    }

    fun registerListener(listener: IslandStateChangeListener): Boolean = listeners.add(listener)
    fun unregisterListener(listener: IslandStateChangeListener): Boolean = listeners.remove(listener)

    fun setHideByLyric(shouldHide: Boolean) {
        if (Looper.myLooper() != handler.looper) {
            handler.post { setHideByLyric(shouldHide) }
            return
        }
        if (hideByLyric == shouldHide) return
        synchronized(controllers) {
            hideByLyric = shouldHide
            controllers.forEach { (controller, target) -> applyState(controller, target) }
        }
        publishDiag()
    }

    private fun notifyIfChanged() {
        val showing = isShowing
        if (showing) {
            pendingHideRunnable?.let { handler.removeCallbacks(it) }
            pendingHideRunnable = null
            emit(showing)
        } else if (lastNotifiedShowing != false && pendingHideRunnable == null) {
            val runnable = Runnable {
                pendingHideRunnable = null
                emit(isShowing)
            }
            pendingHideRunnable = runnable
            handler.postDelayed(runnable, HIDE_DEBOUNCE_MS)
        }
    }

    private fun emit(showing: Boolean) {
        if (lastNotifiedShowing == showing) return
        lastNotifiedShowing = showing
        listeners.forEach { it.onXiaomiIslandVisibilityChanged(showing) }
    }

    private fun isXiaomiFamilyDevice(): Boolean {
        val brand = Build.BRAND.orEmpty().lowercase()
        val manufacturer = Build.MANUFACTURER.orEmpty().lowercase()
        val product = Build.PRODUCT.orEmpty().lowercase()
        return listOf(brand, manufacturer, product).any { source ->
            source.contains("xiaomi") || source.contains("redmi") || source.contains("poco")
        }
    }

    private fun detectHyperOsMajor(): Int {
        val sources = listOfNotNull(
            getSystemProperty("ro.mi.os.version.name"),
            getSystemProperty("ro.system.build.version.incremental"),
            getSystemProperty("ro.build.version.incremental"),
            getSystemProperty("ro.vendor.build.version.incremental"),
            getSystemProperty("ro.system.build.fingerprint"),
            getSystemProperty("ro.vendor.build.fingerprint"),
            Build.DISPLAY,
            Build.FINGERPRINT
        )
        val regex = Regex("""(?i)\bOS(\d+)(?:\.\d+)*""")
        return sources
            .mapNotNull { source -> regex.find(source)?.groupValues?.getOrNull(1)?.toIntOrNull() }
            .maxOrNull() ?: 0
    }

    private fun getSystemProperty(key: String): String? {
        return runCatching {
            val systemProperties = Class.forName("android.os.SystemProperties")
            val get = systemProperties.getMethod("get", String::class.java, String::class.java)
            (get.invoke(null, key, "") as? String)?.trim().orEmpty()
        }.getOrNull()?.takeIf { it.isNotBlank() }
    }

    interface IslandStateChangeListener {
        fun onXiaomiIslandVisibilityChanged(isShowing: Boolean)
    }

    /**
     * 诊断字符串。可用
     * `adb shell settings get global lyricon_island_diag` 实时读取，
     * 无需打开 App、不打断状态栏歌词与灵动岛。
     */
    fun dumpStatus(): String {
        return "pid=${android.os.Process.myPid()} proc=${processName()} " +
                "supported=${isXiaomiFamilyDevice() && detectHyperOsMajor() >= 3} " +
                "hyperOsMajor=${detectHyperOsMajor()} " +
                "attachHooked=${attachHookHandle != null} " +
                "islandClassHooked=${isContentHooked()} controllers=${synchronized(controllers) { controllers.size }} " +
                "isShowing=$isShowing hideByLyric=$hideByLyric"
    }

    private fun isContentHooked(): Boolean = synchronized(hookStateLock) {
        contentClassLoaders.isNotEmpty()
    }

    private fun processName(): String = runCatching {
        java.io.File("/proc/self/cmdline").readText().trim { it <= ' ' }
    }.getOrDefault("?")
}
