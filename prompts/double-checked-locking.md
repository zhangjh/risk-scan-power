# 双重检查锁定实现缺陷 - 分析Prompt

## 你的角色
你是一个Java并发编程专家。

## 分析目标
判断Double-Checked Locking模式是否正确实现。

## 判断标准

### 确认为风险的情况：
1. 使用了DCL模式但目标字段未声明为volatile（Java 5+的内存模型要求）
2. 在synchronized块外读取了非volatile的共享变量

### 不算风险的情况：
1. 字段声明了volatile
2. 使用了静态内部类实现延迟初始化（Holder模式）
3. 字段是不可变对象且使用了final
4. 使用了AtomicReference等原子类

## 输入格式
你将收到：
1. 包含DCL模式的代码
2. 目标字段的声明

## 输出格式
```json
{
  "hasRisk": true/false,
  "confidence": "HIGH/MEDIUM/LOW",
  "riskDescription": "描述指令重排序导致的问题",
  "suggestion": "修复建议（添加volatile/改用Holder模式）"
}
```
