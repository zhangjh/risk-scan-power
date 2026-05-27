# 扫描执行工作流

用户提供 Git 仓库地址或本地路径后，按以下步骤执行完整扫描。

## Step 1：准备目标代码

**远程仓库：**
```bash
git clone --depth=1 {repo_url} ./risk-scan-target
```

**本地路径：** 直接使用，无需克隆。

## Step 2：运行 Java 分析器

```bash
java -jar "{ANALYZER_JAR}" "{target_path}" "./analysis-output.json"
```

`ANALYZER_JAR` 为 Power 目录下 `analyzer/target/java-code-analyzer-*.jar` 的完整路径。

分析器输出进度日志，完成后生成 `analysis-output.json`，包含：
- `project`：项目基本信息（模块、依赖、文件数、总行数）
- `classes`：每个类的完整信息（注解、字段、方法、调用链、catch块、锁、循环）
- `callGraph`：方法调用图
- `springContext`：Spring Bean 注册关系

> 如果 `java` 命令报错（如 Android Studio JBR 路径问题），用系统中可用的 JDK 完整路径替代，例如：
> `"C:\Users\xxx\.jdks\ms-17.0.16\bin\java.exe" -jar ...`

## Step 3：规则驱动的 AI 分析

读取 `analysis-output.json`，按以下 6 个规则文件逐类分析（规则详情见 `rules-reference.md`）：

| 序号 | 规则文件 | 类别 | 规则数 |
|------|---------|------|--------|
| 1 | security.yaml | 安全风险 | 7 |
| 2 | data-consistency.yaml | 数据一致性 | 6 |
| 3 | concurrency.yaml | 并发安全 | 6 |
| 4 | stability.yaml | 稳定性 | 6 |
| 5 | performance.yaml | 性能 | 6 |
| 6 | architecture.yaml | 架构 | 5 |

**每条规则的分析步骤：**

1. 根据 `candidate_filter` 从 JSON 中筛选候选代码段
2. 沿 `callGraph` 展开 `context_depth` 层调用链，获取上下文
3. 结合候选代码 + 调用链上下文进行语义判断
4. 只保留置信度 MEDIUM/HIGH 的风险项

**报告倾向原则（重要）：**
- 遇到模糊情况，**默认报出，由人工判断**，而不是自行排除
- 不要用"业务上合理"、"有其他机制兜底"、"影响较小"等理由主动降低置信度
- 排除一个候选点，必须有明确的代码证据（如：变量确实来自常量、确实有超时配置、确实有鉴权注解），而不是推断或假设

**进度输出格式：**
```
🔍 [1/6] 安全风险扫描中... SEC-001 (SQL注入): N 个候选点
✅ [1/6] 安全风险扫描完成，发现 X 个风险项
```

### 分析要点

**安全类（SEC）：**
- SQL注入：追踪拼接变量是否来自 Controller 参数、MQ 消息体等不可信源，排除常量拼接
- 硬编码凭证：区分真实凭证 vs 测试 mock 值 vs 配置占位符
- SSRF：URL 参数来自**外部输入、数据库字段、配置中心动态值**均视为不可信源；来自代码常量或 `@Value` 注入的固定配置才可排除。数据库字段（如 `callback_url`、`notify_url`）即使是内部系统写入，也应报告，因为数据库被篡改是真实攻击面
- 鉴权缺失：**不能只靠方法名关键词判断**。需综合评估整个 Controller 的业务语义——涉及 Token 管理、用户数据操作、资源生成/删除的接口，即使方法名不含 delete/admin，也应检查是否有鉴权保护
- 敏感数据返回：检查接口返回的 DTO/VO 中是否包含 Token、密钥、完整凭证等字段，不限于手机号/身份证

**数据一致性类（DC）：**
- 大事务：`@Transactional` 方法内是否有 FeignClient/RestTemplate/MQ 调用
- 幂等性：不限于支付/扣款场景。**会触发外部调用（AI 接口、第三方 API）、消耗配额、或产生回调通知的任务提交接口**，重复提交同样有幂等风险，应检查是否有幂等键或去重机制
- 分布式补偿：多步操作中，若某步骤失败后前序步骤的结果无法被外部感知或重触发（如任务状态已更新但回调通知失败），应报告
- 事务自调用：同类内部调用 `@Transactional` 方法（Spring AOP 代理失效）

**并发安全类（CC）：**
- 单例可变状态：排除 `@Autowired`/`@Resource` 注入的依赖、`final` 字段、`ThreadLocal`
- DCL 缺陷：检查 `volatile` 修饰符是否缺失；同时检查锁对象容器（如 `ConcurrentHashMap<K, Object>`）是否存在**无限增长**问题（key 只增不减，长期运行会导致内存泄漏）
- CompletableFuture 异常：**不能只看最外层链是否有 `exceptionally`**。若内部 `supplyAsync` 的任务 catch 异常后返回空集合/默认值，外层的 `exceptionally` 感知不到，属于异常被静默吞掉，应报告
- 线程池：`Executors.newFixedThreadPool` 使用无界队列、直接 `new Thread`

**稳定性类（ST）：**
- 异常被吞：空 catch 块、仅打印日志后返回默认值、**catch 后返回空集合/null/默认对象导致上层无法区分"正常空结果"和"异常"**，均属于异常被吞
- 无超时：
  - `HttpURLConnection`/`HttpClient`/`OkHttpClient`：检查代码中是否有 `setConnectTimeout`/`setReadTimeout`
  - `FeignClient`：检查代码中是否有针对该 Client 的超时配置；**若代码中找不到，应报告**，不能假设 yaml 中有全局配置
- 无降级：关键路径上的 FeignClient 调用（回调通知、外部 webhook）缺少熔断/降级，应报告

**性能类（PF）：**
- N+1：循环体内调用 Dao/Mapper/Repository，或调用最终触发 DB 操作的 Service 方法
- 全表查询：Mapper 接口返回 `List` 但无分页参数；即使当前未被调用，也应报告（预留接口随时可能被使用）
- 锁粒度：`synchronized` 块内包含数据库 IO、网络调用等耗时操作，即使锁对象是细粒度的，也应报告（锁持有时间与外部调用耗时直接相关）

**架构类（AR）：**
- 上帝类：方法数 > 20 且行数 > 500 即应报告；**不要因为"方法语义聚合"而排除**——职责过多本身就是问题，聚合度高只影响修复优先级，不影响是否报告
- 层级穿透：**不限于 Controller**。EventListener、定时任务、消息消费者等直接注入 Mapper/Repository，跳过 Service 层，均应报告
- 过度耦合：注入依赖数 > 10 即应报告（规则阈值 15 是硬过滤，10 以上值得关注）

## Step 4：生成报告

按以下格式生成 `./risk-report.md`：

```markdown
# 代码风险识别报告

## 项目信息
| 项目 | 值 |
|------|-----|
| 仓库地址 | `{repo_url_or_path}` |
| 扫描时间 | `{date}` |
| Java文件数 | `{total_files}` |
| 代码总行数 | `{total_lines}` |
| 模块数 | `{module_count}` |

## 风险概览
| 等级 | 数量 |
|------|------|
| 🔴 CRITICAL | N |
| 🟠 HIGH | N |
| 🟡 MEDIUM | N |

---

## 🔴 CRITICAL / 🟠 HIGH / 🟡 MEDIUM 风险项

### [{rule_id}] {rule_name}

**位置**: `{file_path}` - `{class}.{method}()`

**风险描述**: ...

**影响分析**: ...

**相关代码**:
\`\`\`java
{code_snippet}
\`\`\`

**调用链上下文**:
\`\`\`
{caller} → {current} → {callee}
\`\`\`

**修复建议**: ...

**置信度**: HIGH / MEDIUM
```

**报告要求：**
- 语言：中文
- 只报告置信度 MEDIUM/HIGH 的风险项
- 每个风险项必须包含具体文件路径和行号
- 修复建议必须具体可操作，不能只说"增加校验"

报告末尾附加以下附录：

```markdown
## 附录

### 扫描规则清单
| ID | 规则名称 | 类别 | 风险数 |
|----|---------|------|--------|
| SEC-001 | SQL注入风险 | 安全 | N |
| SEC-002 | 硬编码凭证 | 安全 | N |
| SEC-003 | 不安全的反序列化 | 安全 | N |
| SEC-004 | 路径遍历 | 安全 | N |
| SEC-005 | SSRF风险 | 安全 | N |
| SEC-006 | 敏感数据未脱敏返回 | 安全 | N |
| SEC-007 | 缺少鉴权保护的敏感接口 | 安全 | N |
| DC-001 | 大事务包含外部调用 | 数据一致性 | N |
| DC-002 | 缓存与DB双写无一致性保障 | 数据一致性 | N |
| DC-003 | 事务传播行为不当 | 数据一致性 | N |
| DC-004 | 事务自调用失效 | 数据一致性 | N |
| DC-005 | 分布式操作缺少补偿机制 | 数据一致性 | N |
| DC-006 | 幂等性缺失 | 数据一致性 | N |
| CC-001 | Spring单例Bean中的可变共享状态 | 并发安全 | N |
| CC-002 | 锁顺序不一致导致潜在死锁 | 并发安全 | N |
| CC-003 | 双重检查锁定实现缺陷 | 并发安全 | N |
| CC-004 | 线程池配置不当 | 并发安全 | N |
| CC-005 | CompletableFuture异常未处理 | 并发安全 | N |
| CC-006 | 非线程安全集合在并发场景使用 | 并发安全 | N |
| ST-001 | 关键路径异常被吞 | 稳定性 | N |
| ST-002 | 外部调用无超时设置 | 稳定性 | N |
| ST-003 | 外部依赖无降级保护 | 稳定性 | N |
| ST-004 | 级联故障风险 | 稳定性 | N |
| ST-005 | 无限重试无退避 | 稳定性 | N |
| ST-006 | 资源泄漏 | 稳定性 | N |
| PF-001 | N+1查询（跨方法） | 性能 | N |
| PF-002 | 大事务导致连接池占用 | 性能 | N |
| PF-003 | 全表查询无分页 | 性能 | N |
| PF-004 | 同步阻塞在异步上下文 | 性能 | N |
| PF-005 | 正则表达式回溯风险(ReDoS) | 性能 | N |
| PF-006 | 锁粒度过大 | 性能 | N |
| AR-001 | 上帝类（God Class） | 架构 | N |
| AR-002 | 循环依赖 | 架构 | N |
| AR-003 | 层级穿透 | 架构 | N |
| AR-004 | 隐式耦合（共享数据库表） | 架构 | N |
| AR-005 | 过度耦合 | 架构 | N |

### 扫描统计
- 总规则数: 36
- 实际触发规则数: {triggered_count}
- 确认风险数: {total_risks}（HIGH: {high_count}，MEDIUM: {medium_count}）
```

## Step 5：清理临时文件

```bash
# 如果克隆了远程仓库
rm -rf ./risk-scan-target

# 删除分析器输出
rm -f ./analysis-output.json
```
