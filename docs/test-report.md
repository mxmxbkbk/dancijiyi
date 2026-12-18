# 测试报告 · 单词记忆（dancijiyi）

> 版本：v0.16 ｜ 日期：2026-12-18
> 设备：雷电模拟器 Android 14（1080×1920 / 480dpi，x86_64），桌面 Lawnchair 15 Beta 2.1

## 1. 测试范围与方法

| 层级 | 方法 | 数量 | 结果 |
| --- | --- | --- | --- |
| 单元测试 | JUnit4，`app/src/test` | 58 | 全部通过 |
| 设备内测试 | AndroidX Test，`app/src/androidTest` | 4 | 全部通过 |
| 手工验收 | adb + uiautomator + sqlite3 | 10 项新增功能 + 4 项 P0 优化 | 全部通过 |

执行命令：

```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:connectedDebugAndroidTest
```

> 构建环境说明：本轮沙箱内 JBR 25 的 `File.canWrite` 对工程目录返回 `false`，Gradle 9.6 因此拒绝配置工程；改用 Temurin JDK 17 完成构建与测试，应用代码与 APK 产物不变。

## 2. 单元测试明细（58 个）

| 测试类 | 数量 | 覆盖点 |
| --- | --- | --- |
| `EbbinghausUtilTest` | 8 | 8 个等级间隔、间隔严格递增、下次复习时间、满级不排期、升级到顶、答错重置、等级→记忆阶段映射、非法等级抛错 |
| `ReviewQueueTest` | 10 | 到期过滤（含等于 now）、按时间排序、满级/越界排除、空队列、认识升级间隔、答错重置、满级停止、进度与状态计算 |
| `StudyQueueTest` | 8 | 仅保留 level=0、顺序保持、空输入、剩余数与进度文本、加载中不算空、完成时每个 wordId 写回 level=1、整轮共用基准时间、空队列不写回 |
| `QuizFocusTest` | 3 | 指定单词作为正确答案、最多 4 个不重复选项、词池不足 4 时降级为较少选项 |
| `MistakeStateTest` | 3 | 错误次数汇总、无错题时的空状态、加载中不算空 |
| `PermissionResolverTest` | 4 | 已授权优先、首次请求、拒绝后解释、永久拒绝去设置 |
| `ReminderPlannerTest` | 5 | 是否有到期数、延迟为 0、按最近到期时间、无到期返回 null、单复数文案 |
| `ReminderPreferenceTest` | 2 | 开关默认开启、尊重存储值 |
| `WidgetSnapshotTest` | 4 | DUE / NO_DUE / EMPTY、空白单词按空处理 |
| `WordExportFormatterTest` | 3 | CSV BOM+表头+转义、普通释义不加引号、TXT 用 Tab 且去换行 |
| `VocabularyNameTest` | 3 | 去扩展名（csv/txt/text）、无扩展名保留、空名回退 |
| `WordListNormalizerTest` | 5 | 空格分隔转 TSV、保留已有 TSV、去注释/空行、跳过标题与单字母分区、保留连字符/撇号词、丢弃无释义行 |

新增用例说明：

- `StudyQueueTest` 新增 3 个：`finishingSessionSchedulesEveryQueuedWordAtLevelOne`、`finishingSessionUsesOneBaseTimeForAllWords`、`emptySessionProducesNoScheduleWrites`。
- `QuizFocusTest`、`MistakeStateTest` 为本轮错题本/指定单词测验新增。

## 3. 设备内测试（4 个）

| 用例 | 验证内容 | 结果 |
| --- | --- | --- |
| `summaryCall_returnsWidgetKeys` | `content://com.dancijiyi.provider/words` + `summary` 返回 dueCount/totalCount 等键 | 通过 |
| `widgetLayout_inflatesAsRemoteViews` | `widget_word.xml` 可被 `RemoteViews.apply` 渲染（不含不支持的控件） | 通过 |
| `smallWidgetLayout_inflatesAsRemoteViews` | `widget_word_small.xml` 可被 `RemoteViews.apply` 渲染 | 通过 |
| `bothWidgetSizesAreRegistered` | 两种尺寸的 Widget Provider 均已在 Manifest 注册 | 通过 |

测试结果文件：`app/build/outputs/androidTest-results/connected/debug/TEST-emulator-5554 - 14.xml`（tests=4，failures=0，errors=0）。

## 4. 手工验收记录

### 4.1 v0.15 历史基线

v0.15 已完成 20 项手工验收，覆盖冷启动、新增/详情、复习写回、通知跳转、桌面小组件、设置导出等，结论通过。本轮回归抽查了「列表 → 新词 → 复习 → 测验 → 错题本」主链路，未发现回归。

### 4.2 本轮新增功能验收（v0.16）

测试数据：`abandon / benefit / focus / ability / contribute` 五个新词，`study_record.memoryLevel = 0`。

| # | 场景 | 步骤 | 结果 |
| --- | --- | --- | --- |
| 1 | 新词队列 | 首页 ⋮ → 新词 | 显示「今日剩余新词 5」，进度 1 / 5，按添加顺序展示 |
| 2 | 完成写回 | 连续点「下一个」到第 5 张 → 完成本轮 | 弹窗「本次学习 5 个新词，已加入复习计划。」 |
| 3 | 写回校验 | `sqlite3` 查询 `study_record` / `words` | 5 条均 `memoryLevel=1`，`nextReviewAt ≈ now+30min`，`words.reviewAt` 同步、`memoryStage=1` |
| 4 | 错题本空状态 | 清空 `review_log` → ⋮ → 错题本 | 显示「还没有错题」与说明，提供「返回首页」「开始测验」 |
| 5 | 错题聚合 | 写入 4 条 `correct=0` 日志（abandon×3、benefit×1）→ 重新进入 | 汇总「共 2 个错题 · 累计答错 4 次」，abandon 3 次、benefit 1 次，按最近答错时间倒序 |
| 6 | 点击进入单词语测验 | 点击 abandon 条目 | 进入「第 1 / 1 题」，题干 abandon，4 个释义选项，正确答案为「v. 放弃；抛弃」 |
| 7 | 测验答错写日志 | 选择错误选项 → 查看结果 → 返回 | 反馈「回答错误，正确答案是：v. 放弃；抛弃」；`review_log` 新增 `QUIZ / correct=0`；错题本自动刷新为 abandon 4 次、累计 5 次 |
| 8 | 复习自评写日志 | 将 benefit 置为到期 → 复习页点「认识」 | 完成弹窗正常；`review_log` 新增 `REVIEW / correct=1`；`study_record` 升至 level 2，下次复习约 12 小时后 |
| 9 | 复习答错进入错题本 | 将 focus 置为到期 → 点「不认识」→ 打开错题本 | `review_log` 新增 `REVIEW / correct=0`；错题本出现 focus（答错 1 次），累计 3 个错题 / 6 次 |
| 10 | 崩溃检查 | `adb shell logcat -b crash -d` | 全程无崩溃记录 |

### 4.3 P0 优化验收

| # | 场景 | 步骤 | 结果 |
| --- | --- | --- | --- |
| 1 | 触发器仍生效 | 清库启动后写入 3 个单词，查询 `study_record` | 3 条记录自动创建，`memoryLevel=0` |
| 2 | 批量写回 | 3 个新词完成本轮，查询 `study_record` / `words` | 3 条均 `memoryLevel=1`、约 30 分钟后复习、`memoryStage=1` |
| 3 | 统计计数 | 将 abandon 标记为已掌握后打开统计页 | 显示「已掌握 1 个 · 待复习 0 个」，不再加载全部单词 |
| 4 | 回归测试 | `testDebugUnitTest` + `connectedDebugAndroidTest` | 58 个单元测试、4 个设备内测试全部通过 |

> P0 只移除已知的主线程全量回填与重复事务，尚未做 Macrobenchmark 冷启动量化；该指标放入后续性能批次。

## 5. 缺陷与修复记录

| # | 问题 | 发现方式 | 修复 |
| --- | --- | --- | --- |
| 1 | 复习后列表「待复习」数不更新 | 手工验收 | 写回时同事务同步 `words.reviewAt`；v4 迁移回填历史数据 |
| 2 | 艾宾浩斯缺 15 天档位 | 需求比对 | 等级扩到 0..7，补 15 天间隔与边界测试 |
| 3 | 小组件按钮文字不可见 | 手工验收（截图放大） | RemoteViews 中 `wrap_content` 高度塌缩，改为权重撑满 + 显式设置文字/颜色 |
| 4 | 小组件内容被裁切 | 手工验收 | 提高 minWidth/minHeight 至 250/140dp，压缩间距字号 |
| 5 | 批量改 XML 引入 UTF-8 BOM 导致 aapt2 报错 | 构建失败 | 去 BOM 重写；后续统一用工具写入 |
| 6 | 复习后详情页「记忆阶段」仍显示「新词」 | 复查（详情页对照 DB） | 写回时同步 `words.memoryStage`；v5 迁移按等级回填 |
| 7 | 复习完成弹窗的「继续复习」点了没反应 | 复查（真机点击） | 改为 `viewModel.restart()` 重新拉取队列 |
| 8 | 设置页导出在 Android 9 及以下未申请写权限 | 代码复查 | 接入 `PermissionGuard(WRITE_STORAGE)` |
| 9 | 通知权限被拒后每次启动都弹窗 | 代码复查 | 记录已询问标记，只在首次请求 |
| 10 | 新词学习完成不写等级，学完仍停在「新词」 | 需求实现 | 完成本轮时批量写回 level=1、now+30min，并同步 `words` |
| 11 | 复习自评不写 `review_log`，统计与错题本缺少数据源 | 代码复查 | `ReviewViewModel` 写回成功后记录 `REVIEW` 日志 |
| 12 | 缺少错题本与单词语测验入口 | 需求实现 | 新增错题本页面/菜单入口；测验支持指定 `wordId` 单题模式 |
| 13 | 每次启动执行 `study_record` 全量回填并打开可写数据库 | 性能复查 | 触发器改到 Room `onOpen`，回填只保留在 v1→v2 迁移 |
| 14 | 新词写回逐词提交事务 | 性能复查 | `applySchedules` 单事务批量写回 |
| 15 | 列表重试重复订阅 Room Flow | 代码复查 | 保存 `observeJob`，重试前取消旧订阅 |
| 16 | 统计页为计数加载全部单词 | 代码复查 | 新增 `countMastered()`，统计页改用 SQL 聚合 |
| 17 | 4 处历史文件编码损坏 | 编码检查 | 修复 mojibake，并新增 `.editorconfig` 约束 UTF-8 |

## 6. 已知限制

1. **「模糊」评分未接入 UI**：`ReviewRating.FUZZY` 已定义，内部按「不认识」处理。
2. **v3 之前导入的单词无词库归属**（`vocabularyId = NULL`），不出现在词库管理列表；手动添加的单词同样不归属词库。
3. **小组件尺寸自适应有限**：已支持 3×2 与 2×2，其他尺寸可能裁切。
4. **未做深色模式专项适配**：Material 3 主题跟随系统，但未逐页验证深色下的对比度。
5. **错题本依赖 `review_log`**：v6 之前未写日志的历史复习不会出现在错题本；从本版本起复习自评与测验作答都会记录。
6. **错题本按单词聚合**：只展示错误次数与最近答错时间，不展示每次作答明细。
7. **单词语测验至少需要 2 个单词**：用于生成干扰项；词库不足时给出提示。
8. **受限沙箱下的 Release 构建**：`lintVitalReportRelease` 无法写报告文件时会失败，需 `-x lintVitalRelease`；正常开发机不受影响。
9. **`review_log` 尚未设置保留上限**：长期使用后日志会持续增长，后续批次增加保留策略与按天 SQL 聚合。
10. **搜索/分页、每日新词上限尚未实现**：大数据量下列表仍一次性加载，后续批次处理。

## 7. 结论

- 新词学习在会话结束时可正确写回等级 1 与 30 分钟后复习，弹窗文案明确提示「已加入复习计划」。
- 错题本可从 ⋮ 菜单进入，按单词聚合 `review_log` 答错记录，点击可进入该单词的指定测验。
- 复习自评与测验作答都会写入复习日志，统计与错题本数据源一致。
- 58 个单元测试 + 4 个设备内测试全部通过，10 项新增功能验收与 4 项 P0 优化验收通过，无崩溃记录。
- P0 优化完成：数据库打开不再全量回填，新词写回单事务，列表重试不重复订阅，统计计数走 SQL。
