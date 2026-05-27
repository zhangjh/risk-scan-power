# Java存量代码风险识别 Power

基于AI语义理解和跨文件调用链分析的Java代码风险识别工具，以 **Kiro Power** 形式提供，对话式交互，用户只需提供Git地址或本地路径即可获得完整的风险报告。

## 安装

### 方式一：从本地路径安装（推荐开发/调试）

1. Clone 本项目到本地
2. 构建分析器：
   ```bash
   cd analyzer
   mvn package -DskipTests -q
   ```
3. 打开 Kiro → Powers 面板 → **Add power from Local Path**
4. 选择本项目根目录（包含 `POWER.md` 的目录）

### 方式二：从 GitHub 安装

在 Kiro Powers 面板中选择 **Add power from GitHub**，输入仓库地址即可。

## 前置条件

| 依赖 | 版本要求 | 用途 |
|------|---------|------|
| JDK | 8+ | 运行 Java 分析器 |
| Maven | 3.6+ | 构建分析器 |
| Git | 任意 | 克隆目标仓库 |

## 使用方式

Power 安装后，在 Kiro 对话中直接提供仓库地址，关键词（java、风险扫描、代码审查等）会自动触发 Power 激活：

```
帮我扫描 https://github.com/example/my-service.git

分析一下 git@gitlab.company.com:team/order-service.git 的develop分支

扫描本地项目 C:\projects\payment-service
```

AI 会自动执行：
1. 克隆仓库（如果是远程地址）
2. 运行 JavaParser 分析器提取代码结构
3. 按 36 条规则逐项进行 AI 深度分析
4. 生成 Markdown 风险报告

## 规则体系

共 6 大类 36 条规则，详见 `steering/rules-reference.md`：

| 类别 | 文件 | 规则数 | 典型规则 |
|------|------|--------|---------|
| 安全风险 | security.yaml | 7 | SQL注入、硬编码凭证、SSRF |
| 数据一致性 | data-consistency.yaml | 6 | 大事务、缓存一致性、幂等性 |
| 并发安全 | concurrency.yaml | 6 | 单例可变状态、死锁、线程池 |
| 稳定性 | stability.yaml | 6 | 异常吞没、无超时、级联故障 |
| 性能 | performance.yaml | 6 | N+1查询、大事务、全表查询 |
| 架构 | architecture.yaml | 5 | 上帝类、循环依赖、层级穿透 |

## 与传统静态分析工具的区别

| 维度 | SpotBugs/SonarQube | 本 Power |
|------|-------------------|---------|
| 分析方式 | 模式匹配 | 语义理解 + 调用链追踪 |
| 误报率 | 高（看到模式就报） | 低（理解上下文后判断） |
| 跨文件能力 | 有限 | 完整调用图 + Spring上下文解析 |
| 业务理解 | 无 | 判断代码的业务重要性 |
| 组合风险 | 不支持 | 识别单独无害但组合有风险的模式 |
| 输出质量 | 规则ID + 行号 | 风险描述 + 影响分析 + 具体修复建议 |

## 项目结构

```
java-risk-scan/
├── POWER.md                        # Power 元数据 + 安装引导
├── steering/
│   ├── scan-workflow.md            # 扫描执行步骤（5步流程）
│   └── rules-reference.md         # 36 条规则参考手册
├── analyzer/                       # Java 静态分析器
│   ├── pom.xml
│   └── src/main/java/com/riskscanner/
│       ├── Main.java
│       ├── extractor/
│       └── model/
├── rules/                          # 规则定义（YAML）
└── prompts/                        # 分析 Prompt 模板
```
