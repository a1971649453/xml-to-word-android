# <img src="assets/icon-source.png" width="32" align="absmiddle" /> XML 转 Word（XmlToWord Android）

轻量级 Android 应用，将**一个或多个本地 XML 文件 / 公开 XML 直链**合并打包进同一个 Word（`.docx`）文件，以标准 Windows OLE 附件对象（`ProgID="Package"` / `Ole10Native`）嵌入。电脑端使用 Microsoft Word 或 WPS 双击文档中的图标，即可字节级无损提取原始 `.xml` 文件。

## 核心特性

- **多来源混加**：支持多选本地 XML 文件、粘贴单条/多行公开直链（自动提取文本中的 URL）、从 **QQ / 微信 / 钉钉 / 文件管理器**点击 XML 后选择「用其他应用打开」直接导入（兼容 QQ 将 `.xml` 识别为 `text/plain` 或 `application/octet-stream` 的场景）。
- **多 XML 合并入单 Word**：同一份 `.docx` 内可嵌入任意多个 XML 附件，自动去重重名文件并动态绘制带文件名标签的高清图标。
- **零重依赖轻量架构**：采用原生 `ZipOutputStream` 拼装标准 OOXML 外壳，仅引入 `org.apache.poi:poi` 核心包（`POIFSFileSystem` + `Ole10Native`），彻底避开庞大的 `poi-ooxml` 与 `xmlbeans`。
- **开箱即用分享与保存**：自动保存副本至系统 `Download/XmlToWord/`，并提供一键分享（微信/钉钉/QQ/邮件）、打开及「另存为」，无需申请危险存储权限。

## 工程结构

```text
├── core-docx/                  # 纯 JVM 打包引擎（零 Android 依赖，可直接复用与单测）
│   └── src/main/kotlin/com/xmltoword/docx/
│       ├── AttachmentItem.kt        # 通用附件模型与文件名清理/去重
│       ├── OlePackageBuilder.kt     # Apache POI POIFS + Ole10Native 封装
│       ├── IconRenderer.kt          # 图标渲染接口（可插拔）
│       └── DocxAttachmentPacker.kt  # 原生 ZIP 组装多附件 .docx
├── app/                        # Android Jetpack Compose + Material 3 客户端
│   └── src/main/java/com/xmltoword/app/
│       ├── data/                    # OkHttp 链接下载、SAF 读取、MediaStore/FileProvider 导出
│       ├── render/                  # Android Canvas 高清附件图标绘制
│       ├── ui/                      # Compose 主界面与 ViewModel
│       └── MainActivity.kt          # SAF、外部 Intent 分享/打开接入
└── .github/workflows/build.yml # GitHub Actions 自动测试并构建 APK
```

## 下载安装

- **正式安装包（推荐）**：直接前往 [GitHub Releases](https://github.com/a1971649453/xml-to-word-android/releases) 下载 `XmlToWord-v*.apk` 安装（Android 8.0+，仅约 1.9 MB），页面同时附带 `sample-multi-xml.docx` 供电脑端双击测试。
- **开发构建产物**：每次推送到 `main` 分支后，可在 **Actions → Build Android APK** 的 Artifacts 中下载最新构建包。
- **自动发版**：推送 `v*` 标签（例如 `git tag v1.0.1 && git push origin v1.0.1`）会自动触发 `Release Android APK` 工作流，完成单测、构建并自动发布 GitHub Release。

## 本地开发要求

- JDK 17
- Android Studio（Ladybug / 2024.2+）或 Gradle 8.10.2 + Android SDK 35
- 最低支持系统：Android 8.0（API 26）
