package com.example.autoclicker.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.autoclicker.data.model.IntervalMode
import com.example.autoclicker.util.PermissionHelper
import com.example.autoclicker.util.TimeFormatter

@Composable
fun MainRoute(
    viewModel: MainViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissionState()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    MainScreen(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onRefresh = viewModel::refreshPermissionState,
        onOpenOverlayPermission = { PermissionHelper.openOverlayPermissionSettings(context) },
        onOpenAccessibilitySettings = { PermissionHelper.openAccessibilitySettings(context) },
        onIntervalModeSelected = viewModel::updateIntervalMode,
        onSubmitFixedInterval = viewModel::submitFixedIntervalInput,
        onSubmitRandomInterval = viewModel::submitRandomIntervalInput,
        onOpenOverlay = viewModel::openOverlay,
        onCloseOverlay = viewModel::closeOverlay,
        onStart = viewModel::startClicking,
        onPause = viewModel::pauseClicking,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainScreen(
    uiState: MainUiState,
    snackbarHostState: SnackbarHostState,
    onRefresh: () -> Unit,
    onOpenOverlayPermission: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onIntervalModeSelected: (IntervalMode) -> Unit,
    onSubmitFixedInterval: (String) -> Unit,
    onSubmitRandomInterval: (String, String) -> Unit,
    onOpenOverlay: () -> Unit,
    onCloseOverlay: () -> Unit,
    onStart: () -> Unit,
    onPause: () -> Unit,
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    var fixedIntervalInput by rememberSaveable { mutableStateOf(uiState.intervalMs.toString()) }
    var randomMinInput by rememberSaveable { mutableStateOf(uiState.randomMinIntervalMs.toString()) }
    var randomMaxInput by rememberSaveable { mutableStateOf(uiState.randomMaxIntervalMs.toString()) }

    LaunchedEffect(uiState.intervalMs) {
        fixedIntervalInput = uiState.intervalMs.toString()
    }

    LaunchedEffect(uiState.randomMinIntervalMs, uiState.randomMaxIntervalMs) {
        randomMinInput = uiState.randomMinIntervalMs.toString()
        randomMaxInput = uiState.randomMaxIntervalMs.toString()
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Auto Click MVP") },
                actions = {
                    TextButton(onClick = onRefresh) {
                        Text("刷新")
                    }
                },
            )
        },
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState)
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SectionCard(title = "权限引导") {
                InfoRow(
                    label = "悬浮窗权限",
                    value = if (uiState.hasOverlayPermission) "已开启" else "未开启",
                )
                InfoRow(
                    label = "无障碍服务",
                    value = if (uiState.hasAccessibilityPermission) "已开启" else "未开启",
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = onOpenOverlayPermission,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("打开悬浮窗权限设置")
                    }
                    OutlinedButton(
                        onClick = onOpenAccessibilitySettings,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("打开无障碍设置")
                    }
                }
            }

            SectionCard(title = "当前任务状态") {
                InfoRow(label = "当前状态", value = uiState.statusLabel)
                InfoRow(label = "悬浮窗", value = if (uiState.isOverlayVisible) "显示中" else "未显示")
                InfoRow(label = "点击模式", value = if (uiState.intervalMode == IntervalMode.FIXED) "定时" else "随机")
                InfoRow(label = "点击次数", value = uiState.clickCount.toString())
                InfoRow(
                    label = "最近执行时间",
                    value = TimeFormatter.format(uiState.lastExecutedAt),
                )
            }

            SectionCard(title = "点击频率设置") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (uiState.intervalMode == IntervalMode.FIXED) {
                        Button(
                            onClick = { onIntervalModeSelected(IntervalMode.FIXED) },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("定时")
                        }
                        OutlinedButton(
                            onClick = { onIntervalModeSelected(IntervalMode.RANDOM) },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("随机")
                        }
                    } else {
                        OutlinedButton(
                            onClick = { onIntervalModeSelected(IntervalMode.FIXED) },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("定时")
                        }
                        Button(
                            onClick = { onIntervalModeSelected(IntervalMode.RANDOM) },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("随机")
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                if (uiState.intervalMode == IntervalMode.FIXED) {
                    OutlinedTextField(
                        value = fixedIntervalInput,
                        onValueChange = { newValue ->
                            fixedIntervalInput = newValue.filter { it.isDigit() }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("固定间隔（毫秒）") },
                        placeholder = { Text("例如 1000") },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                onSubmitFixedInterval(fixedIntervalInput)
                                keyboardController?.hide()
                            },
                        ),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = {
                            onSubmitFixedInterval(fixedIntervalInput)
                            keyboardController?.hide()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("保存定时间隔")
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "输入 1000 表示每隔 1000ms 点击一次。",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                } else {
                    OutlinedTextField(
                        value = randomMinInput,
                        onValueChange = { newValue ->
                            randomMinInput = newValue.filter { it.isDigit() }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("最小间隔（毫秒）") },
                        placeholder = { Text("例如 2000") },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Next,
                        ),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = randomMaxInput,
                        onValueChange = { newValue ->
                            randomMaxInput = newValue.filter { it.isDigit() }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("最大间隔（毫秒）") },
                        placeholder = { Text("例如 5000") },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                onSubmitRandomInterval(randomMinInput, randomMaxInput)
                                keyboardController?.hide()
                            },
                        ),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = {
                            onSubmitRandomInterval(randomMinInput, randomMaxInput)
                            keyboardController?.hide()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("保存随机区间")
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "每次点击前都会在最小和最大间隔之间随机取一个毫秒值。",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }

            SectionCard(title = "坐标显示") {
                InfoRow(
                    label = "X",
                    value = uiState.targetX?.toString() ?: "未记录",
                )
                InfoRow(
                    label = "Y",
                    value = uiState.targetY?.toString() ?: "未记录",
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "提示：长按悬浮球后再拖动到目标位置，松手会自动保存中心坐标；单击悬浮球会展开控制胶囊。",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }

            SectionCard(title = "控制区") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = onStart,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("开始")
                    }
                    OutlinedButton(
                        onClick = onPause,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("暂停")
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = onOpenOverlay,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("打开悬浮窗")
                    }
                    OutlinedButton(
                        onClick = onCloseOverlay,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("关闭悬浮窗")
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(modifier = Modifier.height(2.dp))
            content()
        }
    }
}

@Composable
private fun InfoRow(
    label: String,
    value: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
        )
    }
}
