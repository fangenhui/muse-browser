# Muse浏览器 (Muse Browser)

![浏览器截图](https://raw.githubusercontent.com/fangenhui/muse-browser/main/IMG_20261229_131524.jpg)

![极速，极简，安卓浏览器](https://raw.githubusercontent.com/fangenhui/muse-browser/main/IMG_20261229_131550.jpg)

一个极简的安卓浏览器壳子，纯 Java 手写，无 AndroidX、无第三方库，APK 约 88KB。

A minimal Android browser shell, pure Java, no AndroidX, no third-party libraries. APK ~88KB.

直接下载： https://raw.githubusercontent.com/fangenhui/muse-browser/main/muse-%E6%B5%8F%E8%A7%88%E5%99%A8-3.0.apk
## 功能 / Features

- 多标签（底部弹出式标签面板，左右滑关闭）、夜间模式、隐身模式、全屏、电脑模式
- 书签：嵌套文件夹、拖动排序（编辑模式）、多选删除、长按编辑
- 书签导入/导出 Netscape HTML 格式（与 Chrome/Edge 互通），旧 JSON 备份也能导入
- 历史 / 下载记录，书签页左右滑动切换
- 首页快捷方式：可从书签选择添加，添加书签时也可同步上首页，默认空白
- Cookie 清除：全部 / 单个网站
- 中英文界面切换（设置 → 语言）
- 地址栏自动补全 https，带端口/IP 的地址走 http（方便打开路由器面板），自签证书弹窗确认

## 构建 / Build

需要 JDK 17 + Android SDK（platform-34、build-tools 34）。设置 `JAVA_HOME`、`ANDROID_HOME`，
准备自己的签名 keystore（`KEYSTORE` 环境变量，默认 `./debug.keystore`，密码/别名见脚本），运行 `./build.sh`。
也可以把 `app/` 源码导入 Android Studio 新建工程编译。

包名 `com.logan.browser`，minSdk 26，targetSdk 34。

## 结构 / Structure

- `app/src/com/logan/browser/MainActivity.java` — 全部逻辑
- `app/src/com/logan/browser/IconView.java` — 手绘线条图标
- `app/AndroidManifest.xml`
- `app/res/mipmap-*/ic_launcher.png` — 七彩渐变 M 图标
