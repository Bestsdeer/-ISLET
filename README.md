# 浮屿 ISLET

> 让每一句歌词，都有自己的屿。

浮屿是一款灵动岛歌词增强模块（LSPosed / Xposed），把歌词直接铺进状态栏的灵动岛里——听歌不用点亮屏幕、不用打开播放器，抬眼就能看到当前唱到哪一句。

## 功能特性

- **6 家播放器适配**：汽水音乐、酷狗音乐、网易云音乐、QQ 音乐、酷我音乐、vivo i 音乐
- **各家走各自最优歌词通道**：汽水/酷我/QQ/vivo 直接从播放器 MediaSession 读取歌词，秒出、不联网；酷狗/网易云走在线曲库匹配
- **逐字歌词**：卡拉 OK 逐字染色、双行预览、间奏处理、前奏倒计时流光
- **全新界面**：底部三段导航（首页/功能/设置）+ 8 组功能二级菜单，深色 + 琥珀橙 + 青色主题，3 套配色可切换
- **外观预设**：极简 / 轻量 / 克制 / 完整四档，一键切换视觉风格
- **丰富微调**：字号、边距、滚动、横竖屏布局、呼吸光圈等数十项实时生效参数
- **暂停保留窄岛**：音乐暂停时保留歌名，不再"消失"
- **应用并重启岛**：装完新版在 App 内点一下即可生效，无需重启手机
- **配置备份**：JSON 导出/导入，自动镜像到宿主进程，重装自动恢复
- **诊断日志**：可选的详细诊断与导出，方便排查问题

## 安装说明

### 环境要求
- Android 10+（minSdk 31）
- 已 Root 并安装 LSPosed（或其他兼容的 Xposed 框架）

### 安装步骤
1. 从 Releases 下载 APK 安装
2. 打开 LSPosed → 模块 → 启用「浮屿」
3. 作用域勾选「系统界面插件」（`com.vivo.systemuiplugin`）
4. 重启一次手机
5. 之后更新版本，在 App「调试与重置」里点「应用并重启岛」即可，无需重启手机

### 从源码构建
```bash
# 依赖：JDK 21 + Android SDK (compileSdk 37)
./gradlew assembleRelease
# 产物：app/build/outputs/apk/release/app-release.apk
```
> 注意：仓库中不含签名密钥 `fuyu-release.jks`，自行构建需在 `app/build.gradle.kts` 中配置自己的签名。

## 项目结构

```
app/src/main/java/com/vivo/islandlyric/
├── Const.kt                      # 常量、偏好键、播放器包名
├── HookEntry.kt                  # 模块入口
├── hook/
│   ├── IslandLyricHooker.kt      # 主 hook 装配
│   ├── IslandMediaSessionSource.kt  # 媒体会话与歌词源（各家直连逻辑）
│   └── CapsuleLyricRenderer.kt   # 灵动岛歌词渲染
├── provider/LyricTimelineProvider.kt  # 在线歌词时间轴 Provider
└── ui/SettingsActivity.kt        # 设置页 Compose UI
```

## 免责声明

本模块为个人学习作品，仅供学习与研究用途。使用本工具可能违反官方用户条款，由此产生的一切后果由使用者自行承担。

## 许可证

GPL-3.0
