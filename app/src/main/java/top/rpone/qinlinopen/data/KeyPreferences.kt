package top.rpone.qinlinopen.data

/**
 * 每把钥匙的本地偏好：自定义标签、是否常用、是否禁用。
 * 只存在本机（SecureStore 加密），不上传服务端。
 */
data class KeyPrefs(
  val label: String? = null,
  val favorite: Boolean = false,
  val disabled: Boolean = false,
)

/** 钥匙 + 本地偏好，UI 与小组件都用它。 */
data class DoorEntry(val key: DoorKey, val prefs: KeyPrefs = KeyPrefs()) {

  val id: String
    get() = key.stableId

  /** 有自定义标签就用标签，否则用接口返回的门口名。 */
  val displayName: String
    get() = prefs.label?.takeIf { it.isNotBlank() } ?: key.doorName

  val favorite: Boolean
    get() = prefs.favorite

  val disabled: Boolean
    get() = prefs.disabled

  fun withPrefs(prefs: KeyPrefs) = copy(prefs = prefs)
}
