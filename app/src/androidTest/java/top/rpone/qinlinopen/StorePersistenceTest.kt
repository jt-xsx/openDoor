package top.rpone.qinlinopen

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import top.rpone.qinlinopen.data.DoorKey
import top.rpone.qinlinopen.data.KeyPrefs
import top.rpone.qinlinopen.data.SecureStore

/** 会话失效/退出登录时，只能清登录态，不能把钥匙配置一起清掉。 */
@RunWith(AndroidJUnit4::class)
class StorePersistenceTest {

  @Test
  fun credentialsClearedButKeyPrefsSurvive() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val store = SecureStore(context)
    val key = DoorKey("test", "测试小区", "test-door-1", "测试钥匙")

    store.saveKeyPref(key.stableId, KeyPrefs(label = "我的门", favorite = true))
    store.saveDoorOrder(listOf(key))
    store.saveLastPhone("13800000000")

    // 模拟会话过期 / 退出登录
    store.clearCredentials()

    val prefs = store.loadKeyPrefs()
    val saved = prefs[key.stableId]
    assertEquals("我的门", saved?.label)
    assertTrue(saved?.favorite == true)
    assertEquals("13800000000", store.loadLastPhone())

    val entries = store.buildEntries(listOf(key))
    assertEquals(1, entries.size)
    assertEquals("我的门", entries.first().displayName)
    assertTrue(entries.first().favorite)

    // 清理测试数据，避免影响其它用例
    store.clear()
  }
}
