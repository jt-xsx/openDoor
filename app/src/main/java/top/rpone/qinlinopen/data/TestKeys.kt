package top.rpone.qinlinopen.data

/**
 * 未登录时用于体验界面的测试钥匙。
 * 它只存在于本机：开门动作是模拟的，不会请求服务端，也不会真的开门。
 */
object TestKeys {

  const val TEST_COMMUNITY_ID = "test"

  val demo =
    DoorKey(
      communityId = TEST_COMMUNITY_ID,
      communityName = "测试小区",
      doorControlId = "test-door-1",
      doorName = "测试钥匙",
    )

  fun isTest(key: DoorKey): Boolean = key.communityId == TEST_COMMUNITY_ID

  fun entry(store: SecureStore): DoorEntry =
    DoorEntry(demo, store.loadKeyPrefs()[demo.stableId] ?: KeyPrefs())
}
