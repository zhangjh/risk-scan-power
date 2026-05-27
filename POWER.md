---
name: "java-risk-scan"
displayName: "Java存量代码风险识别"
description: "基于AI语义理解和跨文件调用链分析的Java代码风险识别工具。提供Git仓库地址或本地路径，自动扫描36类风险并生成中文Markdown报告。"
keywords: ["java", "风险扫描", "代码审查", "risk scan", "安全审计", "代码质量", "静态分析", "sql注入", "并发安全", "事务", "架构分析", "java risk", "code review"]
author: "dante"
---

# Java存量代码风险识别

本 Power 通过 JavaParser 静态分析器提取代码结构（类、方法、调用链、Spring上下文），再由 AI 按 36 条规则进行语义级深度分析，最终输出中文风险报告。

与 SpotBugs/SonarQube 的核心区别：**理解上下文**，不是看到模式就报，而是沿调用链判断变量是否真正来自不可信源、异常是否在关键路径上、锁是否真的存在竞争。

## 前置条件

| 依赖 | 版本 | 验证命令 |
|------|------|---------|
| JDK | 8+ | `java -version` |
| Maven | 3.6+ | `mvn -version` |
| Git | 任意 | `git --version` |

## 安装（首次使用）

**Step 1：构建分析器**

```bash
cd <本Power目录>/analyzer
mvn package -DskipTests -q
```

构建产物：`analyzer/target/java-code-analyzer-*.jar`（fat jar，包含所有依赖）

**Step 2：记录 jar 路径**

```
ANALYZER_JAR=<本Power目录>/analyzer/target/java-code-analyzer-*.jar
```

安装完成后即可开始扫描。

---

## 使用方式

用户提供 Git 仓库地址或本地路径后，按以下方式触发：

```
扫描远程仓库：
  帮我扫描 https://github.com/example/my-service.git

扫描本地项目：
  扫描本地项目 C:\projects\payment-service
```

AI 会自动执行完整扫描流程，详见 `scan-workflow.md`。

## 规则体系

共 6 大类 36 条规则，详见 `rules-reference.md`：

| 类别 | 规则数 | 典型风险 |
|------|--------|---------|
| 安全 | 7 | SQL注入、SSRF、硬编码凭证 |
| 数据一致性 | 6 | 大事务含外部调用、幂等性缺失 |
| 并发安全 | 6 | 单例可变状态、DCL缺陷、线程池配置 |
| 稳定性 | 6 | 异常被吞、无超时、级联故障 |
| 性能 | 6 | N+1查询、全表查询、锁粒度过大 |
| 架构 | 5 | 上帝类、层级穿透、过度耦合 |

## 加载 Steering 文件的时机

- 执行扫描流程 → `scan-workflow.md`
- 查阅规则定义或分析某条规则 → `rules-reference.md`
