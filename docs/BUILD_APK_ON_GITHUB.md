# 通过 GitHub Actions 云端构建 APK

本机没有 JDK / Android SDK，因此用 GitHub 的免费 Linux 构建机产出 APK。
Workflow 文件：`.github/workflows/build-apk.yml`（已包含依赖下载、模型下载、冲突处理）。

## 一、上传工程到 GitHub

### 方式 A：命令行（推荐）
```bash
cd ScanMaster

# 没有 git 仓库时先初始化
git init
git add .
git commit -m "ScanMaster initial commit"

# 在 GitHub 网页上先创建一个空仓库（例如叫 scanmaster），然后：
git remote add origin https://github.com/<你的用户名>/scanmaster.git
git branch -M main
git push -u origin main
```

> 如果 GitHub 要求登录，需要配置 Personal Access Token 或 SSH key。

### 方式 B：网页上传
1. 打开 <https://github.com/new>，创建一个空仓库（不要勾选 README/license）
2. 进入仓库页面 → **Add file** → **Upload files**
3. 把 `ScanMaster` 文件夹里的**全部内容**（含隐藏的 `.github` 文件夹）拖进去
4. 点击 **Commit changes**

⚠️ 注意：`.github` 是隐藏文件夹，直接全选文件夹内容上传时容易漏掉。
漏掉的话 workflow 不会触发，请确认仓库根目录下存在 `.github/workflows/build-apk.yml`。

## 二、等待构建

`git push` 后：
1. 打开仓库页面 → 顶部 **Actions** 标签
2. 左侧选择 **Build ScanMaster APK**
3. 点击最近一次运行记录，可实时查看日志
4. 首次构建约 8–15 分钟（下载 SDK、OpenCV 62MB、Gradle 依赖）

也可以手动触发：Actions → Build ScanMaster APK → **Run workflow** → 绿色按钮。

## 三、下载 APK

构建成功后（绿色 ✅）：
1. 进入该次运行详情页
2. 页面底部 **Artifacts** 区域 → 点击 **ScanMaster-debug-apk**
3. 下载得到 zip → 解压得到 `app-debug.apk`
4. 传到安卓手机安装（需允许「安装未知来源应用」）

Artifacts 默认保留 30 天。

## 四、构建失败排查

| 日志关键词 | 原因 | 处理 |
| --- | --- | --- |
| `Duplicate class` | 重复类 | 检查 `packaging.excludes` 与 AAR 处理步骤 |
| `More than one file ... libc++_shared.so` | 两个 AAR 的 C++ 运行时冲突 | workflow 已处理；确认 Fetch OpenCV AAR 步骤执行成功 |
| `Could not resolve com.github.equationl` | JitPack 未就绪 | 重跑 workflow，JitPack 首次构建可能需几分钟 |
| `SDK location not found` | SDK 未安装 | 确认 `android-actions/setup-android` 与 sdkmanager 步骤成功 |
| `UNRECOGNIZED MODEL` / 运行崩溃 | 模型不兼容 | 换用仓库自带的 ch_PP-OCRv2 模型（workflow 已用此版本） |

## 五、APK 说明

- 产出的是 **debug 签名** APK，可直接安装，但不能上架应用商店
- 已内置 OCR 模型（约 5MB）与 OpenCV 原生库，装好后即完全离线可用
- 支持 arm64-v8a / armeabi-v7a（主流安卓机）
- 若需要正式发布，把 `assembleDebug` 改为 `assembleRelease` 并配置签名密钥（不要把密钥提交到仓库）
