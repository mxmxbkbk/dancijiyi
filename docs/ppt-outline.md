# 答辩 PPT 大纲（10 页）

> 用途：课程验收 / 项目答辩，建议 8–10 分钟讲解。
> 每页给出：标题、要点、配图建议、讲解时间。

## 第 1 页 · 封面

- 标题：**单词记忆** —— 基于艾宾浩斯遗忘曲线的离线单词学习 App
- 副标题：Kotlin + Jetpack（Room / ViewModel / Coroutines / WorkManager）+ 桌面小组件
- 信息：姓名、学号、班级、日期
- 时间：15 秒

## 第 2 页 · 选题背景与目标

- 痛点：背了就忘、复习没有节奏、打开 App 成本高
- 目标：用间隔重复把「记不住」变成「忘不掉」
- 三条主线：**按曲线复习**、**桌面随时看**、**词库自由进出**
- 时间：40 秒

## 第 3 页 · 功能结构

- 图：功能结构树（主 App 八大页面 + 桌面小组件）
- 主 App：列表 / 详情 / 导入 / 导出 / 词库管理 / 复习 / 新词 / 设置
- 小组件：待复习数、今日单词、两个快捷入口
- 时间：50 秒

## 第 4 页 · 技术架构

- 图：UI → ViewModel（StateFlow）→ Repository → Room
- 关键点：单 Activity + Navigation、MVVM、Repository 隔离线程与事务
- 依赖注入：`AppContainer` + `AppViewModelFactory`（轻量，不引 Hilt）
- 时间：50 秒

## 第 5 页 · 数据库设计

- 三张表：`words` / `study_record` / `vocabulary`
- 图：ER 关系（word 1—1 study_record；vocabulary 1—N words）
- 迁移链 v1→v2→v3→v4，含触发器自动建复习记录
- 亮点：v4 数据修复迁移（回填 `words.reviewAt`）
- 时间：60 秒

## 第 6 页 · 艾宾浩斯算法（核心）

- 等级表：5min / 30min / 12h / 1d / 2d / 4d / 7d / 15d（0–7 级）
- 规则：认识 +1、不认识归 0、满级不再排期
- 队列生成：SQL 取到期 → `EbbinghausUtil` 过滤 → 固定顺序会话
- 代码片段：`calculateNextReviewTime` / `onReviewCorrect`
- 测试：8 等级间隔 + 边界（满级/越界/非法）共 7 个用例
- 时间：70 秒

## 第 7 页 · 复习流程实拍

- 截图组：复习卡片 → 看释义 → 点「认识」→ 完成弹窗
- 数据佐证：`study_record(level 0→1)`、`nextReviewAt = now + 30min`
- 关键设计：写回同事务同步 `words.reviewAt`，列表与队列不打架
- 时间：50 秒

## 第 8 页 · 桌面小组件（P1）

- 截图：桌面小组件（待复习 2 个 / abandon / 两个按钮）
- 架构：`WordDataProvider`（exported=false）+ `ContentResolver.call("summary")`
- 刷新：前台立即 + 数据签名变化 + 复习/导入完成 + WorkManager 30 分钟兜底
- 踩坑：RemoteViews 中 `wrap_content` 高度塌缩导致按钮文字消失 → 权重撑满修复
- 时间：60 秒

## 第 9 页 · 工程质量

- 权限：`PermissionGuard` 统一（申请/解释/去设置/降级），拒绝不崩溃
- 状态：`ScreenStateController` 统一加载/空/错误（可重试）
- 异常：全局未捕获日志 + 业务异常转中文提示
- 协程：`viewModelScope` + `repeatOnLifecycle`，无 GlobalScope
- 测试：44 单元测试 + 2 设备内测试 + 20 项手工验收
- 时间：50 秒

## 第 10 页 · 总结与展望

- 已达成：完整链路（导入→学习→复习→通知→小组件）、21 次提交、8 个页面
- 不足：新词学习不写等级、模糊评分未接入、统计缺失、深色模式未专项适配
- 下一步：等级提升、统计面板、备份恢复、深色模式
- 结尾：演示视频二维码 / 仓库地址
- 时间：30 秒

---

## 附：可能的提问与回答要点

| 提问 | 回答要点 |
| --- | --- |
| 为什么不用 SM-2？ | 需求指定艾宾浩斯固定档位，实现简单可验证；算法已封装，可替换 |
| 复习记录为什么不放 words 表？ | 关注点分离，调度字段演进不影响单词本身；也避免宽表 |
| 小组件为什么用 ContentProvider？ | 模块解耦、只暴露聚合数据、无需把 Room 暴露给 widget |
| 数据一致性怎么保证？ | 复习写回同事务双写；v4 迁移回填历史；导入先建词库再挂接 |
| 权限被拒绝会怎样？ | 导入降级为系统选择器；导出提示去设置；通知仅不推送，均不崩溃 |