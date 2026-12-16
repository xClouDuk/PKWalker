package com.pkwalker.mobile.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import com.pkwalker.mobile.R
import com.pkwalker.mobile.data.CompanionRepository
import com.pkwalker.mobile.sync.MobileWearSyncClient
import com.pkwalker.mobile.ui.MainActivity
import com.pkwalker.mobile.ui.ParkSpriteRenderer
import com.pkwalker.shared.catalog.CourseCatalog
import com.pkwalker.shared.engine.PkWalkerEngine
import com.pkwalker.shared.model.DisplayTheme
import com.pkwalker.shared.model.TemperatureFormatter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class PkWalkerWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        if (appWidgetIds.isEmpty()) return
        val pendingResult = goAsync()
        scope.launch {
            try {
                renderWidgets(context, appWidgetManager, appWidgetIds)
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        val pendingResult = goAsync()
        scope.launch {
            try {
                renderWidgets(context, appWidgetManager, intArrayOf(appWidgetId))
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val manager = AppWidgetManager.getInstance(context)
        val ids = manager.getAppWidgetIds(ComponentName(context, PkWalkerWidgetProvider::class.java))
        if (ids.isEmpty()) return

        when (intent.action) {
            ACTION_CHECK_GIFT -> {
                val pendingResult = goAsync()
                scope.launch {
                    try {
                        val repo = CompanionRepository(context.applicationContext)
                        val res = repo.checkPhoneWakeGift()
                        MobileWearSyncClient(context.applicationContext).pushPhoneSessionToWatch(res.session)
                        renderWidgets(context.applicationContext, manager, ids)
                    } finally {
                        pendingResult.finish()
                    }
                }
            }

            ACTION_REFRESH_WIDGET -> {
                val pendingResult = goAsync()
                scope.launch {
                    try {
                        renderWidgets(context.applicationContext, manager, ids)
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
        }
    }

    companion object {
        const val ACTION_CHECK_GIFT = "com.pkwalker.mobile.widget.ACTION_CHECK_GIFT"
        const val ACTION_REFRESH_WIDGET = "com.pkwalker.mobile.widget.ACTION_REFRESH_WIDGET"

        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        fun requestUpdate(context: Context) {
            val appCtx = context.applicationContext
            val manager = AppWidgetManager.getInstance(appCtx)
            val ids = manager.getAppWidgetIds(ComponentName(appCtx, PkWalkerWidgetProvider::class.java))
            if (ids.isEmpty()) return

            val intent = Intent(appCtx, PkWalkerWidgetProvider::class.java).apply {
                action = ACTION_REFRESH_WIDGET
            }
            appCtx.sendBroadcast(intent)
        }

        private suspend fun renderWidgets(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray
        ) {
            val state = CompanionRepository(context).current()
            val session = state.watchSession
            val partner = session.activePokemon
            val isLcd = state.theme == DisplayTheme.LCD_MONOCHROME
            val course = CourseCatalog.findById(session.courseId.ifBlank { state.selectedCourseId })

            val routeHeader = if (session.weather.enabled) {
                "${course.name} • ${TemperatureFormatter.formatBadge(session.weather, session.temperatureUnit)}"
            } else {
                course.name
            }

            val spriteBitmap = if (partner != null) {
                val baseBmp = ParkSpriteRenderer.renderParkSprite(
                    context = context,
                    pokemon = partner,
                    animationFrame = 0,
                    outputSizePx = 128,
                    lcdMonochrome = isLcd
                )
                if (PkWalkerEngine.isGiftCheckReady(session)) {
                    drawGiftHeartOnBitmap(baseBmp, isLcd)
                } else {
                    baseBmp
                }
            } else {
                renderIdleCapsuleBitmap(isLcd)
            }

            val partnerTitle = partner?.let {
                val star = if (it.isShiny) " ★" else ""
                "${it.nickname}$star Lv.${it.level}"
            } ?: "No Partner"
            val stepsLine = "${session.stepsThisStroll} STP • +${session.xpEarnedThisStroll}XP"
            val wattsText = "${session.watts}W"
            val eventText = session.lastEventText

            val inkColor = if (isLcd) Color.rgb(15, 56, 15) else Color.rgb(24, 36, 24)
            val subInkColor = if (isLcd) Color.rgb(48, 98, 48) else Color.rgb(48, 66, 48)
            val headerInkColor = if (isLcd) Color.rgb(15, 56, 15) else Color.rgb(245, 247, 250)

            val lcdIntent = activityPendingIntent(context, 401, MainActivity.WIDGET_ACTION_HANDHELD)
            val radarIntent = activityPendingIntent(context, 402, MainActivity.WIDGET_ACTION_RADAR)
            val dowsingIntent = activityPendingIntent(context, 403, MainActivity.WIDGET_ACTION_DOWSING)
            val giftIntent = PendingIntent.getBroadcast(
                context,
                404,
                Intent(context, PkWalkerWidgetProvider::class.java).apply { action = ACTION_CHECK_GIFT },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            appWidgetIds.forEach { widgetId ->
                val options = appWidgetManager.getAppWidgetOptions(widgetId)
                val minWidthDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 220)
                val minHeightDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 120)

                val views = RemoteViews(context.packageName, R.layout.widget_pkwalker).apply {
                    setInt(
                        R.id.widget_root,
                        "setBackgroundResource",
                        if (isLcd) R.drawable.bg_widget_shell_lcd else R.drawable.bg_widget_shell_capsule
                    )
                    setInt(
                        R.id.widget_lcd_container,
                        "setBackgroundResource",
                        if (isLcd) R.drawable.bg_widget_lcd_mono else R.drawable.bg_widget_lcd_capsule
                    )

                    setImageViewBitmap(R.id.widget_sprite, spriteBitmap)
                    setTextViewText(R.id.widget_route_text, routeHeader)
                    setTextColor(R.id.widget_route_text, headerInkColor)
                    setTextViewText(R.id.widget_watts_text, wattsText)
                    setTextColor(R.id.widget_watts_text, headerInkColor)

                    setTextViewText(R.id.widget_partner_name, partnerTitle)
                    setTextColor(R.id.widget_partner_name, inkColor)
                    setTextViewText(R.id.widget_steps_text, stepsLine)
                    setTextColor(R.id.widget_steps_text, inkColor)
                    setTextViewText(R.id.widget_event_text, eventText)
                    setTextColor(R.id.widget_event_text, subInkColor)

                    // Adapt layout density for compact vs expanded widget sizes
                    setViewVisibility(R.id.widget_route_text, if (minWidthDp < 150) View.GONE else View.VISIBLE)
                    setViewVisibility(R.id.widget_event_text, if (minHeightDp < 130) View.GONE else View.VISIBLE)
                    setViewVisibility(R.id.widget_buttons_row, if (minHeightDp < 95) View.GONE else View.VISIBLE)

                    if (minWidthDp < 190) {
                        setTextViewText(R.id.widget_btn_radar, "◀")
                        setTextViewText(R.id.widget_btn_gift, "●")
                        setTextViewText(R.id.widget_btn_dowsing, "▶")
                    } else {
                        setTextViewText(R.id.widget_btn_radar, "◀ RDR")
                        setTextViewText(R.id.widget_btn_gift, "● GIFT")
                        setTextViewText(R.id.widget_btn_dowsing, "▶ DWS")
                    }

                    setOnClickPendingIntent(R.id.widget_lcd_container, lcdIntent)
                    setOnClickPendingIntent(R.id.widget_btn_radar, radarIntent)
                    setOnClickPendingIntent(R.id.widget_btn_gift, giftIntent)
                    setOnClickPendingIntent(R.id.widget_btn_dowsing, dowsingIntent)
                }

                appWidgetManager.updateAppWidget(widgetId, views)
            }
        }

        private fun activityPendingIntent(
            context: Context,
            requestCode: Int,
            widgetAction: String
        ): PendingIntent = PendingIntent.getActivity(
            context,
            requestCode,
            Intent(context, MainActivity::class.java).apply {
                putExtra(MainActivity.EXTRA_WIDGET_ACTION, widgetAction)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        private fun renderIdleCapsuleBitmap(isLcd: Boolean): Bitmap {
            val size = 128
            val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            val ink = if (isLcd) Color.rgb(15, 56, 15) else Color.rgb(30, 41, 59)
            val accent = if (isLcd) Color.rgb(15, 56, 15) else Color.rgb(20, 184, 166)
            val screenBg = if (isLcd) Color.rgb(155, 188, 15) else Color.rgb(163, 201, 56)

            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 7f
            paint.color = ink
            canvas.drawRoundRect(20f, 16f, 108f, 112f, 18f, 18f, paint)

            paint.style = Paint.Style.FILL
            paint.color = screenBg
            canvas.drawRoundRect(30f, 26f, 98f, 76f, 8f, 8f, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 4f
            paint.color = ink
            canvas.drawRoundRect(30f, 26f, 98f, 76f, 8f, 8f, paint)

            val path = android.graphics.Path().apply {
                moveTo(64f, 34f)
                lineTo(80f, 51f)
                lineTo(64f, 68f)
                lineTo(48f, 51f)
                close()
            }
            paint.style = Paint.Style.FILL
            paint.color = ink
            canvas.drawPath(path, paint)

            paint.color = accent
            canvas.drawCircle(64f, 94f, 7.5f, paint)
            return bmp
        }

        private fun drawGiftHeartOnBitmap(src: Bitmap, isLcd: Boolean): Bitmap {
            val out = src.copy(Bitmap.Config.ARGB_8888, true)
            val canvas = Canvas(out)
            val pattern = arrayOf(
                ".##...##.",
                "#HH#.#RR#",
                "#HRRRRRR#",
                "#RRRRRRR#",
                ".#RRRRR#.",
                "..#RRR#..",
                "...#R#...",
                "....#...."
            )
            val unit = 4f
            val startX = out.width - 9 * unit - 4f
            val startY = 4f
            val border = Paint().apply {
                color = if (isLcd) Color.rgb(15, 56, 15) else Color.rgb(120, 12, 24)
                isAntiAlias = false
            }
            val fill = Paint().apply {
                color = if (isLcd) Color.rgb(48, 98, 48) else Color.rgb(235, 36, 54)
                isAntiAlias = false
            }
            val hi = Paint().apply {
                color = if (isLcd) Color.rgb(212, 232, 160) else Color.rgb(255, 200, 205)
                isAntiAlias = false
            }
            for (py in pattern.indices) {
                for (px in pattern[py].indices) {
                    val p = when (pattern[py][px]) {
                        '#' -> border
                        'R' -> fill
                        'H' -> hi
                        else -> null
                    } ?: continue
                    canvas.drawRect(startX + px * unit, startY + py * unit, startX + (px + 1) * unit, startY + (py + 1) * unit, p)
                }
            }
            return out
        }
    }
}
