package top.rpone.qinlinopen

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.LayoutInflater
import android.view.View
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream

/**
 * 把三种「单元内显示大小」的小组件布局真实渲染成 PNG，用于在模拟器上核对：
 * 透明背景、图标占比、文字是否溢出。
 */
@RunWith(AndroidJUnit4::class)
class WidgetRenderTest {

  @Test
  fun renderWidgetCells() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val density = context.resources.displayMetrics.density
    val outDir = File(context.filesDir, "widget_shots")
    outDir.mkdirs()

    val layouts =
      listOf(
        "small" to R.layout.widget_cell_small,
        "medium" to R.layout.widget_cell_medium,
        "large" to R.layout.widget_cell_large,
      )

    for (cellDp in listOf(90, 110)) {
      for ((name, layoutId) in layouts) {
        for (dark in listOf(true, false)) {
          val px = (cellDp * density).toInt()
          val view = LayoutInflater.from(context).inflate(layoutId, null)
          view.findViewById<TextView>(R.id.widget_door_name)?.text = "1栋大门"
          view.measure(
            View.MeasureSpec.makeMeasureSpec(px, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(px, View.MeasureSpec.EXACTLY),
          )
          view.layout(0, 0, px, px)

          val bitmap = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
          val canvas = Canvas(bitmap)
          drawBackdrop(canvas, px, if (dark) Color.rgb(24, 28, 34) else Color.WHITE)
          view.draw(canvas)

          val file = File(outDir, "${name}_${cellDp}dp_${if (dark) "dark" else "light"}.png")
          FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
      }
    }
    println("widget shots -> ${outDir.absolutePath}")
  }

  /** 画棋盘格，方便看出哪些区域是透明的。 */
  private fun drawBackdrop(canvas: Canvas, size: Int, base: Int) {
    canvas.drawColor(base)
    val paint = Paint().apply { color = Color.argb(28, 128, 128, 128) }
    val step = (size / 8).coerceAtLeast(8)
    var y = 0
    var row = 0
    while (y < size) {
      var x = if (row % 2 == 0) 0 else step
      while (x < size) {
        canvas.drawRect(x.toFloat(), y.toFloat(), (x + step).toFloat(), (y + step).toFloat(), paint)
        x += step * 2
      }
      y += step
      row++
    }
  }
}
