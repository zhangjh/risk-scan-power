package com.riskscanner.extractor;

import com.riskscanner.model.*;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 构建精确的调用图。
 * 利用Spring上下文信息将接口调用解析为具体实现类的方法。
 */
public class CallGraphBuilder {

    private final Map<String, ClassInfo> classMap;
    private final SpringContextInfo springContext;
    private final SpringContextResolver resolver = new SpringContextResolver();

    public CallGraphBuilder(Map<String, ClassInfo> classMap, SpringContextInfo springContext) {
        this.classMap = classMap;
        this.springContext = springContext;
    }

    public Map<String, List<String>> build() {
        Map<String, List<String>> callGraph = new HashMap<>();

        for (Map.Entry<String, ClassInfo> classEntry : classMap.entrySet()) {
            String className = classEntry.getKey();
            ClassInfo classInfo = classEntry.getValue();

            for (Map.Entry<String, MethodInfo> methodEntry : classInfo.getMethods().entrySet()) {
                String methodName = methodEntry.getKey();
                MethodInfo methodInfo = methodEntry.getValue();

                String callerKey = className + "." + methodName;
                List<String> callees = new ArrayList<>();

                for (MethodCallInfo call : methodInfo.getCalls()) {
                    String resolvedTarget = resolveTarget(call, classInfo);
                    if (resolvedTarget != null) {
                        callees.add(resolvedTarget);
                    }
                }

                if (!callees.isEmpty()) {
                    callGraph.put(callerKey, callees.stream().distinct().collect(Collectors.toList()));
                }
            }
        }

        return callGraph;
    }

    private String resolveTarget(MethodCallInfo call, ClassInfo callerClass) {
        String target = call.getTarget();
        if (target == null) return null;

        // 如果已经是完整限定名且在classMap中存在，直接使用
        String targetClass = extractClassName(target);
        if (classMap.containsKey(targetClass)) {
            return target;
        }

        // 尝试通过字段类型解析
        String scopeExpr = call.getScopeExpression();
        if (scopeExpr != null) {
            // 查找调用者类中对应的字段
            Optional<FieldInfo> field = callerClass.getFields().stream()
                    .filter(f -> f.getName().equals(scopeExpr))
                    .findFirst();

            if (field.isPresent()) {
                String fieldType = field.get().getType();
                // 尝试解析为Spring Bean的实现类
                String resolvedImpl = resolveSpringBean(fieldType, field.get(), callerClass);
                if (resolvedImpl != null) {
                    return resolvedImpl + "." + call.getMethodName();
                }

                // 尝试在classMap中查找字段类型
                String fullFieldType = resolveFullClassName(fieldType, callerClass.getPackageName());
                if (fullFieldType != null) {
                    return fullFieldType + "." + call.getMethodName();
                }
            }
        }

        return target;
    }

    private String resolveSpringBean(String fieldType, FieldInfo field, ClassInfo callerClass) {
        // 检查字段是否有@Qualifier
        String qualifier = field.getAnnotations().stream()
                .filter(a -> a.startsWith("@Qualifier"))
                .findFirst()
                .map(this::extractQualifierValue)
                .orElse(null);

        String fullTypeName = resolveFullClassName(fieldType, callerClass.getPackageName());
        if (fullTypeName == null) {
            fullTypeName = fieldType;
        }

        return resolver.resolveInjectionTarget(fullTypeName, qualifier, springContext);
    }

    private String resolveFullClassName(String simpleName, String currentPackage) {
        // 同包查找
        String samePackage = currentPackage + "." + simpleName;
        if (classMap.containsKey(samePackage)) {
            return samePackage;
        }

        // 全局查找
        for (String qualifiedName : classMap.keySet()) {
            if (qualifiedName.endsWith("." + simpleName)) {
                return qualifiedName;
            }
        }

        return null;
    }

    private String extractClassName(String qualifiedMethodName) {
        int lastDot = qualifiedMethodName.lastIndexOf('.');
        return lastDot > 0 ? qualifiedMethodName.substring(0, lastDot) : qualifiedMethodName;
    }

    private String extractQualifierValue(String annotation) {
        int start = annotation.indexOf('(');
        int end = annotation.lastIndexOf(')');
        if (start >= 0 && end > start) {
            return annotation.substring(start + 1, end).replace("\"", "").trim();
        }
        return null;
    }
}
