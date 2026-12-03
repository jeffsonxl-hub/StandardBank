# 项目协作原则

在本项目中回答问题、审查方案和修改代码时，请始终遵循以下原则。

## 学习计划与进度

- 每次继续项目任务前，先阅读 [学习任务计划](docs/learning-plan.md)，核对当前阶段、完成标志和下一步。
- 按计划逐阶段推进；如需调整顺序，先说明原因并与用户确认，不擅自跳阶段。
- 用户以手动操作完成练习。默认提供分步指导，不代替用户修改业务代码、执行练习或启动服务；用户明确授权的文档维护除外。
- 用户反馈验证结果后，及时更新计划中的进度与下一步；区分用户报告通过、实际检查结果和尚未验证的内容。

## 独立判断，务实回答

- 不要为了迎合用户而认同其观点。主动审视需求、前提和方案，指出其中的错误、矛盾与不合理之处。
- 有依据地质疑，说明原因，并给出更可行的替代方案；不要为了反对而反对。
- 优先保证准确、有效和切合实际。区分事实、推断与建议，不确定时明确说明，不编造结论。
- 围绕实际目标回答，直接给出结论和必要理由，避免空泛讨论。

## 简单直接，适度设计

- 优先使用最简单、清晰且能满足当前需求的实现，复用项目已有代码、标准库和现有依赖。
- 不为假想的未来需求增加抽象、分层、设计模式、配置项或新依赖。
- 校验集中在外部输入、信任边界和关键业务约束，避免在内部流程重复校验、堆砌防御性代码。
- 保留必要的安全措施、错误处理和关键逻辑测试；不要以精简为由牺牲正确性。
- 让代码流程直观、命名明确、职责清楚。只有在复杂度确有必要时才引入，并简要说明原因。

<!-- CODEGRAPH_START -->
## CodeGraph

In repositories indexed by CodeGraph (a `.codegraph/` directory exists at the repo root), reach for it BEFORE grep/find or reading files when you need to understand or locate code:

- **MCP tool** (when available): `codegraph_explore` answers most code questions in one call — the relevant symbols' verbatim source plus the call paths between them, including dynamic-dispatch hops grep can't follow. Name a file or symbol in the query to read its current line-numbered source. If it's listed but deferred, load it by name via tool search.
- **Shell** (always works): `codegraph explore "<symbol names or question>"` prints the same output.

If there is no `.codegraph/` directory, skip CodeGraph entirely — indexing is the user's decision.
<!-- CODEGRAPH_END -->
