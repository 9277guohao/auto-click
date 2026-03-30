# Auto Click

一个基于 Android 原生技术栈实现的悬浮窗自动点击 MVP。

当前版本聚焦以下能力：

- 通过 `WindowManager` 显示可拖动悬浮球
- 拖动结束后记录当前屏幕坐标
- 通过 `AccessibilityService` 在指定坐标执行手势点击
- 通过 `Foreground Service` 以固定频率重复执行点击
- 通过 `Room` 保存坐标、点击频率、运行状态、点击次数、最近执行时间
- 使用 `Jetpack Compose + MVVM + Coroutines + Flow + Hilt` 组织项目

## 技术栈

- Kotlin
- Jetpack Compose
- MVVM
- Coroutines + Flow
- Room
- Hilt
- AccessibilityService
- Foreground Service
- WindowManager Overlay

## 如何运行

1. 使用 Android Studio 打开项目根目录 `auto-click`
2. 等待 Gradle Sync 完成
3. 连接 Android 真机或可用模拟器
4. 运行 `app` 模块

说明：

- 该项目目标是 Android 原生 MVP，不包含后端、登录、云同步和复杂 UI
- 当前仓库已补齐 Gradle wrapper 配置；如果本机首次打开时 Android Studio 提示下载 Gradle/JDK，按 IDE 引导安装即可

## 首次使用步骤

1. 打开 App
2. 点击“打开悬浮窗权限设置”，为应用授予悬浮窗权限
3. 点击“打开无障碍设置”，手动启用 `Auto Click Accessibility`
4. 回到 App，点击“打开悬浮窗”
5. 将悬浮球拖到目标位置，抬手后会自动保存当前位置坐标
6. 选择点击间隔
7. 点击“开始”
8. 点击“暂停”结束自动点击

## 需要的权限

### 1. 悬浮窗权限

- 用途：显示可拖动悬浮球
- 入口：系统悬浮窗授权页

### 2. 无障碍服务

- 用途：通过 `dispatchGesture` 执行屏幕点击
- 入口：系统无障碍设置页
- 注意：必须由用户手动开启，应用无法静默授予

### 3. 前台服务

- 用途：让重复点击任务在运行时更稳定
- 注意：Android 14 及以上系统对前台服务类型更严格，本项目使用 `specialUse` 作为 MVP 演示方案

### 4. 通知权限

- 用途：显示前台服务通知
- 注意：Android 13 及以上建议手动允许通知，否则通知栏展示可能受限

## 当前版本限制

1. 只能执行单点固定频率点击，不支持多点脚本、滑动、条件判断
2. 悬浮球记录的是当前屏幕像素坐标，不做分辨率换算和场景校准
3. 某些系统页面、受保护页面、游戏防作弊环境或安全输入界面，`AccessibilityService` 手势可能失效
4. 无障碍服务必须手动开启，且系统随时可能因省电策略或厂商 ROM 限制回收相关能力
5. Overlay 当前是最小 MVP 版本，只做小圆点，尚未做十字准星、吸边、磁吸、长按菜单等功能

## 目录说明

主要目录如下：

- `app/src/main/java/com/example/autoclicker/ui`：Compose 页面与 ViewModel
- `app/src/main/java/com/example/autoclicker/service`：无障碍服务、前台服务、点击循环
- `app/src/main/java/com/example/autoclicker/overlay`：悬浮窗实现
- `app/src/main/java/com/example/autoclicker/data`：Room 与 Repository
- `app/src/main/java/com/example/autoclicker/di`：Hilt 依赖注入
- `app/src/main/java/com/example/autoclicker/util`：权限检查、通知、桥接工具

## 后续扩展建议

1. 支持多坐标任务和任务列表
2. 支持按压时长、点击次数上限、启动延迟
3. 将悬浮球升级为十字准星、吸边悬浮窗和悬浮控制面板
4. 增加任务日志列表和导出能力
5. 增加分辨率适配、方向变化监听与坐标校准
