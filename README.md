# sfpOpen

非官方、开源的 Android **qinlin 开门**客户端（sfpOpen 定制版），基于 [rponeawa/QinlinOpen](https://github.com/rponeawa/QinlinOpen)（MIT）二次开发。

通过账号短信验证码登录，直接调用开门接口，不使用无障碍服务、坐标点击、界面自动化或悬浮窗。

> ⚠️ **与qinlin 官方无关**。开门能力涉及门禁安全，请只在自己的门禁权限范围内使用，并自行评估当地法律法规、平台条款与合规风险。

## 参考代码来源

本项目是二次开发，**不是从零实现**，参考/继承的代码来源如下：

| 来源 | 用途 | 许可 |
| --- | --- | --- |
| [rponeawa/QinlinOpen](https://github.com/rponeawa/QinlinOpen) | 工程骨架、Compose 界面、`QinlinApi` 的接口封装（登录、签名 `sign`、手机号 AES 加密）、`SecureStore` 加密存储、桌面组件基础 | MIT |
| qinlin 接口 `mobileapi3.qinlinkeji.com/api/*` | 开门/取门接口（签名盐、appsecret 等常量来自上述公开仓库） | 非开源，仅按现有公开资料使用 |

在上游基础上的主要改动见 [本地定制](#本地定制与上游差异)。

> 如果你只是想要一个现成能用的客户端，请直接编译；**本仓库不提供 Releases 或预编译 APK**，请自行构建。

## 本地定制（与上游差异）

- 应用名 **sfpOpen**、自有图标（门/钥匙，`artwork/` 下为源图）
- 自定义钥匙名称（同步到列表、常用区、桌面组件）
- 常用钥匙置顶快捷区、拖动排序、禁用（禁用项置灰且不参与开门与组件选择）
- 桌面组件固定 **1×1**，配置页可选**单元内显示大小：小 / 中 / 大**；底图使用原图（含背景与发光）
- 开门成功音效 `res/raw/door_open.wav`
- 未登录时的**测试钥匙**（仅模拟开门，不请求接口）
- 取门改为 `queryAllUserDoorByCache`（全部钥匙），失败回退 `queryUserDoorByCacheNew`
- 界面显示当前版本号

## 功能

- 手机号 + 短信验证码登录（接口请求带签名与手机号加密）
- 拉取账号下 **全部钥匙**（`queryAllUserDoorByCache`）；若该接口不可用会回退到常用钥匙接口
- 点钥匙即开门；长按或点 ⋮ 打开操作面板
- **自定义名称**：给每把钥匙设别名，同步到列表、常用区、桌面组件
- **常用区**：置顶快捷按钮，一键开门
- **自定义排序**：拖动排序，顺序同步到桌面组件选择列表
- **禁用**：禁用后置灰不可开门，组件选择列表也会隐藏
- **1×1 桌面组件**：固定一个格子，可绑任意钥匙；配置页可选「单元内显示大小：小 / 中 / 大」；组件底图为原图（含背景与发光）
- **开门成功音效**（App 内与组件都生效）
- **测试钥匙**：未登录也能体验改名/常用/禁用/排序/绑定组件，点击只做模拟开门
- 界面显示当前版本号
- **配置持久化**：钥匙名称、常用、禁用、排序保存在本机明文配置里（登录会话单独加密存放）。
  会话过期、退出登录都不会丢；登录会话不参与系统备份，本机配置会随系统备份/换机迁移

## 截图

![界面与组件](docs/preview.png)

## 构建

> 本仓库**不发布 Releases / 预编译 APK**，所有产物请按下面的步骤自行编译。

环境要求：

- JDK 17 及以上（用 JDK 21 编译、输出 JVM 17 字节码也可以）
- Android SDK：compileSdk 36、build-tools 36.x
- Gradle 9.1（仓库自带 wrapper，首次构建会自行下载）

```bash
# 调试包（免签名，可直接安装体验）
./gradlew assembleDebug
# 产物：app/build/outputs/apk/debug/app-debug.apk

# 未配置签名时的 release 包（未签名，需要自行签名才能安装）
./gradlew assembleRelease
```

### 发布签名

仓库**不包含**签名密钥。要出正式签名的 release 包，把密钥放在仓库外，然后通过 `gradle.properties` 或环境变量提供：

| 配置项 | 环境变量 | 说明 |
| --- | --- | --- |
| `sfp.keystore` | `SFP_KEYSTORE` | 密钥库路径（jks/keystore） |
| `sfp.keystorePassword` | `SFP_KEYSTORE_PASSWORD` | 密钥库口令 |
| `sfp.keyAlias` | `SFP_KEY_ALIAS` | 别名，默认 `sfpopen` |
| `sfp.keyPassword` | `SFP_KEY_PASSWORD` | 别名口令 |

```properties
# ~/.gradle/gradle.properties（不要提交到仓库）
sfp.keystore=/path/to/your.jks
sfp.keystorePassword=******
sfp.keyAlias=sfpopen
sfp.keyPassword=******
```

```bash
./gradlew assembleRelease
# 产物：app/build/outputs/apk/release/app-release.apk
```

## 目录结构

```
app/src/main/java/top/rpone/qinlinopen/
├── data/       QinlinApi（接口与签名）、SecureStore（本地加密存储）、KeyPreferences、TestKeys
├── ui/main/    Compose 主界面、ViewModel
├── widget/     1×1 桌面组件与配置页
└── util/       DoorSound（开门音效）

artwork/        图标源图（app-icon.png / key.png）
tools/          图标、音效、预览图生成脚本（Pillow）
app/src/androidTest/  组件三档尺寸渲染测试
```

重新生成图标与音效：

```bash
python tools/make_icons.py   # 生成 mipmap / 组件底图，需要 Pillow
python tools/make_sound.py   # 生成 res/raw/door_open.wav
```

## 测试

```bash
./gradlew test                      # 单元测试
./gradlew connectedDebugAndroidTest  # 组件布局渲染测试（需连接设备/模拟器）
```

## 常见问题：提示成功但门没开？

接口返回成功（`code=0` 且 `openDoorState=1`）只代表服务端**已受理并下发**指令，**不代表门禁控制器已经执行**。

- 门禁设备通常处于休眠，首次指令在唤醒/弱信号时可能丢失，重试往往就能开；
- 楼栋设备离线、欠费、信号差时也会「成功但没反应」；
- 建议：点完等 1–3 秒观察；没反应再点一次；避免快速连点（可能触发服务端限频）；
- 本项目对**失败请求**会自动重试最多 3 次；成功请求不会重试（避免重复开门）；
- App 内「上次操作」小字会显示服务端返回的原文，便于判断是「已下发」还是「失败」。

## 免责声明

- 本项目仅供学习与个人自用，**非官方客户端**，与qinlin 官方及其关联方无任何关系。
- 接口地址、签名盐、appsecret 等常量来自公开的上游仓库；如相关方提出要求，维护者可移除相关代码。
- 请勿用于未授权的开门行为；由此产生的一切后果由使用者自行承担。
- 本项目按 MIT 协议「按原样」提供，不附带任何担保。

## 许可

MIT License，见 [LICENSE](LICENSE)。

上游：[rponeawa/QinlinOpen](https://github.com/rponeawa/QinlinOpen)（MIT，Copyright (c) 2026 Qinlin Open contributors）。本仓库在原项目基础上的修改同样以 MIT 发布。
