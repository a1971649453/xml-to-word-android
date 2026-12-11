# XML 转 Word（XmlToWord Android）

轻量级 Android 应用，将**一个或多个本地 XML 文件 / 公开 XML 直链**合并打包进同一个 Word（`.docx`）文件，以标准 Windows OLE 附件对象（`ProgID="Package"` / `Ole10Native`）嵌入。电脑端使用 Microsoft Word 或 WPS 双击文档中的图标，即可字节级无损提取原始 `.xml` 文件。

## 核心特性

- **多来源混加**：支持多选本地 XML 文件、粘贴单条/多行公开直链（自动提取文本中的 URL）、从微信/QQ/文件管理器直接「分享」或「用此应用打开」追加。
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

## 获取 APK（GitHub Actions）

每次推送到 `main` 分支或手动在仓库 **Actions → Build Android APK** 点击 **Run workflow** 后，可在构建产物的 **Artifacts** 中直接下载：

- `xml-to-word-release-apk`：经 R8 压缩裁剪后的轻量安装包（可直接安装测试）
- `xml-to-word-debug-apk`：调试安装包
- `sample-multi-xml-docx`：单元测试生成的双 XML 附件示例文档（可在电脑端直接双击测试提取）

## 本地开发要求

- JDK 17
- Android Studio（Ladybug / 2024.2+）或 Gradle 8.10.2 + Android SDK 35
- 最低支持系统：Android 8.0（API 26）
