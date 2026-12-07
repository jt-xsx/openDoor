package top.rpone.qinlinopen.ui.main

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import kotlinx.coroutines.launch
import top.rpone.qinlinopen.R
import top.rpone.qinlinopen.data.DoorEntry
import top.rpone.qinlinopen.data.DoorKey
import top.rpone.qinlinopen.widget.DoorWidgetProvider

@Suppress("UNUSED_PARAMETER")
@Composable
fun MainScreen(
  onItemClick: (NavKey) -> Unit,
  modifier: Modifier = Modifier,
  viewModel: MainScreenViewModel = viewModel(),
) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val context = LocalContext.current
  LaunchedEffect(viewModel) {
    viewModel.messages.collect { message ->
      Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }
  }
  MainScreen(
    state = state,
    onPhoneChange = viewModel::setPhone,
    onCodeChange = viewModel::setSecurityCode,
    onSendCode = viewModel::sendSecurityCode,
    onLogin = viewModel::login,
    onRefresh = viewModel::refreshDoors,
    onOpenDoor = viewModel::openDoor,
    onMoveDoor = viewModel::moveDoor,
    onDoorOrderChanged = viewModel::persistDoorOrder,
    onRenameDoor = viewModel::renameDoor,
    onToggleFavorite = { viewModel.toggleFavorite(it.id) },
    onToggleDisabled = { viewModel.toggleDisabled(it.id) },
    onLogout = viewModel::logout,
    modifier = modifier,
  )
}

@Composable
internal fun MainScreen(
  state: MainScreenUiState,
  onPhoneChange: (String) -> Unit,
  onCodeChange: (String) -> Unit,
  onSendCode: () -> Unit,
  onLogin: () -> Unit,
  onRefresh: () -> Unit,
  onOpenDoor: (DoorEntry) -> Unit,
  onMoveDoor: (Int, Int) -> Unit,
  onDoorOrderChanged: () -> Unit,
  onRenameDoor: (String, String?) -> Unit,
  onToggleFavorite: (DoorEntry) -> Unit,
  onToggleDisabled: (DoorEntry) -> Unit,
  onLogout: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val versionLabel = remember(context) { appVersionLabel(context) }
  val listState = rememberLazyListState()
  val coroutineScope = rememberCoroutineScope()
  val reorderState = remember(listState) { DoorReorderState(listState) }
  var menuEntry by remember { mutableStateOf<DoorEntry?>(null) }
  var renameEntry by remember { mutableStateOf<DoorEntry?>(null) }
  var renameText by remember { mutableStateOf("") }

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    state = listState,
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Text("sfpOpen", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
    }

    if (!state.loggedIn) {
      item {
        Text("登录", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
      }
      item {
        OutlinedTextField(
          value = state.phone,
          onValueChange = onPhoneChange,
          modifier = Modifier.fillMaxWidth(),
          enabled = !state.busy,
          label = { Text("手机号") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
          singleLine = true,
        )
      }
      item {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
          OutlinedTextField(
            value = state.securityCode,
            onValueChange = onCodeChange,
            modifier = Modifier.weight(1f),
            enabled = !state.busy,
            label = { Text("短信验证码") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
          )
          Spacer(Modifier.width(8.dp))
          OutlinedButton(onClick = onSendCode, enabled = !state.busy) { Text("发送") }
        }
      }
      item {
        Button(
          onClick = onLogin,
          modifier = Modifier.fillMaxWidth().height(52.dp),
          enabled = !state.busy,
        ) {
          Text("登录并读取钥匙")
        }
      }
      item {
        Text(
          "本软件由sfp制作，仅限内部使用。",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      item {
        Text(
          "当前版本 $versionLabel",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      item {
        Text("测试钥匙", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
      }
      items(state.doors, key = { it.id }) { entry ->
        val testVisual =
          when (entry.id) {
            state.openingDoorId -> DoorKeyVisual.Loading
            state.successfulDoorId -> DoorKeyVisual.Success
            else -> DoorKeyVisual.Normal
          }
        DoorKeyButton(
          entry = entry,
          enabled = !state.busy,
          onClick = { onOpenDoor(entry) },
          visual = testVisual,
          dimmed = entry.disabled,
          onMenu = { menuEntry = entry },
        )
      }
      item {
        Text(
          "未登录时可先用它体验：自定义名称、设为常用、禁用、拖动排序、绑定桌面组件；点击只做模拟开门，不会真的开门。",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      state.lastMessage?.let { last ->
        item {
          Text(
            "上次操作：$last",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    } else {
      // ---- 常用钥匙 ----
      item {
        Text("常用", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
      }
      item {
        if (state.favorites.isEmpty()) {
          Text(
            "还没有常用钥匙。点钥匙右侧 ⋮ →「设为常用」，就可以在这里一键开门。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        } else {
          LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            items(state.favorites, key = { it.id }) { entry ->
              OutlinedButton(onClick = { onOpenDoor(entry) }, enabled = !state.busy) {
                Text("★ ${entry.displayName}")
              }
            }
          }
        }
      }

      // ---- 全部钥匙 ----
      item {
        Column(modifier = Modifier.fillMaxWidth()) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              "钥匙（${state.doors.size}）",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.SemiBold,
            )
            OutlinedButton(onClick = onRefresh, enabled = !state.busy) { Text("刷新") }
          }
          Text(
            "点 ⋮ 或长按钥匙：自定义名称 / 设为常用 / 禁用；长按右侧手柄可拖动排序。\n" +
              "接口返回成功＝指令已下发，门禁响应可能延迟 1–3 秒；没反应可稍等再点一次（失败会自动重试）。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      itemsIndexed(state.doors, key = { _, entry -> entry.id }) { index, entry ->
        val itemIndex = FIRST_DOOR_ITEM_INDEX + index
        val dragging = reorderState.draggedItemIndex == itemIndex
        val visual =
          when (entry.id) {
            state.openingDoorId -> DoorKeyVisual.Loading
            state.successfulDoorId -> DoorKeyVisual.Success
            else -> DoorKeyVisual.Normal
          }
        DoorKeyButton(
          entry = entry,
          enabled = !state.busy,
          onClick = { onOpenDoor(entry) },
          visual = visual,
          dimmed = entry.disabled,
          onMenu = { menuEntry = entry },
          modifier =
            Modifier.zIndex(if (dragging) 1f else 0f).graphicsLayer {
              translationY = if (dragging) reorderState.draggedDistance else 0f
            },
          dragHandle = {
            Icon(
              painter = painterResource(R.drawable.ic_drag_handle),
              contentDescription = "长按拖动排序",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier =
                Modifier.size(40.dp).padding(8.dp).pointerInput(entry.id, state.busy) {
                  if (!state.busy) {
                    detectDragGesturesAfterLongPress(
                      onDragStart = { reorderState.start(itemIndex) },
                      onDragCancel = {
                        if (reorderState.end()) onDoorOrderChanged()
                      },
                      onDragEnd = {
                        if (reorderState.end()) onDoorOrderChanged()
                      },
                      onDrag = { change, dragAmount ->
                        change.consume()
                        val scroll =
                          reorderState.dragBy(
                            delta = dragAmount.y,
                            doorCount = state.doors.size,
                            onMove = onMoveDoor,
                          )
                        if (scroll != 0f) {
                          coroutineScope.launch { listState.scrollBy(scroll) }
                        }
                      },
                    )
                  }
                },
            )
          },
        )
      }

      state.lastMessage?.let { last ->
        item {
          Text(
            "上次操作：$last",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      item {
        OutlinedButton(
          onClick = {
            val manager = AppWidgetManager.getInstance(context)
            val supported =
              Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                manager.isRequestPinAppWidgetSupported
            if (!supported) {
              Toast.makeText(context, "请从桌面的小组件列表添加 sfpOpen", Toast.LENGTH_LONG).show()
            } else {
              context.startActivity(
                Intent(Intent.ACTION_MAIN)
                  .addCategory(Intent.CATEGORY_HOME)
                  .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
              )
              val applicationContext = context.applicationContext
              Handler(Looper.getMainLooper()).postDelayed(
                {
                  val requested =
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                      AppWidgetManager.getInstance(applicationContext).requestPinAppWidget(
                        ComponentName(applicationContext, DoorWidgetProvider::class.java),
                        null,
                        null,
                      )
                    } else {
                      false
                    }
                  if (!requested) {
                    Toast.makeText(
                        applicationContext,
                        "请从桌面的小组件列表添加 sfpOpen",
                        Toast.LENGTH_LONG,
                      )
                      .show()
                  }
                },
                350,
              )
            }
          },
          modifier = Modifier.fillMaxWidth(),
          enabled = !state.busy && state.doors.isNotEmpty(),
        ) {
          Text("添加桌面小组件")
        }
      }

      item {
        HorizontalDivider()
        Spacer(Modifier.height(4.dp))
        OutlinedButton(onClick = onLogout, enabled = !state.busy) { Text("退出登录") }
      }

      item {
        Text(
          "sfpOpen $versionLabel",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.fillMaxWidth(),
          textAlign = TextAlign.Center,
        )
      }
    }

  }

  // ---- 钥匙操作菜单 ----
  menuEntry?.let { entry ->
    AlertDialog(
      onDismissRequest = { menuEntry = null },
      title = { Text(entry.displayName) },
      text = {
        Column {
          Text(
            entry.key.communityName.ifBlank { "小区 ${entry.key.communityId}" } +
              " · 编号 ${entry.key.doorControlId}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          TextButton(
            onClick = {
              renameText = entry.prefs.label.orEmpty()
              renameEntry = entry
              menuEntry = null
            }
          ) {
            Text("自定义名称…")
          }
          TextButton(
            onClick = {
              onToggleFavorite(entry)
              menuEntry = null
            }
          ) {
            Text(if (entry.favorite) "取消常用" else "设为常用")
          }
          TextButton(
            onClick = {
              onToggleDisabled(entry)
              menuEntry = null
            }
          ) {
            Text(if (entry.disabled) "启用这把钥匙" else "禁用这把钥匙")
          }
        }
      },
      confirmButton = { TextButton(onClick = { menuEntry = null }) { Text("关闭") } },
    )
  }

  // ---- 重命名对话框 ----
  renameEntry?.let { entry ->
    AlertDialog(
      onDismissRequest = { renameEntry = null },
      title = { Text("自定义名称") },
      text = {
        Column {
          OutlinedTextField(
            value = renameText,
            onValueChange = { renameText = it.take(24) },
            label = { Text("名称，留空则用原名") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          Spacer(Modifier.height(8.dp))
          Text(
            "原名：${entry.key.doorName}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          TextButton(
            onClick = {
              onRenameDoor(entry.id, null)
              renameEntry = null
            }
          ) {
            Text("恢复原名")
          }
        }
      },
      confirmButton = {
        TextButton(
          onClick = {
            onRenameDoor(entry.id, renameText)
            renameEntry = null
          }
        ) {
          Text("保存")
        }
      },
      dismissButton = { TextButton(onClick = { renameEntry = null }) { Text("取消") } },
    )
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun DoorKeyButton(
  entry: DoorEntry,
  enabled: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  visual: DoorKeyVisual = DoorKeyVisual.Normal,
  dimmed: Boolean = false,
  dragHandle: (@Composable () -> Unit)? = null,
  onMenu: (() -> Unit)? = null,
) {
  Card(
    modifier =
      modifier
        .fillMaxWidth()
        .graphicsLayer(alpha = if (dimmed) 0.45f else 1f)
        .combinedClickable(
          enabled = enabled,
          onClick = onClick,
          onLongClick = onMenu,
        ),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(modifier = Modifier.size(24.dp), contentAlignment = Alignment.Center) {
        when (visual) {
          DoorKeyVisual.Normal ->
            Icon(
              painter = painterResource(R.drawable.ic_lock_open),
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurface,
            )
          DoorKeyVisual.Loading ->
            CircularProgressIndicator(
              modifier = Modifier.size(22.dp),
              strokeWidth = 2.dp,
              color = MaterialTheme.colorScheme.onSurface,
            )
          DoorKeyVisual.Success ->
            Icon(
              painter = painterResource(R.drawable.ic_check_circle),
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurface,
            )
        }
      }
      Spacer(Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(entry.displayName, fontWeight = FontWeight.Medium)
        val subtitle =
          buildString {
            if (entry.key.communityName.isNotBlank()) append(entry.key.communityName)
            if (entry.prefs.label?.isNotBlank() == true) {
              if (isNotEmpty()) append(" · ")
              append("原名 ${entry.key.doorName}")
            }
            if (entry.disabled) {
              if (isNotEmpty()) append(" · ")
              append("已禁用")
            }
          }
        if (subtitle.isNotBlank()) {
          Text(
            subtitle,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
          )
        }
      }
      if (entry.favorite) {
        Text("★", color = MaterialTheme.colorScheme.primary)
      }
      if (onMenu != null) {
        Box(
          modifier = Modifier.size(40.dp).clickable(onClick = onMenu),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            "⋮",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
      dragHandle?.invoke()
    }
  }
}

internal enum class DoorKeyVisual {
  Normal,
  Loading,
  Success,
}

private class DoorReorderState(private val listState: LazyListState) {
  var draggedItemIndex by mutableIntStateOf(-1)
    private set

  var draggedDistance by mutableFloatStateOf(0f)
    private set

  private var moved = false

  fun start(itemIndex: Int) {
    draggedItemIndex = itemIndex
    draggedDistance = 0f
    moved = false
  }

  fun dragBy(delta: Float, doorCount: Int, onMove: (Int, Int) -> Unit): Float {
    val draggedItem =
      listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == draggedItemIndex }
        ?: return 0f
    draggedDistance += delta

    val startOffset = draggedItem.offset + draggedDistance
    val endOffset = startOffset + draggedItem.size
    val doorRange = FIRST_DOOR_ITEM_INDEX until (FIRST_DOOR_ITEM_INDEX + doorCount)
    val target =
      listState.layoutInfo.visibleItemsInfo.firstOrNull { candidate ->
        candidate.index in doorRange &&
          candidate.index != draggedItemIndex &&
          if (draggedDistance > 0) {
            endOffset > candidate.offset + candidate.size / 2f && draggedItem.offset < candidate.offset
          } else {
            startOffset < candidate.offset + candidate.size / 2f && draggedItem.offset > candidate.offset
          }
      }

    if (target != null) {
      onMove(
        draggedItemIndex - FIRST_DOOR_ITEM_INDEX,
        target.index - FIRST_DOOR_ITEM_INDEX,
      )
      draggedItemIndex = target.index
      draggedDistance += draggedItem.offset - target.offset
      moved = true
    }

    val layout = listState.layoutInfo
    return when {
        startOffset < layout.viewportStartOffset -> startOffset - layout.viewportStartOffset
        endOffset > layout.viewportEndOffset -> endOffset - layout.viewportEndOffset
        else -> 0f
      }
      .coerceIn(-32f, 32f)
  }

  fun end(): Boolean {
    val wasMoved = moved
    draggedItemIndex = -1
    draggedDistance = 0f
    moved = false
    return wasMoved
  }
}

/** 列表前 4 项：标题、常用标题、常用区、钥匙标题。 */
private const val FIRST_DOOR_ITEM_INDEX = 4

/** 读取应用版本号（名称 + versionCode），用于在界面上展示。 */
private fun appVersionLabel(context: android.content.Context): String =
  runCatching {
    val info = context.packageManager.getPackageInfo(context.packageName, 0)
    @Suppress("DEPRECATION")
    val code =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode
      else info.versionCode.toLong()
    "v${info.versionName}（$code）"
  }
  .getOrDefault("未知")
