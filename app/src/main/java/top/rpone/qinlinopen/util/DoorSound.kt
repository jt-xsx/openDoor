package top.rpone.qinlinopen.util

import android.content.Context
import android.media.MediaPlayer
import top.rpone.qinlinopen.R

/** 开门成功音效：播放 res/raw/door_open.wav。 */
object DoorSound {

  fun play(context: Context) {
    runCatching {
      val player = MediaPlayer.create(context.applicationContext, R.raw.door_open) ?: return
      player.setOnCompletionListener { it.release() }
      player.setOnErrorListener { mp, _, _ ->
        mp.release()
        true
      }
      player.start()
    }
  }
}
