package top.rpone.qinlinopen.ui.main

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.rpone.qinlinopen.data.DoorEntry
import top.rpone.qinlinopen.data.KeyPrefs
import top.rpone.qinlinopen.data.QinlinApi
import top.rpone.qinlinopen.data.QinlinApiException
import top.rpone.qinlinopen.data.SavedConfiguration
import top.rpone.qinlinopen.data.SecureStore
import top.rpone.qinlinopen.data.TestKeys
import top.rpone.qinlinopen.util.DoorSound

import java.io.IOException
import top.rpone.qinlinopen.widget.DoorWidgetProvider

data class MainScreenUiState(
  val phone: String = "",
  val securityCode: String = "",
  val loggedIn: Boolean = false,
  val busy: Boolean = false,
  val doors: List<DoorEntry> = emptyList(),
  val openingDoorId: String? = null,
  val successfulDoorId: String? = null,
  /** 最近一次操作的结果文案，显示在列表底部用于排查。 */
  val lastMessage: String? = null,
) {
  /** 常用钥匙：置顶快捷区，按列表顺序展示。 */
  val favorites: List<DoorEntry>
    get() = doors.filter { it.favorite }
}

class MainScreenViewModel(application: Application) : AndroidViewModel(application) {
  private val api = QinlinApi(application)
  private val store = SecureStore(application)
  private var configuration: SavedConfiguration? = store.load()
  private val _uiState =
    MutableStateFlow(
      MainScreenUiState(
        phone = configuration?.phone?.takeIf { it.isNotBlank() } ?: store.loadLastPhone(),
        loggedIn = configuration != null,
      )
    )
  val uiState: StateFlow<MainScreenUiState> = _uiState.asStateFlow()
  private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 2)
  val messages: SharedFlow<String> = _messages.asSharedFlow()

  init {
    if (configuration != null) refreshDoors() else showTestKey()
  }

  /** 未登录时展示测试钥匙，方便先体验界面与桌面组件。 */
  private fun showTestKey() {
    _uiState.update { it.copy(doors = listOf(TestKeys.entry(store))) }
  }

  fun setPhone(value: String) {
    _uiState.update { it.copy(phone = value.filter(Char::isDigit).take(11)) }
  }

  fun setSecurityCode(value: String) {
    _uiState.update { it.copy(securityCode = value.filter(Char::isDigit).take(8)) }
  }

  fun sendSecurityCode() {
    val phone = uiState.value.phone
    if (!phone.matches(Regex("1\\d{10}"))) {
      showMessage("请输入 11 位手机号")
      return
    }
    launchRequest {
      api.sendSecurityCode(phone)
      showMessage("验证码已发送")
    }
  }

  fun login() {
    val phone = uiState.value.phone
    val code = uiState.value.securityCode
    if (!phone.matches(Regex("1\\d{10}")) || code.isBlank()) {
      showMessage("请输入手机号和短信验证码")
      return
    }
    launchRequest {
      val session = api.login(phone, code)
      configuration =
        SavedConfiguration(
          sessionId = session.sessionId,
          userId = session.userId,
          phone = phone,
          selectedKey = null,
        )
      store.save(requireNotNull(configuration))
      store.saveLastPhone(phone)
      _uiState.update {
        it.copy(
          loggedIn = true,
          securityCode = "",
        )
      }
      loadDoors()
      showMessage("登录成功")
    }
  }

  fun refreshDoors() {
    if (configuration == null || uiState.value.busy) return
    launchRequest { loadDoors() }
  }

  fun openDoor(entry: DoorEntry) {
    if (uiState.value.busy) return
    if (entry.disabled) {
      showMessage("「${entry.displayName}」已禁用")
      return
    }
    if (TestKeys.isTest(entry.key)) {
      // 测试钥匙：只走动画与提示，不请求服务端
      viewModelScope.launch {
        _uiState.update {
          it.copy(busy = true, openingDoorId = entry.id, successfulDoorId = null)
        }
        delay(350)
        _uiState.update {
          it.copy(busy = false, openingDoorId = null, successfulDoorId = entry.id)
        }
        showMessage("测试钥匙：模拟开门成功（不会真的开门）")
        DoorSound.play(getApplication())
        delay(1_600)
        _uiState.update {
          if (it.successfulDoorId == entry.id) it.copy(successfulDoorId = null) else it
        }
      }
      return
    }
    val current = configuration
    if (current == null) {
      showMessage("请先登录")
      return
    }
    viewModelScope.launch {
      _uiState.update {
        it.copy(busy = true, openingDoorId = entry.id, successfulDoorId = null)
      }
      try {
        // 失败时自动重试（最多 3 次）：门禁接口偶发超时/繁忙，手动连点才能成功的情况由此改善
        val message =
          withContext(Dispatchers.IO) {
            var last: Exception? = null
            for (attempt in 1..3) {
              try {
                return@withContext api.openDoor(current.sessionId, entry.key)
              } catch (error: QinlinApiException) {
                if (error.code == 401) throw error
                last = error
                if (attempt < 3) delay(700)
              } catch (error: IOException) {
                last = error
                if (attempt < 3) delay(700)
              }
            }
            throw last ?: IllegalStateException("开门失败")
          }
        // 接口返回成功只代表「指令已下发」，门禁设备执行可能延迟
        showMessage(message.ifBlank { "开门指令已下发" })
        DoorSound.play(getApplication())
        _uiState.update {
          it.copy(busy = false, openingDoorId = null, successfulDoorId = entry.id)
        }
        delay(1_600)
        _uiState.update {
          if (it.successfulDoorId == entry.id) it.copy(successfulDoorId = null) else it
        }
      } catch (error: Exception) {
        handleRequestError(error)
      } finally {
        _uiState.update {
          if (it.openingDoorId == entry.id) {
            it.copy(busy = false, openingDoorId = null)
          } else {
            it
          }
        }
      }
    }
  }

  fun moveDoor(fromIndex: Int, toIndex: Int) {
    _uiState.update { state ->
      if (fromIndex !in state.doors.indices || toIndex !in state.doors.indices || fromIndex == toIndex) {
        state
      } else {
        val reordered = state.doors.toMutableList()
        reordered.add(toIndex, reordered.removeAt(fromIndex))
        state.copy(doors = reordered)
      }
    }
  }

  fun persistDoorOrder() {
    val entries = uiState.value.doors
    viewModelScope.launch(Dispatchers.IO) {
      store.saveDoorOrder(entries.map { it.key })
      DoorWidgetProvider.updateAll(getApplication())
    }
  }

  /** 设置自定义标签；传空则恢复接口原名。 */
  fun renameDoor(id: String, label: String?) {
    updateEntry(id) { entry ->
      entry.withPrefs(entry.prefs.copy(label = label?.trim()?.take(24)?.takeIf { it.isNotEmpty() }))
    }
  }

  fun toggleFavorite(id: String) {
    var favorite = false
    updateEntry(id) { entry ->
      favorite = !entry.favorite
      entry.withPrefs(entry.prefs.copy(favorite = favorite))
    }
    showMessage(if (favorite) "已加入常用" else "已取消常用")
  }

  fun toggleDisabled(id: String) {
    var disabled = false
    updateEntry(id) { entry ->
      disabled = !entry.disabled
      entry.withPrefs(entry.prefs.copy(disabled = disabled))
    }
    showMessage(if (disabled) "已禁用该钥匙" else "已启用该钥匙")
  }

  fun logout() {
    configuration = null
    // 只清登录会话，保留钥匙名称 / 常用 / 禁用 / 排序 / 组件绑定
    store.clearCredentials()
    _uiState.value = MainScreenUiState(phone = store.loadLastPhone())
    showTestKey()
    DoorWidgetProvider.updateAll(getApplication())
    showMessage("已退出，本机配置已保留")
  }

  private fun updateEntry(id: String, transform: (DoorEntry) -> DoorEntry) {
    _uiState.update { state ->
      state.copy(doors = state.doors.map { if (it.id == id) transform(it) else it })
    }
    val updated = uiState.value.doors.firstOrNull { it.id == id } ?: return
    viewModelScope.launch(Dispatchers.IO) {
      store.saveKeyPref(id, updated.prefs)
      DoorWidgetProvider.updateAll(getApplication())
    }
  }

  private fun loadDoors() {
    val current = configuration ?: return
    val entries = store.buildEntries(api.loadDoorKeys(current.sessionId))
    _uiState.update {
      it.copy(
        loggedIn = true,
        doors = entries,
      )
    }
    val enabled = entries.count { !it.disabled }
    if (entries.isEmpty()) showMessage("没有可用钥匙") else showMessage("共 $enabled 把可用钥匙")
    DoorWidgetProvider.updateAll(getApplication())
  }

  private fun launchRequest(block: suspend () -> Unit) {
    if (uiState.value.busy) return
    viewModelScope.launch {
      _uiState.update { it.copy(busy = true) }
      try {
        withContext(Dispatchers.IO) { block() }
      } catch (error: Exception) {
        handleRequestError(error)
      } finally {
        _uiState.update { it.copy(busy = false) }
      }
    }
  }

  private fun handleRequestError(error: Exception) {
    if (error is QinlinApiException && error.code == 401) {
      val phone = configuration?.phone?.takeIf { it.isNotBlank() } ?: store.loadLastPhone()
      configuration = null
      // 会话过期只清会话，配置保留，重新登录后自动恢复
      store.clearCredentials()
      _uiState.update {
        it.copy(
          loggedIn = false,
          busy = false,
          doors = emptyList(),
          openingDoorId = null,
          successfulDoorId = null,
          phone = phone,
        )
      }
      DoorWidgetProvider.updateAll(getApplication())
      showMessage("登录已过期，请重新登录；名称/常用/排序等配置已保留")
      return
    }
    showMessage(error.message?.takeIf(String::isNotBlank) ?: "请求失败")
  }

  private fun showMessage(message: String) {
    _uiState.update { it.copy(lastMessage = message) }
    _messages.tryEmit(message)
  }
}
