# 证录 EviRecord

极简的 Android 后台录像工具（摄像头）：熄屏/锁屏继续录、应用锁、按本机摄像头能力自定义画质、把录像一键移到系统相册。

> Android 11+（minSdk 30） · Kotlin + Jetpack Compose · Camera2 + MediaRecorder
>
> 已在一加 PLR110（Android 17）上实测；代码不依赖 ColorOS 专有 API，其他机型可侧载使用（见「兼容性」）。

## 功能

- **熄屏后台录像**：前台服务 + WakeLock + Camera2 + MediaRecorder，开始后锁屏/熄屏继续录；录像不依赖 Activity 预览 Surface。
- **应用锁**：系统原生 BiometricPrompt，指纹/人脸 + 设备密码回退；冷启动、切后台超过 30 秒回前台时验证。
- **画质档位**：省空间 720p30 / 2 Mbps、均衡 1080p60 / 5 Mbps、高画质 1080p60 / 10 Mbps、自定义。
- **按本机能力自定义**：读取后置摄像头的录像尺寸、帧率、H.264/HEVC 编码器与码率范围；自定义档位可选分辨率（常见 4K/1080p/720p 优先）、帧率（24/30/60，按尺寸能力过滤）、码率；预设档位在本机不支持时会显示回退提示，服务端也会自动回退并提示。
- **音频**：麦克风 AAC 128 kbps，可关闭（关闭后静音录像、不请求麦克风权限）。
- **分段续录**：每 4 GB 或 60 分钟自动切段（MediaRecorder.setNextOutputFile），可关闭；若机型不支持该 API（例如一加 Android 17 返回 -38），自动回退为单文件长录并在首页提示。
- **存储保护**：剩余空间不足 200 MB 时自动停止并震动，不自动删除旧文件。
- **震动提示**：开始/停止各短震 50 ms，可关。
- **运行日志**：录制相关的回退/错误/启停提示写入「设置 → 运行日志」，不再从桌面图标弹出 Toast；通过录像图标启动/停止只保留震动与日志。
- **通知**：前台服务使用 IMPORTANCE_MIN 渠道；Android 13+ 不申请通知权限，通知栏不显示；旧系统显示静默通知。Android 12+ 的相机隐私指示（绿点/相机图标）由系统强制显示。
- **保存位置**：内部存储 Movies/QuickRec（应用专属目录，相册不可见）。
- **录像列表**：显示时长 · 大小 · 日期；点击用系统播放器播放；可删除；支持「移到相册」单个/全部（写入 MediaStore 的 Movies/EviRecord，成功后删除应用目录原文件，失败自动回滚）。
- **多语言**：跟随系统 / 中文 / English；中文系统显示「证录 EviRecord」，其他语言显示「EviRecord」。
- **首页**：一屏不滚动布局，竖屏单列、横屏双栏，底部按钮始终完整显示。
- **额外的录像图标**：activity-alias 真实 launcher 入口（不是快捷方式，无来源角标）；8 套伪装预设（设置/日历/时钟/计算器/天气/文件管理/备忘录/系统更新），默认「系统更新」；点击开始、再点停止；设置里可切换预设，也可关闭「显示录像图标」隐藏。
- **静音联动**：设置里「点击录像图标启动时开启静音模式」；通过录像图标开始录制时把铃声/通知/系统音量调到 0，停止时恢复原值。不进入系统勿扰，因此不会出现勿扰状态栏图标或“已开启勿扰免打扰”归属提示；需要时可改用手动控制中心勿扰。

## 重要提醒

- **不要在桌面长按录像图标点「卸载」**。录像图标（activity-alias）与主程序属于同一个 APK 包，卸载它会卸载整个应用，连同应用私有目录中的录像。想隐藏录像图标，请到 应用内 → 设置 → 录像图标 → 关闭「显示录像图标」。
- 应用锁在没有录入生物识别/设备密码的设备上会自动跳过验证；有锁屏密码/指纹的设备会正常弹出系统验证。
- 分段能力取决于机型；不支持时自动单文件长录（现代系统 + 内部存储下没有 4 GB 限制）。
- 录制他人请遵守当地法律法规，确保你有合法授权。

## 下载与安装

- 最新版本：[Releases](https://github.com/20210717/EviRecord/releases/latest)（APK：EviRecord-v1.7.1.apk）
- 或命令行：

```
adb install -r EviRecord-v1.7.1.apk
```

v1.7.1 起使用正式 release 证书签名（见「签名」）。v1.7.0 及以前为 debug 签名，已装旧版需卸载后安装新版。

## 使用提示

1. 首次进入并解锁后会自动请求相机 + 麦克风权限（只请求一次；之后点开始录制会再次请求）。
2. 首次进入会弹出分段续录说明：分段取决于机型，不支持时自动单文件长录，建议先录一小段测试；是否回退会记录在运行日志。
3. 点首页圆形按钮开始，随后锁屏/熄屏会继续录；停止时解锁回到应用点停止即可。
3. 国产 ROM 建议在系统设置里把应用设为「无限制」、允许自启动，否则熄屏后可能被杀。
4. 想要录像图标开启静音：先在 设置 → 录像图标 打开「点击录像图标启动时开启静音模式」开关（不需要勿扰访问权限）。
5. 想把录像移到系统相册：录像列表 → 单条「移到相册」或顶部「全部移到相册」，目标为 Movies/EviRecord。
6. 想换录像图标样式：设置 → 录像图标 → 选 8 套预设之一（切换会重置该图标在桌面的位置；录制中禁止切换）。

## 构建

环境：JDK 17、Android SDK Platform 34、Build-Tools 34.0.0。

```bash
git clone https://github.com/20210717/EviRecord.git
cd EviRecord
./gradlew assembleRelease        # Windows: gradlew.bat assembleRelease
```

- 首次构建前在项目根目录创建 local.properties（不要提交）：sdk.dir=/path/to/Android/Sdk；或设置环境变量 ANDROID_HOME。
- 产物：app/build/outputs/apk/release/app-release.apk。
- 发布构建读取项目根目录的 keystore.properties（本地文件，不提交）使用正式签名；文件不存在时回退 debug 签名。字段：storeFile、storePassword、keyAlias、keyPassword。

## 技术栈

- Kotlin 1.9.24，AGP 8.4.2，Gradle 8.7，JDK 17
- compileSdk/targetSdk 34，minSdk 30（Android 11+）
- Jetpack Compose BOM 2024.06.00 + Material3，系统原生 BiometricPrompt
- Camera2 + MediaRecorder + 前台服务（camera|microphone）
- MediaStore 写入相册；当前桌面录像图标使用 activity-alias

## 兼容性

- 支持 Android 11+（API 30+）；目标 SDK 34。
- 已实测：一加 PLR110 / Android 17（1080p60 HEVC、熄屏录制、应用锁、自定义 720p30、静音联动、移到相册、activity-alias 图标）。
- 没有调用 ColorOS 专有 API；保留 com.android.launcher.permission.INSTALL_SHORTCUT 只为兼容部分国产桌面的快捷方式权限，原生 Android 上无副作用。
- 不同 ROM 的差异：后台保活/自启动策略、launcher 如何展示额外的 activity-alias 图标（桌面或应用抽屉）、通知栏是否显示前台服务通知、来源角标等，均由系统/桌面决定。发布给其他机型前建议在 2–3 个品牌上实测。

## 签名

- **v1.7.1 起**：正式 release 证书，RSA 2048；证书 SHA-256：E6:67:EE:CB:D6:42:ED:9C:B2:48:D3:84:B5:9B:D4:3E:48:B7:BF:93:4F:DB:3D:58:77:8B:EF:53:5E:DC:FD:81。
- **v1.7.0 及以前**：Android debug 证书（SHA-256：f8bd5c3c9b4a6bdfc22e3791c973e943a44e7dcd9197bf56a1ba1533d7ebb8be）。
- 两个签名不同：装过 v1.7.0 及以前 debug 版的设备，需要先卸载旧版再安装 v1.7.1（卸载会删除应用私有录像与设置；已移到相册的录像不受影响）。
- 密钥库与口令不提交到仓库；构建机本地使用 keystore.properties（已加入 .gitignore）。

## 版本记录

- **v1.7.3**（versionCode 10）：勿扰联动改为静音模式（铃声/通知/系统音量调 0，停止恢复），不再进入系统勿扰，不显示勿扰图标/归属提示。
- **v1.7.2**（versionCode 9）：录制提示改为应用内运行日志，桌面图标启动/停止不再弹 Toast；首次进入弹出分段续录说明并建议先测试。
- **v1.7.1**（versionCode 8）：改用正式 release 证书签名；功能同 v1.7.0。
- **v1.7.0**（versionCode 7）：新增「显示录像图标」开关与卸载警告；activity-alias 方案收尾（仅保留一个额外录像图标）。
- **v1.6.0**（6）：只保留一个额外录像图标（MainActivity 主入口 + ToggleAlias 预设）。
- **v1.5.0**（5）：桌面入口改为 activity-alias；8 套预设；无来源角标。
- **v1.4.0**（4）：版本号规范化；本机摄像头能力探测与自定义分辨率/帧率/码率；首次进入自动请求权限；首页一屏自适应；移除竖屏锁定。
- **v1.3.0**（3）：录像列表显示时长；移到相册（单个/全部）。
- **v1.2.0**（2）：改名证录 EviRecord；中英文切换；桌面图标（后续版本改为静音联动）。
- **v1.0.0**（1）：首个可用版本（后台录像、应用锁、码率档位、震动、相册列表）。

> 注：v1.0.0–v1.3.0 的迭代早期未递增版本号，上表为补记；从 v1.4.0 起每次改动递增 versionCode/versionName。

## 致谢

- 感谢 **DeepSeek Harness** 与 **workbuddy** 在本项目的需求梳理、开发、真机测试与发布过程中提供的帮助。
- 感谢 AndroidX、Kotlin、Jetpack Compose、Material3 等开源项目。

## 许可证

MIT License，见 [LICENSE](LICENSE)。
