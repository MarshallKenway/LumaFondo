package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.LumaFondoApp
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class NextWallpaperWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val app = context.applicationContext as? LumaFondoApp
                val lastTitle = app?.repository?.getCurrentSettings()?.lastAppliedTitle
                updateWidgets(
                    context = context,
                    manager = appWidgetManager,
                    widgetIds = appWidgetIds,
                    title = lastTitle ?: "Siguiente imagen",
                    status = "Toca para cambiar"
                )
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_NEXT_WALLPAPER) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(
                ComponentName(context, NextWallpaperWidgetProvider::class.java)
            )
            updateWidgets(
                context = context,
                manager = manager,
                widgetIds = ids,
                title = "Cambiando...",
                status = "Aplicando filtro"
            )

            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val app = context.applicationContext as? LumaFondoApp
                    val result = app?.repository?.runAutomaticChange(refreshLocation = false)
                    if (result != null && result.isSuccess) {
                        val appliedTitle = result.getOrNull() ?: "Fondo actualizado"
                        updateWidgets(
                            context = context,
                            manager = manager,
                            widgetIds = ids,
                            title = appliedTitle,
                            status = "Actualizado"
                        )
                    } else {
                        val errMsg = result?.exceptionOrNull()?.message ?: "Sin imágenes"
                        updateWidgets(
                            context = context,
                            manager = manager,
                            widgetIds = ids,
                            title = "LumaFondo",
                            status = errMsg
                        )
                    }
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }

    companion object {
        const val ACTION_NEXT_WALLPAPER = "com.example.ACTION_WIDGET_NEXT_WALLPAPER"

        fun refreshAll(context: Context, title: String? = null, status: String = "Listo") {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(
                ComponentName(context, NextWallpaperWidgetProvider::class.java)
            )
            if (ids.isEmpty()) return
            updateWidgets(
                context = context,
                manager = manager,
                widgetIds = ids,
                title = title?.takeIf { it.isNotBlank() } ?: "Siguiente imagen",
                status = status
            )
        }

        private fun updateWidgets(
            context: Context,
            manager: AppWidgetManager,
            widgetIds: IntArray,
            title: String,
            status: String
        ) {
            val nextIntent = Intent(context, NextWallpaperWidgetProvider::class.java).apply {
                action = ACTION_NEXT_WALLPAPER
            }
            val nextPending = PendingIntent.getBroadcast(
                context,
                1001,
                nextIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val openIntent = Intent(context, MainActivity::class.java)
            val openPending = PendingIntent.getActivity(
                context,
                1002,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            for (appWidgetId in widgetIds) {
                val views = RemoteViews(context.packageName, R.layout.widget_next_wallpaper).apply {
                    setTextViewText(R.id.widget_title, title)
                    setTextViewText(R.id.widget_status, status)
                    setOnClickPendingIntent(R.id.widget_next_button, nextPending)
                    setOnClickPendingIntent(R.id.widget_open_area, openPending)
                }
                manager.updateAppWidget(appWidgetId, views)
            }
        }
    }
}
