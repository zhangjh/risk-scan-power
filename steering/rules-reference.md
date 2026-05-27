# 规则参考手册

共 6 大类 36 条规则。每条规则包含：ID、名称、严重级别、触发条件、分析要点。

---

## 安全风险（SEC）

### SEC-001 SQL注入风险 `CRITICAL`

字符串拼接构造 SQL，且拼接内容可追溯到外部输入。

**候选条件：** 方法体包含 `"SELECT..." +`、`String.format(...select...)` 等模式  
**分析要点：** 沿调用链（depth=2）追踪拼接变量来源，排除常量拼接和测试类  
**排除：** `@Test` 方法、测试类

---

### SEC-002 硬编码凭证 `CRITICAL`

代码中出现硬编码的密码、密钥、token 等。

**候选条件：** 字段/变量名匹配 `password|passwd|secret|token|apikey|api_key|access_key|private_key|credential`，且赋值为字符串字面量  
**分析要点：** 区分真实凭证 vs 测试 mock 值 vs 配置模板占位符（如 `${xxx}`）  
**排除：** 测试类、路径含 test/mock/example/template 的文件

---

### SEC-003 不安全的反序列化 `CRITICAL`

使用 `ObjectInputStream.readObject()` 或 `XMLDecoder`，且数据来自外部输入。

**候选条件：** 调用 `ObjectInputStream`、`readObject()`、`XMLDecoder`、`fromXML()`  
**分析要点：** 追踪数据源是否可信（内部 RPC 框架 vs 用户上传数据）

---

### SEC-004 路径遍历 `HIGH`

文件操作路径来自外部输入，未做规范化校验。

**候选条件：** 调用 `new File(`、`Paths.get(`、`FileInputStream(`、`FileOutputStream(`，且参数来自外部  
**分析要点：** 判断路径是否经过白名单校验或 `canonicalPath` 处理

---

### SEC-005 SSRF 风险 `HIGH`

HTTP 请求 URL 来自外部输入或数据库存储的用户可控数据。

**候选条件：** 调用 `RestTemplate.(get|post|...)`、`HttpClient.execute`、`URL(...).open`、`OkHttpClient`，且 URL 参数来自外部  
**分析要点：** 追踪 URL 来源，判断是否可被攻击者控制

---

### SEC-006 敏感数据未脱敏返回 `HIGH`

REST 接口返回的 DTO/VO 包含身份证、手机号、银行卡号等敏感字段，未脱敏。

**候选条件：** `@RestController`/`@Controller` 类，返回类型字段名匹配 `idCard|identity|phone|mobile|bankCard|cardNo|email`  
**分析要点：** 判断字段是否经过脱敏处理（如 `***` 替换）

---

### SEC-007 缺少鉴权保护的敏感接口 `HIGH`

涉及删除、管理、配置等操作的接口无权限校验注解。

**候选条件：** `@RestController`/`@Controller` 类，方法名匹配 `delete|remove|admin|manage|config|setting`，且无 `@PreAuthorize`/`@Secured`/`@RolesAllowed`  
**分析要点：** 根据方法语义判断敏感程度，结合业务上下文

---

## 数据一致性（DC）

### DC-001 大事务包含外部调用 `HIGH`

`@Transactional` 方法内包含 RPC/HTTP/MQ 调用。

**候选条件：** `@Transactional` 方法内调用 `*Client.`、`FeignClient`、`RestTemplate.`、`*Producer.send`、`*Template.send`  
**分析要点：** 外部调用超时会导致事务超时；外部调用成功但事务回滚会导致数据不一致

---

### DC-002 缓存与 DB 双写无一致性保障 `HIGH`

同时操作缓存和数据库，缺少一致性保障。

**候选条件：** 方法内同时调用缓存操作（`*Cache.put/set/delete`、`RedisTemplate.*`）和 DB 操作（`*Dao.insert/update`、`*Mapper.insert/update`）  
**分析要点：** 判断操作顺序和失败场景下的一致性

---

### DC-003 事务传播行为不当 `MEDIUM`

内层 `@Transactional` 传播行为与外层不匹配。

**候选条件：** `@Transactional` 方法被另一个 `@Transactional` 方法调用  
**分析要点：** `REQUIRES_NEW` 导致内层提交后外层回滚；`NOT_SUPPORTED` 导致部分操作在事务外执行

---

### DC-004 事务自调用失效 `HIGH`

同类内部调用 `@Transactional` 方法，Spring AOP 代理不生效。

**候选条件：** `@Transactional` 方法被同一个类的其他方法直接调用（非通过代理）  
**分析要点：** `this.method()` 调用绕过 Spring 代理，事务注解失效

---

### DC-005 分布式操作缺少补偿机制 `HIGH`

跨服务多步写操作，中间步骤失败后无回滚/补偿逻辑。

**候选条件：** 方法内包含 2 个以上 `*Service.(create|update|delete|save|deduct)` 或 `*Client.(create|update|delete)` 调用  
**分析要点：** 判断失败场景下是否有补偿逻辑（try-catch + 回滚调用）

---

### DC-006 幂等性缺失 `HIGH`

支付/扣款/创建订单等关键接口无幂等保护。

**候选条件：** `@RestController`/`@Controller` 类，方法名匹配 `pay|charge|deduct|transfer|withdraw|refund|create.*order`，且方法体不含 `idempotent|dedup|requestId|orderNo.*exist|lock`  
**分析要点：** 网络重试或用户重复点击会导致重复扣款/发货

---

## 并发安全（CC）

### CC-001 Spring 单例 Bean 中的可变共享状态 `HIGH`

单例 Bean 中存在非线程安全的可变实例变量。

**候选条件：** `@Service`/`@Component`/`@Controller`/`@RestController`/`@Repository` 类，有可变实例字段  
**排除：** `@Autowired`/`@Resource`/`@Inject`/`@Value` 注入的字段、`final` 字段、`AtomicInteger`/`ConcurrentHashMap`/`ThreadLocal` 类型  
**分析要点：** 并发请求共享同一 Bean 实例，可变字段会产生数据竞争

---

### CC-002 锁顺序不一致导致潜在死锁 `HIGH`

多个方法获取多把锁时顺序不一致。

**候选条件：** 方法内包含 2 个以上 `synchronized(`、`.lock()`、`.tryLock()`  
**分析要点：** 跨方法追踪锁的嵌套顺序，判断是否存在 A→B 和 B→A 的交叉

---

### CC-003 双重检查锁定实现缺陷 `MEDIUM`

DCL 模式缺少 `volatile` 修饰符。

**候选条件：** 方法体同时包含 `if (... == null)` 和 `synchronized`  
**分析要点：** 无 `volatile` 时 JVM 指令重排序可能导致其他线程看到部分初始化的对象

---

### CC-004 线程池配置不当 `HIGH`

使用无界队列或直接 `new Thread`。

**候选条件：** 方法体包含 `new Thread(`、`Executors.newFixedThreadPool`、`Executors.newCachedThreadPool`、`Executors.newSingleThreadExecutor`、`new LinkedBlockingQueue()`（无容量参数）  
**分析要点：** `Executors.newFixedThreadPool` 使用无界 `LinkedBlockingQueue`，任务堆积会导致 OOM

---

### CC-005 CompletableFuture 异常未处理 `MEDIUM`

`CompletableFuture` 链缺少 `exceptionally`/`handle`/`whenComplete`。

**候选条件：** 方法体包含 `CompletableFuture.`，但不包含 `.exceptionally(`/`.handle(`/`.whenComplete(`  
**分析要点：** 异步任务异常被静默吞掉，问题无法追踪，上层以为成功

---

### CC-006 非线程安全集合在并发场景使用 `HIGH`

`HashMap`/`ArrayList` 等作为单例 Bean 的实例字段。

**候选条件：** `@Service`/`@Component` 类，实例字段类型为 `HashMap`/`ArrayList`/`HashSet`/`LinkedList`，且非 `final`  
**分析要点：** 并发读写 `HashMap` 可能导致死循环（JDK 7）或数据丢失（JDK 8+）

---

## 稳定性（ST）

### ST-001 关键路径异常被吞 `HIGH`

关键业务路径上异常被 catch 后未正确处理。

**候选条件：** 有 catch 块，且 catch 体匹配空块 `{}` 或仅打印日志后结束  
**分析要点：** 根据调用链判断业务重要性；上游依赖返回值判断成功时，异常时返回默认值会导致静默失败

---

### ST-002 外部调用无超时设置 `HIGH`

HTTP/RPC 调用未配置超时。

**候选条件：** 调用 `RestTemplate.`、`HttpClient`、`OkHttpClient`、`*FeignClient`、`Socket(`，且类中不含 `connectTimeout|readTimeout|socketTimeout|timeout`  
**分析要点：** 外部服务 hang 住时线程被长时间占用，线程池耗尽引发级联故障

---

### ST-003 外部依赖无降级保护 `HIGH`

关键路径上的外部调用缺少熔断/降级。

**候选条件：** 调用 `*Client.`、`RestTemplate.`、`*FeignClient`，且类/方法无 `@HystrixCommand`/`@CircuitBreaker`/`@Retry`/`@Fallback`  
**分析要点：** 判断该调用是否在关键路径上（vs 可降级的非核心功能）

---

### ST-004 级联故障风险 `HIGH`

循环体内调用外部服务。

**候选条件：** 循环体内调用 `*Client.`、`RestTemplate.`、`*Dao.`、`*Mapper.`、`*Repository.`  
**分析要点：** 单次调用延迟被放大 N 倍，外部服务慢响应迅速耗尽线程池

---

### ST-005 无限重试无退避 `MEDIUM`

重试逻辑缺少退避策略和最大次数限制。

**候选条件：** 方法体包含 `while.*retry|for.*retry` 或 `@Retryable`，但不含 `Thread.sleep|backoff|BackOff|maxAttempts`  
**分析要点：** 目标服务故障时产生重试风暴，加剧故障

---

### ST-006 资源泄漏 `MEDIUM`

文件流、数据库连接等未在 `finally` 或 `try-with-resources` 中关闭。

**候选条件：** 方法体包含 `new FileInputStream`/`new FileOutputStream`/`new BufferedReader`/`DriverManager.getConnection`/`new Socket(`，但不含 `try (` 或 `finally.*close()`  
**排除：** Spring JdbcTemplate、MyBatis SqlSession 等框架自动管理的场景

---

## 性能（PF）

### PF-001 N+1 查询（跨方法） `HIGH`

循环体内触发数据库查询。

**候选条件：** 循环体内调用 `*Dao.`、`*Mapper.`、`*Repository.(find|get|query|select)`、`*Service.(get|find|query|load)`  
**分析要点：** 沿调用链（depth=2）追踪，判断循环内的 Service 方法是否最终触发 DB 操作

---

### PF-002 大事务导致连接池占用 `HIGH`

`@Transactional` 方法行数超过 50 行。

**候选条件：** `@Transactional` 方法，行数 > 50  
**分析要点：** 包含耗时计算、大量循环、外部调用时长时间占用数据库连接

---

### PF-003 全表查询无分页 `MEDIUM`

Mapper/Repository 方法返回 `List` 但无分页参数。

**候选条件：** `@Repository`/`@Mapper` 类中，返回类型为 `List`，参数不含 `page|limit|offset|Pageable`  
**分析要点：** 判断是否有上游限制（如定时任务且数据量可控）

---

### PF-004 同步阻塞在异步上下文 `MEDIUM`

WebFlux/Reactor 上下文中执行阻塞 IO。

**候选条件：** 类使用 `Mono|Flux|WebFlux`，方法体包含 `.block()`、`Thread.sleep`、`*InputStream`、`JDBC|JdbcTemplate`  
**分析要点：** 阻塞事件循环线程导致整个服务吞吐量下降

---

### PF-005 正则表达式回溯风险（ReDoS） `MEDIUM`

使用可能导致灾难性回溯的正则表达式。

**候选条件：** 方法体包含 `Pattern.compile(`、`.matches(`、`.replaceAll(`  
**分析要点：** 检查正则是否包含嵌套量词（如 `(a+)+`、`(a|aa)+`）

---

### PF-006 锁粒度过大 `MEDIUM`

`synchronized` 修饰整个方法或锁住大段非临界区代码。

**候选条件：** 方法修饰符含 `synchronized`，且方法行数 > 20  
**分析要点：** 判断 synchronized 块内是否包含大量非临界区代码（如日志、计算）

---

## 架构（AR）

### AR-001 上帝类（God Class） `MEDIUM`

单个类承担过多职责。

**候选条件：** 方法数 > 20 且行数 > 500  
**分析要点：** 分析方法语义聚合度，而非仅看行数；混合多个领域职责才是问题

---

### AR-002 循环依赖 `MEDIUM`

包或模块之间存在循环依赖。

**候选条件：** 包依赖图中存在环  
**分析要点：** 区分技术性循环依赖（可通过接口解耦）和业务性循环依赖（需重新划分领域）

---

### AR-003 层级穿透 `MEDIUM`

Controller 直接调用 DAO/Mapper，或 Service 直接使用 HttpServletRequest。

**候选条件：** Controller 类注入 `*Dao`/`*Mapper`/`*Repository`；Service 类使用 `HttpServletRequest`/`HttpServletResponse`/`HttpSession`  
**分析要点：** 破坏分层架构，业务逻辑散落各层

---

### AR-004 隐式耦合（共享数据库表） `HIGH`

多个服务/模块直接读写同一张数据库表。

**候选条件：** 多个模块的 Mapper 操作同一张表  
**分析要点：** 表结构变更影响多方，形成隐式耦合

---

### AR-005 过度耦合 `MEDIUM`

单个类依赖超过 15 个其他类（高扇出）。

**候选条件：** 类的依赖数 > 15（排除 `String`/`List`/`Map`/`Logger`/`Integer`/`Long` 等通用类型）  
**分析要点：** 任何被依赖类的变更都可能影响该类，测试困难
