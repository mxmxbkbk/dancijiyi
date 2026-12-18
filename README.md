# 单词记忆（dancijiyi）

> 面向英语学习者的离线优先单词记忆 App：用间隔重复把「记不住」变成「忘不掉」，并配套桌面小组件随时复习。

## 文档

- [需求文档：用户角色、功能清单、页面结构](docs/requirements.md)
- [数据模型说明：Word、Room 表结构、DAO 契约](docs/data-model.md)
- [开发文档：架构、数据库、算法、小组件、权限](docs/development.md)
- [测试报告：单元测试、设备内测试、手工验收](docs/test-report.md)
- [迭代记录：21 次提交与关键决策](docs/iteration.md)
- [答辩 PPT 大纲（10 页）](docs/ppt-outline.md)
- [录屏脚本（约 3 分钟）](docs/demo-script.md)

## 功能清单

### 已搭建（v0.15）

- [x] 单 Activity + Navigation 导航，首页 / 详情 / 导入 / 复习四页可互相跳转
- [x] 四个页面 UI 骨架：Material 3、ViewBinding、空状态、加载状态
- [x] 单词基础 CRUD：新增、列表查询、详情查看、编辑、删除、手动掌握
- [x] Room 本地持久化：列表走 `observeAll()`，详情走 `observeById()`，写入走 Repository
- [x] 列表筛选：全部 / 待复习 / 已掌握
- [x] 词库导入：本地 txt/csv、UTF-8、权限申请与拒绝降级、协程解析、100 条/批入库、结果弹窗
- [x] 词库导出：全部单词导出 CSV/TXT 到下载目录，协程写文件、权限校验、成功路径弹窗
- [x] 艾宾浩斯工具类：0–6 级间隔、升级/重置、下次复习时间计算
- [x] `study_record` 表与迁移：回填旧数据、触发器为新单词自动建记录
- [x] 复习页骨架：今日待复习数量 + 到期单词卡片，`EbbinghausUtil` 完成到期过滤
- [x] 复习卡片交互：【看释义】【认识】【不认识】，协程写回 `study_record`，队列遍历完弹窗显示完成数量
- [x] 新词学习页骨架：今日剩余新词数量 + 与复习页同风格卡片，加载中/空状态，暂不更新记忆等级
- [x] 词库管理：按导入文件生成词库，展示名称/单词总数/导入时间，可查看词库单词、二次确认删除
- [x] 复习提醒通知：WorkManager 周期 + 到期一次性任务，系统通知直达复习页，无权限时降级
- [x] 统一权限守卫与页面状态：申请/解释/去设置/降级，加载/空/错误（可重试）三态统一
- [x] 桌面小组件读取主 App 数据：ContentProvider 共享待复习数与今日单词，WorkManager 每 30 分钟刷新，点击进复习页
- [x] 小组件快捷入口：「添加单词」「开始复习」，数据变更后主动刷新，刷新失败保留旧内容
- [x] 设置页：复习提醒开关（真实取消/恢复任务）、导出词库、版本与隐私说明；新词学习结束有完成弹窗
- [x] 基础异常捕获：数据库/IO 异常转换为提示，不直接崩溃
- [x] `widget` P1 桌面小组件模块：示例单词卡片（AppWidgetProvider + RemoteViews）
- [x] Word 数据实体、Room schema、需求文档与数据模型说明

### 规划中

- [ ] 搜索、标签分类与批量管理
- [ ] 复习自评的「模糊」评分与更多调度策略
- [ ] 新词学习的等级提升与小组成交逻辑（当前只展示队列）
- [ ] 学习统计：连续打卡、掌握度、复习热力图
- [ ] 桌面小组件：展示真实「今日单词」与待复习数量，支持点击跳转
- [ ] 数据能力：备份恢复、深色模式与无障碍适配

## 页面导航

```text
首页 · 单词列表（startDestination）
├── 点击单词 ──────> 单词详情（查看 / 编辑 / 删除 / 掌握）
├── 导出按钮 ──────> 选择 CSV / TXT ──> 下载目录
├── 空状态 / 顶栏 ─> 导入词库（选择 txt/csv → 预览 → 批量导入）
├── 顶栏「新词」 ──> 新词学习（剩余新词数量 + 单词卡片）
├── 顶栏「词库」 ──> 词库管理（词库列表 → 词库单词列表 / 删除词库）
└── 空状态 / 顶栏 ─> 复习测试（卡片逐张复习 → 完成弹窗）
```

列表、详情、导入、导出与复习已接入 Room/文件读写：新增、修改、删除、掌握、导入后均通过 `Flow` 自动刷新；复习页按队列逐张展示卡片，自评结果写回 `study_record`。

## 复习队列与自评（study_record）

- 表 `study_record`：`wordId`（唯一）、`memoryLevel`（0–6）、`nextReviewAt`。
- 查询：`StudyRecordDao.observeDue(now)` 取 `nextReviewAt <= now` 且未掌握单词；`ReviewViewModel` 再用 `EbbinghausUtil` 排除满级，生成顺序固定的会话队列。
- 自评：点【认识】/【不认识】时由 `EbbinghausUtil` 计算新等级与下次复习时间（认识 +1、不认识归 0、满级不再安排），在 IO 协程中经 `updateSchedule()` 写回。
- 完成：队列遍历完弹窗显示本次复习完成数量。
- 数据保障：v1→v2 迁移回填已有单词；触发器 `trig_words_insert_study_record` 为新单词自动建记录。
- 等级档位：0-7 级，间隔 5 分钟 / 30 分钟 / 12 小时 / 1 天 / 2 天 / 4 天 / 7 天 / 15 天；7 级为满级不再复习。
- 一致性：复习写回时同事务更新 `words.reviewAt`；v4 迁移已回填历史数据。

## 复习提醒（WorkManager）

- 周期任务：每小时检查一次到期单词；另有按「最近到期时间」安排的一次性任务。
- 判定与文案：`study_record.nextReviewAt <= now` 且未掌握且未满级；通知显示到期数量。
- 跳转：通知点击进入 App 并直接打开复习页（全局导航动作 `action_global_review`）。
- 权限：Android 13+ 申请 `POST_NOTIFICATIONS`，拒绝只提示不崩溃。

## 权限与页面状态

- 权限统一入口 `PermissionGuard`（`ui/common/permission`）：已授权直接执行、首次请求弹系统框、拒绝过先解释、勾选不再询问引导去设置，并支持降级动作。
- 权限与文案集中在 `AppPermission`：读取存储 / 写入存储 / 通知；判定逻辑 `PermissionResolver` 有单元测试。
- 页面状态统一 `ScreenStateController`：加载中 / 空数据 / 出错（带重试）/ 内容；页面布局统一包含 `loading_state`、`empty_state`、`error_state`。
- 全局异常：`DancijiyiApp` 记录未捕获异常日志后交回系统处理，不吞异常。
- 协程：ViewModel 用 `viewModelScope`，页面订阅用 `viewLifecycleOwner + repeatOnLifecycle`，未使用 GlobalScope。

## 桌面小组件（P1）

- 模块：`widget`（library，随 app 一起打包），`WordWidgetProvider` + RemoteViews 布局。
- 数据：主 App 的 `WordDataProvider`（authority `com.dancijiyi.provider`，`exported=false`）通过 `ContentResolver.call("summary")` 返回待复习数量、总词数、焦点单词。
- 展示：3×2 尺寸；有待复习时显示「待复习 N 个」+ 到期单词；否则显示最近添加的单词；词库为空显示引导文案。
- 快捷入口：底部「添加单词」「开始复习」两个按钮；按钮高度由权重撑满剩余空间，避免 RemoteViews 中 `wrap_content` 高度塌缩导致文字被裁掉。
- 刷新：App 回到前台立即刷新 + WorkManager 每 30 分钟兜底；列表数据变化、复习完成、导入成功时也会主动刷新；`ACTION_REFRESH` 广播可手动触发。
- 交互：点击整卡或「开始复习」→ 复习页；点击「添加单词」→ 列表页并弹出添加对话框（`destination=add` 经 `AppActionBus` 传递）。
- 容错：数据读取与 RemoteViews 更新都包在 `runCatching` 中，失败时保留旧内容不崩溃。

## 设置

- 入口：单词列表顶栏「设置」。
- 复习提醒开关：关闭后调用 `ReviewReminderScheduler.cancelAll` 取消 WorkManager 任务，开启后重新注册；开关值存 `app_settings`。
- 导出：复用 CSV/TXT 导出流程（MediaStore / 旧版下载目录）。
- 关于：版本号取自 `BuildConfig.VERSION_NAME`，附本地存储与隐私说明。

## 新词学习（尚未开始学习）

- 定义：单词插入时会自动创建 `study_record`，因此「没有学习记录」在库内等价于 `memoryLevel = 0`（刚添加、从未复习）。
- 查询：`NewWordDao.observeNewWords()` 取 `memoryLevel = 0` 且未掌握的单词，按 `addedAt` 升序。
- 页面：顶部「今日剩余新词」数量，卡片展示单词与释义（默认隐藏），支持【看释义】【下一个】。
- 状态：加载中显示 loading，无新词展示空状态与返回首页入口。
- 当前版本只做查询与展示，**不更新记忆等级**。

## 词库管理

- 表 `vocabulary`：`name`（由导入文件名推导）、`importedAt`；`words.vocabularyId` 关联词库（可空，手动添加的单词为 null）。
- 列表：`VocabularyDao.observeAll()` 统计每个词库的单词数，按导入时间倒序展示名称、单词总数、导入时间。
- 查看：点击词库进入词库单词列表，只读展示单词与释义。
- 删除：二次确认后在一个事务内先删该词库的单词再删词库；单词删除后其 `study_record` 由外键级联清理。
- 空状态：没有任何词库时展示提示与返回首页入口。

## 本地持久化、导入与导出

- 数据库：`dancijiyi.db`，表 `words`，Room 版本 1。
- 列表页：`WordRepository.observeAll()` → `WordListViewModel` → `WordListUiState` → RecyclerView。
- 详情页：`observeById(wordId)`，编辑/删除/掌握状态通过 Repository 写回。
- 导入页：系统文件选择器读取 txt/csv，`VocabularyParser` 解析后按 100 条/批写入 Room。
- 文件读取、解析、批量写入分别在 IO / Default / IO 协程执行，不阻塞主线程。
- Android 12 及以下申请 `READ_EXTERNAL_STORAGE`；拒绝时弹窗提示，并可降级到系统文件选择器。Android 13+ 直接使用 SAF。
- 导出：列表页「导出」选择 CSV/TXT，全部单词写入 `Download/dancijiyi/`；CSV 带表头与 UTF-8 BOM，TXT 使用 Tab 分隔。
- Android 9 及以下导出前申请 `WRITE_EXTERNAL_STORAGE`，拒绝时弹窗提示；Android 10+ 使用 MediaStore，无需存储权限。
- 写入失败、唯一索引冲突、导入/导出 IO 异常均通过 Snackbar 或结果弹窗提示；未知单词显示空状态而不是崩溃。
- 新增/编辑统一走 `WordEditorDialog`，删除前二次确认。

## 数据模型（Word）

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | `Long` | 主键，自增 |
| `word` | `String` | 单词，大小写不敏感唯一 |
| `meaning` | `String` | 释义 |
| `addedAt` | `Long` | 添加时间，epoch millis |
| `reviewAt` | `Long` | 下次复习时间，epoch millis |
| `memoryStage` | `Int` | 记忆阶段，0..5 |
| `mastered` | `Boolean` | 是否掌握；true 不进入复习队列 |

表名 `words`，索引：`word`（唯一）、`mastered + reviewAt`（到期查询）、`addedAt`（首页排序）。详见 [数据模型说明](docs/data-model.md)。

## 技术栈

| 类别 | 选型 |
| --- | --- |
| 语言 | Kotlin 2.2.10 |
| 构建 | Gradle 9.6.0 + Android Gradle Plugin 9.5.1（Kotlin DSL） |
| UI | Android View + Material 3 + ViewBinding + Navigation，单 Activity 架构 |
| Jetpack | ViewModel、Lifecycle、Navigation、Room、KSP、AppCompat |
| 异步 | Kotlin Coroutines + Flow / StateFlow |
| 持久化 | Room 2.7.2（`room-runtime` / `room-ktx` / `room-compiler`） |
| 桌面小组件 | 原生 AppWidgetProvider + RemoteViews（`widget` 模块） |
| 兼容性 | minSdk 26，targetSdk / compileSdk 37 |

架构采用 **MVVM + Repository**：UI 只依赖 ViewModel，ViewModel 通过 Repository 访问 Room，数据以 `Flow` 暴露；`widget` 作为独立 library 模块，后续通过 ContentProvider / DataStore 与主应用共享今日单词，避免直接耦合 Room 实现。

## 模块结构

```text
dancijiyi/
├── app/                         # 单词记忆主 App
│   ├── src/main/java/com/dancijiyi/
│   │   ├── MainActivity.kt      # 单 Activity + NavHost + 统一 AppBar
│   │   ├── data/                # Room、Repository、AppContainer、importer/exporter
│   │   └── ui/
│   │       ├── wordlist/        # 列表页、Adapter、筛选、导出入口、ViewModel
│   │       ├── detail/          # 详情页、编辑/删除/掌握、ViewModel
│   │       ├── importer/        # 文件选择、权限、解析预览、批量导入
│   │       ├── exporter/        # 导出状态与 ViewModel
│   │       ├── review/          # 复习测试页（骨架）
│   │       └── common/          # ScreenState、格式化、对话框、ViewModelFactory
│   ├── src/main/res/
│   │   ├── navigation/          # nav_graph.xml
│   │   ├── layout/              # 4 个页面、空/加载状态、列表项
│   │   └── values/              # 主题、字符串、颜色
│   └── schemas/                 # Room schema 导出
├── widget/                      # P1 桌面小组件伴生模块（Android Library）
│   └── src/main/
│       ├── java/.../WordWidgetProvider.kt
│       ├── res/layout/widget_word.xml
│       └── res/xml/word_widget_info.xml
├── docs/
│   ├── requirements.md          # 需求文档与页面结构注释
│   └── data-model.md            # 数据模型与 Room 设计说明
├── build.gradle.kts
├── settings.gradle.kts
└── gradle.properties
```

## 构建与运行

环境要求：

- Android Studio（建议最新稳定版）
- JDK 17 及以上（本项目在 JDK 25 下完成编译验证）
- Android SDK Platform 37、Build-Tools 36.0.0

```bash
# 1. 配置 SDK 路径（仅本地生效，不提交）
#    local.properties
#    sdk.dir=/path/to/Android/Sdk
#    Windows 示例：sdk.dir=D\:\\Program\\Android\\SDK

# 2. 编译 Debug APK（首次构建会下载依赖）
./gradlew :app:assembleDebug
# Windows
gradlew.bat :app:assembleDebug

# 3. 安装到设备/模拟器
adb install -r app/build/outputs/apk/debug/app-debug.apk

# 4. 运行测试
./gradlew :app:testDebugUnitTest          # 44 个单元测试
./gradlew :app:connectedDebugAndroidTest  # 2 个设备内测试（需连接设备）

# 5. Release 包（未配置签名时为 unsigned）
./gradlew :app:assembleRelease
# 受限/无写权限环境下 lint 报告可能无法落盘，可跳过：
# ./gradlew :app:assembleRelease -x lintVitalRelease -x lintVitalAnalyzeRelease
```

## 项目结构

```text
dancijiyi/
├── app/                       # 主 App（单词记忆 B4）
│   └── src/main/java/com/dancijiyi/
│       ├── data/              # Room 实体/DAO/仓库、导入导出、ContentProvider、设置
│       ├── domain/ebbinghaus/ # 艾宾浩斯算法（纯 Kotlin）
│       ├── notification/      # 通知渠道、Worker、调度
│       ├── widgetsync/        # 小组件刷新任务
│       └── ui/                # 8 个页面 + 公共组件（状态/权限/格式化）
├── widget/                    # P1 桌面小组件（library 模块）
├── docs/                      # 需求、数据模型、开发文档、测试报告、迭代记录、PPT 大纲、录屏脚本
└── app/schemas/               # Room schema 1~4
```

## 功能演示

标准 Demo 流程（约 3 分钟）：

1. 桌面小组件 → 点「开始复习」进入复习页
2. 复习卡片：「显示释义」→「认识 / 不认识」→ 完成弹窗统计
3. 顶栏「导入」→ 选 txt/csv → 预览 → 批量入库
4. 顶栏「词库」→ 查看词库与单词 → 二次确认删除
5. 顶栏「新词」→ 浏览新词 → 完成提示
6. 顶栏「设置」→ 提醒开关 / 导出 CSV / 版本信息

完整分镜见 [录屏脚本](docs/demo-script.md)。

启动后进入「单词记忆」首页，点击「添加单词」创建词条，点击列表项进入详情，可编辑、删除或标记掌握；顶栏「导入」可选择 txt/csv 词库并批量写入，列表页「导出」可将全部单词保存为 CSV/TXT 到下载目录。数据保存在本地 Room，重启后仍存在。复习页按艾宾浩斯曲线安排到期单词，完成后自动写入下一轮复习时间。

## 仓库

- GitHub：<https://github.com/mxmxbkbk/dancijiyi>
- 初始提交：`feat: 初始化项目仓库，搭建app与widget模块骨架`
- 数据模型提交：`feat: 设计单词数据模型，搭建Room数据库基础结构，补充需求文档`
- 导航骨架提交：`feat: 搭建主App导航框架，完成4个基础页面UI骨架`
- CRUD 提交：`feat: 实现单词基础CRUD，对接Room持久化存储`
- 导入提交：`feat: 实现csv/txt词库批量导入，权限处理与异步解析`
- 导出提交：`feat: 实现csv/txt词库导出，异步导出与存储权限校验`
- 算法提交：`feat: 封装艾宾浩斯遗忘曲线算法工具类`
- 复习队列提交：`feat: 复习页面骨架，按复习时间筛选到期待复习单词`
- 复习交互提交：`feat: 复习卡片交互，标记认识 / 不认识，更新艾宾浩斯复习记录`
- 新词学习提交：`feat: 新词学习页面骨架，筛选无学习记录的新单词队列`
- 词库管理提交：`feat: 词库管理页面，展示、查看单词与删除词库功能`
- 算法补齐提交：`fix: 补齐艾宾浩斯15天档位，修正复习队列等级边界`
- 数据一致性提交：`fix: 同步words.reviewAt，修复列表待复习数量与复习队列不一致`
- 复习提醒提交：`feat: WorkManager实现复习定时通知，通知跳转复习页面`
- 权限与状态统一提交：`feat: 统一权限降级、空态/加载/异常UI，修复协程生命周期泄漏`
- 小组件数据互通提交：`feat: 桌面小组件读取主App单词数据，展示待复习数量，点击跳转App`
- 小组件快捷入口提交：`feat: 小组件增加快捷入口，数据变更主动刷新小组件UI`
- 设置与打磨提交：`refactor: 主AppUI打磨，代码规范重构，修复已知bug`
- 文档与测试报告提交：`docs: 补充开发文档、测试报告、迭代说明，准备PPT材料`
- 收尾提交：`fix: 最终自测修复bug，补齐注释，项目打包就绪，准备验收`
