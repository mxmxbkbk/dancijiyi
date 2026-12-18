# 开发文档 · 单词记忆（dancijiyi）

> 版本：v0.16 ｜ 更新日期：2026-12-18
> 适用代码：`main` 分支（v0.16）

## 1. 项目概述

面向英语学习者的离线优先单词记忆 App。核心是把「记不住」变成「忘不掉」：单词按艾宾浩斯遗忘曲线安排复习，
到期后通过桌面小组件与系统通知提醒；同时提供词库导入导出、词库管理、新词学习等配套能力。

- 语言 / 平台：Kotlin + Android 原生（禁止跨平台）
- 架构：单 Activity + Navigation、MVVM + Repository
- 存储：Room（本地 SQLite），无账号、无网络依赖
- 模块：`app`（主应用）+ `widget`（P1 桌面小组件，library 模块随 app 打包）

## 2. 需求分析

### 2.1 用户角色

| 角色 | 特征 | 核心诉求 |
| --- | --- | --- |
| 备考学生 | 有明确考试词库，需要大量输入与长期复习 | 快速导入 txt/csv 词库、按节奏复习 |
| 日常学习者 | 碎片时间学习，容易中断 | 打开即知道「今天要复习什么」 |
| 桌面速览者 | 不想频繁打开 App | 桌面直接看待复习数与今日单词，一键进入 |

### 2.2 功能结构

```text
单词记忆
├── 主 App（B4）
│   ├── 单词列表（筛选：全部 / 待复习 / 已掌握）
│   ├── 单词详情（查看 / 编辑 / 删除 / 标记掌握）
│   ├── 词库导入（txt/csv → 解析预览 → 批量入库）
│   ├── 词库导出（CSV/TXT → 下载目录）
│   ├── 词库管理（按导入文件分组、查看单词、删除词库）
│   ├── 复习测试（到期队列 → 看释义 → 认识/不认识 → 完成统计）
│   ├── 新词学习（memoryLevel = 0 的单词 → 浏览 → 完成写回复习计划）
│   ├── 测验模式（4 选 1 选择题，可随机抽题或指定单词）
│   ├── 错题本（review_log 答错记录 → 关联单词 → 点击重做）
│   ├── 学习统计（累计复习、正确率、连续打卡、近 7 天复习量）
│   ├── 复习提醒（WorkManager + 通知，点击直达复习页）
│   └── 设置（提醒开关 / 导出 / 关于）
└── 桌面小组件（P1）
    ├── 待复习数量
    ├── 今日单词 + 释义
    ├── 快捷入口：添加单词 / 开始复习
    └── 数据刷新（前台、数据变化、周期任务）
```

### 2.3 页面清单（11 个）

| 页面 | 类 | 说明 |
| --- | --- | --- |
| 单词列表 | `WordListFragment` | 首页，导航中枢，含导出入口 |
| 单词详情 | `WordDetailFragment` | 查看/编辑/删除/掌握 |
| 词库导入 | `ImportFragment` | SAF 选文件、权限、预览、批量导入 |
| 复习测试 | `ReviewFragment` | 卡片式复习，写回调度 |
| 新词学习 | `StudyFragment` | 新词浏览与完成提示 |
| 词库管理 | `VocabularyListFragment` | 词库列表、删除 |
| 词库单词 | `VocabularyDetailFragment` | 只读查看某词库的单词 |
| 设置 | `SettingsFragment` | 提醒开关、导出、关于 |
| 测验模式 | `QuizFragment` | 随机抽题或指定单词的选择题测验 |
| 学习统计 | `StatsFragment` | 复习量、正确率、连续打卡、掌握情况 |
| 错题本 | `MistakeFragment` | 答错单词聚合列表，点击进入该单词测验 |

## 3. 技术选型

| 类别 | 选型 |
| --- | --- |
| 语言 | Kotlin 2.2.10 |
| 构建 | Gradle 9.6.0 + AGP 9.5.1（内置 Kotlin）、KSP |
| UI | Material 3、ViewBinding、RecyclerView、Navigation 2.9.5 |
| 架构组件 | ViewModel 2.9.4、Lifecycle 2.9.4、Coroutines 1.9.0 |
| 存储 | Room 2.7.2（runtime / ktx / compiler） |
| 后台 | WorkManager 2.10.5 |
| 最低版本 | minSdk 26，compileSdk / targetSdk 37 |

## 4. 架构设计

### 4.1 分层

```text
UI（Fragment / Adapter）
   │  只处理渲染与交互
   ▼
ViewModel（StateFlow + viewModelScope）
   │  页面状态、队列推进、事件
   ▼
Repository（WordRepository / StudyRecordRepository / VocabularyRepository / NewWordRepository / ReviewLogRepository）
   │  线程切换、事务边界
   ▼
Room（WordDao / StudyRecordDao / VocabularyDao / NewWordDao / ReviewLogDao）
```

- 依赖注入使用轻量 `AppContainer`（进程级单例）+ `AppViewModelFactory`，不引入 Hilt。
- 页面状态统一 `ScreenStateController`（加载/空/错误/内容），错误统一经 `Throwable.toUserMessage()` 转中文。
- 一次性事件用 `SharedFlow`（如复习完成），跨页面动作用 `AppActionBus`（StateFlow，避免事件丢失）。

### 4.2 目录结构

```text
app/src/main/java/com/dancijiyi/
├── MainActivity.kt              # 单 Activity、菜单、通知/小组件入口分发
├── DancijiyiApp.kt              # Application，全局异常日志
├── data/
│   ├── Word.kt StudyRecord.kt Vocabulary.kt ReviewLog.kt MistakeWord.kt
│   ├── *Dao.kt *Repository.kt AppDatabase.kt AppContainer.kt
│   ├── importer/ exporter/ provider/ settings/
├── domain/ebbinghaus/EbbinghausUtil.kt
├── notification/                # 通知渠道、Worker、调度、纯逻辑
├── widgetsync/                  # 小组件刷新任务
└── ui/{wordlist,detail,importer,review,study,quiz,stats,mistake,vocabulary,settings,exporter,common}
widget/src/main/java/com/dancijiyi/widget/
├── WidgetContract.kt            # 与主 App 的数据契约
├── WidgetSnapshot.kt            # 展示状态（纯逻辑）
└── WordWidgetProvider.kt        # AppWidget + RemoteViews
```

## 5. 数据库设计

### 5.1 表结构（Room v6）

**words**

| 列 | 类型 | 约束 | 说明 |
| --- | --- | --- | --- |
| id | INTEGER | PK 自增 | |
| word | TEXT | NOT NULL，唯一（NOCASE） | 单词 |
| meaning | TEXT | NOT NULL | 释义 |
| addedAt | INTEGER | NOT NULL | 添加时间 |
| reviewAt | INTEGER | NOT NULL | 下次复习时间（与 study_record 同步） |
| memoryStage | INTEGER | NOT NULL | 记忆阶段 0..5（历史字段） |
| mastered | BOOLEAN | NOT NULL | 是否掌握 |
| vocabularyId | INTEGER | NULL | 所属词库，手动添加为 NULL |

**study_record**

| 列 | 类型 | 约束 | 说明 |
| --- | --- | --- | --- |
| id | INTEGER | PK 自增 | |
| wordId | INTEGER | 唯一，FK→words.id CASCADE | 一个单词一条 |
| memoryLevel | INTEGER | NOT NULL | 艾宾浩斯等级 0..7 |
| nextReviewAt | INTEGER | NOT NULL | 下次复习时间 |

**vocabulary**

| 列 | 类型 | 约束 | 说明 |
| --- | --- | --- | --- |
| id | INTEGER | PK 自增 | |
| name | TEXT | NOT NULL | 词库名（导入文件名去扩展名） |
| importedAt | INTEGER | NOT NULL | 导入时间 |

**review_log**

| 列 | 类型 | 约束 | 说明 |
| --- | --- | --- | --- |
| id | INTEGER | PK 自增 | |
| wordId | INTEGER | NOT NULL，索引 | 关联单词；单词删除后保留历史日志 |
| reviewedAt | INTEGER | NOT NULL，索引 | 作答时间 |
| correct | BOOLEAN | NOT NULL | 是否答对 |
| source | TEXT | NOT NULL | `REVIEW`（复习自评）/ `QUIZ`（选择题测验） |

**lookup_cache**

| 列 | 类型 | 约束 | 说明 |
| --- | --- | --- | --- |
| word | TEXT | PK | 查询词 |
| payload | TEXT | NOT NULL | 在线词典 JSON |
| fetchedAt | INTEGER | NOT NULL | 缓存时间 |

### 5.2 迁移与数据保障

| 版本 | 内容 |
| --- | --- |
| v1 → v2 | 新建 `study_record`；为已有单词回填（等级 0，沿用 reviewAt）；注册触发器 `trig_words_insert_study_record` |
| v2 → v3 | 新建 `vocabulary`；`words` 增加可空 `vocabularyId` 与索引 |
| v3 → v4 | 纯数据修复：用 `study_record.nextReviewAt` 回填 `words.reviewAt` |
| v4 → v5 | 纯数据修复：按等级回填 `words.memoryStage`（上限 5），复习写回时同步 |
| v5 → v6 | 新建 `review_log`（复习日志）与 `lookup_cache`（在线查词缓存）及索引 |

- 触发器保证新增/导入的单词自动拥有复习记录，避免「有单词没计划」。
- 单词删除时 `study_record` 由外键级联清理；删除词库在事务内先删单词再删词库。
- schema `1.json` ~ `6.json` 由 Room 导出到 `app/schemas/`，并全部纳入版本控制。
- 本轮新词写回、错题本与指定单词测验均为查询/写入逻辑，表结构不变，数据库仍为 v6，无需新增迁移。

## 6. 艾宾浩斯算法

### 6.1 等级与间隔

| 等级 | 间隔 | 说明 |
| --- | --- | --- |
| 0 | 5 分钟 | 刚添加 / 答错重置 |
| 1 | 30 分钟 | |
| 2 | 12 小时 | |
| 3 | 1 天 | |
| 4 | 2 天 | |
| 5 | 4 天 | |
| 6 | 7 天 | |
| 7 | 15 天 | 满级，不再安排复习 |

### 6.2 规则

- 认识：等级 +1，按**新等级**的间隔安排下次复习。
- 不认识：等级重置为 0，5 分钟后再次到期。
- 满级（7）：`calculateNextReviewTime` 返回 `null`，队列过滤时排除。
- 所有时间基于 epoch millis，纯函数、无 Android 依赖，便于单测。

### 6.3 队列生成

1. DAO 查询 `study_record.nextReviewAt <= now` 且 `words.mastered = 0`。
2. ViewModel 再用 `EbbinghausUtil` 过滤满级与非法等级，按到期时间升序生成固定顺序队列。
3. 复习写回在同一事务内更新 `study_record`、`words.reviewAt` 与 `words.memoryStage`，并把自评结果写入 `review_log`（`source = REVIEW`），保证列表统计、详情页阶段与错题本一致。

## 7. 新词学习、测验与错题本

### 7.1 新词学习完成写回

- 队列来源：`NewWordDao` 查询 `study_record.memoryLevel = 0` 且未掌握的单词，按 `addedAt` 升序。
- 浏览阶段只读；在最后一张点击「完成本轮」时，`StudyViewModel` 用同一基准时间生成整轮写回计划。
- 每个 `wordId` 调用 `StudyRecordRepository.updateSchedule(level = 1, nextReviewAt = now + 30min)`：
  - 事务内更新 `study_record`，并同步 `words.reviewAt` 与 `words.memoryStage`；
  - 全部写回成功后才发出 `Finished`，弹窗提示「已加入复习计划」；
  - 失败停留在最后一张并提示，可重试；重复写回幂等。
- 写回后立即刷新桌面小组件，列表「待复习」统计同步变化。

### 7.2 测验模式

- 随机模式：从全部单词抽 10 题，每题 1 个正确释义 + 最多 3 个不重复干扰项。
- 指定单词模式：错题本点击传入 `wordId`，只生成该单词的 1 道题；至少需要 2 个单词才能生成干扰项。
- 作答由系统判分，写回 `study_record`，并记录 `review_log`（`source = QUIZ`）。

### 7.3 错题本

- 数据：`review_log.correct = 0` 关联 `words`，按单词 `GROUP BY`，统计错误次数与 `MAX(reviewedAt)`。
- 展示：按最近答错时间倒序；每条包含单词、释义、答错次数、最近答错时间。
- 交互：点击条目携带 `wordId` 进入该单词测验；空状态可返回首页或开始随机测验。
- 刷新：`MistakeViewModel` 订阅 Room Flow，测验/复习产生新日志后自动更新。
- 复习自评与测验作答都会写 `review_log`，因此两类错误都会进入错题本。

## 8. 词库导入与导出

### 8.1 导入

- 入口：系统文件选择器（SAF），支持 `text/*`、`text/csv`、`application/octet-stream`。
- 解析：UTF-8 优先，兼容 CSV 引号、Tab 分隔、跳过表头、大小写不敏感去重，文件上限 5 MB。
- 入库：先创建 `vocabulary`（名称取文件名），再按 100 条/批写单词并挂接 `vocabularyId`；全部重复时清理空词库。
- 权限：Android 12 及以下申请 `READ_EXTERNAL_STORAGE`，拒绝后降级为系统选择器；Android 13+ 直接 SAF。

### 8.2 导出

- 格式：CSV（含表头、UTF-8 BOM、RFC4180 转义）/ TXT（Tab 分隔）。
- 路径：`Download/dancijiyi/dancijiyi_yyyyMMdd_HHmmss.ext`。
- 实现：Android 10+ 走 MediaStore（无需权限），Android 9 及以下写公共下载目录并申请 `WRITE_EXTERNAL_STORAGE`。
- 线程：查询与写文件都在 `Dispatchers.IO`；成功弹窗展示完整路径，IO 异常弹窗提示。

## 9. 桌面小组件（P1）

### 9.1 数据契约

主 App 提供 `WordDataProvider`（`exported=false`），小组件通过 `ContentResolver.call` 读取：

| 项 | 值 |
| --- | --- |
| authority | `com.dancijiyi.provider` |
| Uri | `content://com.dancijiyi.provider/words` |
| method | `summary` |
| 返回 | `dueCount`、`totalCount`、`word`、`meaning` |

小组件只依赖 `WidgetContract` 常量，不引用主 App 的 Room 实现。

### 9.2 展示与交互

- 尺寸 3×2（minWidth 250dp / minHeight 140dp）与 2×2 小尺寸，两套布局共用同一数据契约。
- 三态：`DUE`（有待复习）/ `NO_DUE`（无待复习，展示最近添加）/ `EMPTY`（无单词）。
- 点击：整卡或「开始复习」→ `destination=review`；「添加单词」→ `destination=add`（列表页弹添加框）。
- 刷新：
  - App 回到前台立即刷新；
  - 列表数据内容签名变化时刷新；
  - 复习完成、新词学习写回、导入成功时刷新；
  - WorkManager 每 30 分钟兜底；
  - `com.dancijiyi.widget.ACTION_REFRESH` 广播可手动触发。
- 容错：读取与 RemoteViews 更新都包 `runCatching`，失败保留旧内容。

## 10. 通知与后台任务

| 任务 | 类型 | 周期 | 作用 |
| --- | --- | --- | --- |
| `ReviewReminderWorker` | 周期 + 一次性 | 1 小时 / 按最近到期时间 | 有到期单词时发通知 |
| `WidgetRefreshWorker` | 周期 | 30 分钟 | 兜底刷新小组件 |

- 通知渠道「复习提醒」，点击经 `PendingIntent` 打开 App 并直达复习页。
- Android 13+ 申请 `POST_NOTIFICATIONS`，拒绝只提示不崩溃。
- 设置页关闭提醒后 `cancelAll` 取消任务，开启后重新注册。

## 11. 权限设计

| 权限 | 适用版本 | 用途 | 拒绝后行为 |
| --- | --- | --- | --- |
| `READ_EXTERNAL_STORAGE` | ≤ Android 12 | 读取本地词库文件 | 降级为系统文件选择器 |
| `WRITE_EXTERNAL_STORAGE` | ≤ Android 9 | 导出到公共下载目录 | 提示去设置，不崩溃 |
| `POST_NOTIFICATIONS` | ≥ Android 13 | 复习提醒 | 仅提示，任务照常运行但不推送 |

统一封装在 `ui/common/permission`：

- `AppPermission`：权限 + 文案集中定义。
- `PermissionResolver`：已授权 / 首次请求 / 需解释 / 永久拒绝（纯函数，有单测）。
- `PermissionGuard`：`forFragment` / `forActivity`，内部处理系统框、解释弹窗、去设置、降级回调。

## 12. 异常与状态处理

- 全局：`DancijiyiApp` 记录未捕获异常日志后交回系统，不吞异常。
- 页面：`ScreenStateController` 统一加载/空/错误（带重试）/内容四态。
- 数据：Repository/ViewModel 捕获异常并经 `toUserMessage()` 转中文提示；列表已有数据时用 Snackbar，不打断浏览。
- 线程：ViewModel 用 `viewModelScope`，页面订阅用 `viewLifecycleOwner + repeatOnLifecycle`，无 `GlobalScope`。

## 13. 构建与运行

```bash
# 环境：JDK 17+、Android SDK（compileSdk 37）
./gradlew :app:assembleDebug          # 产出 app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:testDebugUnitTest      # 单元测试
./gradlew :app:connectedDebugAndroidTest  # 设备内测试（需连接设备/模拟器）
```

- 首次运行会自动建库（v6），无需手动初始化。
- 卸载应用会删除本地数据库。

## 14. 性能与工程化优化（P0）

| 项 | 改动 | 效果 |
| --- | --- | --- |
| 数据库打开 | 触发器移入 `RoomDatabase.Callback.onOpen`；删除每次启动的 `study_record` 全量回填 | 冷启动不再随单词数线性增长；新词仍由触发器自动补记录 |
| 新词写回 | `StudyRecordDao.applySchedules` 单事务批量更新，`StudyRecordRepository.updateSchedules` 统一映射 `memoryStage` | 一轮学习只提交一次事务，减少磁盘同步 |
| 列表重试 | `WordListViewModel` 保存 `observeJob`，重试前取消旧订阅 | 避免重复收集 Room Flow 导致重复刷新 |
| 统计页 | 新增 `WordDao.countMastered()`，统计页用 `COUNT` 查询替代 `getAll()` | 不再把全部单词读进内存 |
| 协程取消 | Study/Review/Import/WordList 捕获 `CancellationException` 后重新抛出 | 页面退出后不再错误更新状态或弹提示 |
| 编码治理 | 新增 `.editorconfig`（UTF-8）；修复 4 处历史 mojibake | 避免编码损坏继续扩散 |

后续批次：`review_log` 保留策略与按天 SQL 聚合、搜索/分页、每日新词上限、ViewModel/DAO/迁移测试、CI 与 R8。
