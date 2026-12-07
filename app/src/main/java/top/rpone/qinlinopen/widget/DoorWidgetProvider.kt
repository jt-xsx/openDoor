package top.rpone.qinlinopen.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import android.widget.Toast
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import top.rpone.qinlinopen.R
import top.rpone.qinlinopen.data.QinlinApi
import top.rpone.qinlinopen.data.SecureStore
import top.rpone.qinlinopen.data.TestKeys
import top.rpone.qinlinopen.util.DoorSound

private enum class WidgetVisual {
  Normal,
  Loading,
  Success,
}

class DoorWidgetProvider : AppWidgetProvider() {
  override fun onUpdate(
    context: Context,
    appWidgetManager: AppWidgetManager,
    appWidgetIds: IntArray,
  ) {
    migrateLegacyBindings(context, appWidgetIds)
    appWidgetIds.forEach { appWidgetId ->
      appWidgetManager.updateAppWidget(appWidgetId, views(context, appWidgetId))
    }
  }

  override fun onAppWidgetOptionsChanged(
    context: Context,
    appWidgetManager: AppWidgetManager,
    appWidgetId: Int,
    newOptions: Bundle,
  ) {
    appWidgetManager.updateAppWidget(appWidgetId, views(context, appWidgetId))
  }

  override fun onDeleted(context: Context, appWidgetIds: IntArray) {
    SecureStore(context).deleteWidgetKeys(appWidgetIds)
    appWidgetIds.forEach(openingWidgetIds::remove)
  }

  override fun onReceive(context: Context, intent: Intent) {
    super.onReceive(context, intent)
    if (intent.action != ACTION_OPEN) return

    val appWidgetId =
      intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
    if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID || !openingWidgetIds.add(appWidgetId)) {
      return
    }

    val pendingResult = goAsync()
    updateWidget(context, appWidgetId, WidgetVisual.Loading)
    val executor = Executors.newSingleThreadExecutor()
    executor.execute {
      val result =
        runCatching {
          val store = SecureStore(context)
          val key = store.loadWidgetKey(appWidgetId) ?: error("请选择钥匙")
          if (store.isDisabled(key)) error("「${store.displayName(key)}」已禁用")
          if (TestKeys.isTest(key)) {
            // 测试钥匙：不请求服务端，直接给成功反馈
            "测试钥匙：模拟开门成功（不会真的开门）"
          } else {
            val configuration = store.load() ?: error("请先登录")
            QinlinApi(context).openDoor(configuration.sessionId, key).ifBlank { "开门指令已下发" }
          }
        }
      Handler(Looper.getMainLooper()).post {
        if (result.isSuccess) {
          DoorSound.play(context)
          Toast.makeText(context, result.getOrNull() ?: "开门成功", Toast.LENGTH_SHORT).show()
          showSuccess(context, appWidgetId) {
            openingWidgetIds.remove(appWidgetId)
            pendingResult.finish()
            executor.shutdown()
          }
        } else {
          Toast.makeText(
              context,
              result.exceptionOrNull()?.message ?: "开门失败",
              Toast.LENGTH_SHORT,
            )
            .show()
          updateWidget(context, appWidgetId)
          openingWidgetIds.remove(appWidgetId)
          pendingResult.finish()
          executor.shutdown()
        }
      }
    }
  }

  companion object {
    private const val ACTION_OPEN = "top.rpone.qinlinopen.action.OPEN_DOOR"
    private val openingWidgetIds = ConcurrentHashMap.newKeySet<Int>()

    fun updateAll(context: Context) {
      val manager = AppWidgetManager.getInstance(context)
      val component = ComponentName(context, DoorWidgetProvider::class.java)
      val appWidgetIds = manager.getAppWidgetIds(component)
      migrateLegacyBindings(context, appWidgetIds)
      appWidgetIds.forEach { appWidgetId -> updateWidget(context, appWidgetId) }
    }

    fun update(context: Context, appWidgetId: Int) {
      updateWidget(context, appWidgetId)
    }

    private fun migrateLegacyBindings(context: Context, appWidgetIds: IntArray) {
      if (appWidgetIds.isEmpty()) return
      val store = SecureStore(context)
      val legacyKey = store.load()?.selectedKey ?: return
      appWidgetIds.forEach { appWidgetId ->
        if (store.loadWidgetKey(appWidgetId) == null) store.saveWidgetKey(appWidgetId, legacyKey)
      }
      store.clearLegacySelection()
    }

    private fun showSuccess(context: Context, appWidgetId: Int, onFinished: () -> Unit) {
      val handler = Handler(Looper.getMainLooper())
      updateWidget(context, appWidgetId, WidgetVisual.Success)
      handler.postDelayed(
        {
          updateWidget(context, appWidgetId)
          onFinished()
        },
        1_600,
      )
    }

    private fun updateWidget(
      context: Context,
      appWidgetId: Int,
      visual: WidgetVisual = WidgetVisual.Normal,
    ) {
      AppWidgetManager.getInstance(context)
        .updateAppWidget(appWidgetId, views(context, appWidgetId, visual))
    }

    private fun views(
      context: Context,
      appWidgetId: Int,
      visual: WidgetVisual = WidgetVisual.Normal,
    ): RemoteViews {
      val store = SecureStore(context)
      val configuration = store.load()
      val selected = store.loadWidgetKey(appWidgetId)
      // 固定 1x1，只切换单元内的显示大小（小/中/大）
      val scale = store.loadWidgetScale(appWidgetId)
      val layout =
        when (scale) {
          SecureStore.SCALE_SMALL -> R.layout.widget_cell_small
          SecureStore.SCALE_LARGE -> R.layout.widget_cell_large
          else -> R.layout.widget_cell_medium
        }
      val views = RemoteViews(context.packageName, layout)
      val nameSize =
        when (scale) {
          SecureStore.SCALE_SMALL -> 6f
          SecureStore.SCALE_LARGE -> 7f
          else -> 7f
        }
      views.setTextViewTextSize(R.id.widget_door_name, TypedValue.COMPLEX_UNIT_SP, nameSize)

      views.setViewVisibility(
        R.id.widget_loading,
        if (visual == WidgetVisual.Loading) View.VISIBLE else View.GONE,
      )
      views.setViewVisibility(
        R.id.widget_status_badge,
        if (visual == WidgetVisual.Success) View.VISIBLE else View.GONE,
      )
      views.setTextViewText(
        R.id.widget_door_name,
        selected?.let { store.displayName(it) } ?: "选择钥匙",
      )

      val clickIntent =
        if (selected == null) {
          PendingIntent.getActivity(
            context,
            appWidgetId,
            Intent(context, DoorWidgetConfigureActivity::class.java)
              .setAction(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE)
              .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
          )
        } else {
          PendingIntent.getBroadcast(
            context,
            appWidgetId,
            Intent(context, DoorWidgetProvider::class.java)
              .setPackage(context.packageName)
              .setAction(ACTION_OPEN)
              .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
          )
        }
      views.setOnClickPendingIntent(R.id.widget_open_button, clickIntent)
      return views
    }
  }
}
