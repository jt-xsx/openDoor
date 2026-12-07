package top.rpone.qinlinopen.ui.main

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test
import top.rpone.qinlinopen.data.DoorEntry
import top.rpone.qinlinopen.data.DoorKey

class MainScreenTest {
  @get:Rule val composeTestRule = createAndroidComposeRule<ComponentActivity>()

  @Test
  fun tappingAKeyCardOpensThatDoorDirectly() {
    val entry = DoorEntry(DoorKey("1", "示例小区", "2", "示例门"))
    var openedEntry: DoorEntry? = null
    composeTestRule.setContent {
      MainScreen(
        state = MainScreenUiState(loggedIn = true, doors = listOf(entry)),
        onPhoneChange = {},
        onCodeChange = {},
        onSendCode = {},
        onLogin = {},
        onRefresh = {},
        onOpenDoor = { openedEntry = it },
        onMoveDoor = { _, _ -> },
        onDoorOrderChanged = {},
        onRenameDoor = { _, _ -> },
        onToggleFavorite = {},
        onToggleDisabled = {},
        onLogout = {},
      )
    }

    composeTestRule.onNodeWithText("示例门").assertExists().performClick()
    composeTestRule.onNodeWithText("示例小区").assertExists()
    composeTestRule.onNodeWithText("请先选择钥匙").assertDoesNotExist()
    composeTestRule.runOnIdle { assert(openedEntry?.id == entry.id) }
  }
}
