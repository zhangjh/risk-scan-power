package com.riskscanner.extractor;

import com.riskscanner.model.ClassInfo;
import com.riskscanner.model.SpringContextInfo;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 解析Spring上下文，建立接口→实现类的映射关系。
 * 处理@Primary、@Qualifier等限定符，精确解析依赖注入目标。
 */
public class SpringContextResolver {

    private static final Set<String> SPRING_BEAN_ANNOTATIONS = new HashSet<>(Arrays.asList(
            "@Service", "@Component", "@Repository", "@Controller",
            "@RestController", "@Configuration"
    ));

    public SpringContextInfo resolve(Map<String, ClassInfo> classMap) {
        SpringContextInfo context = new SpringContextInfo();

        // 收集所有Spring Bean
        Map<String, ClassInfo> springBeans = classMap.entrySet().stream()
                .filter(e -> isSpringBean(e.getValue()))
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));

        System.out.println("[Analyzer] Found " + springBeans.size() + " Spring beans");

        // 建立接口/父类 → 实现类列表的映射
        Map<String, List<String>> interfaceToImpls = new HashMap<>();

        for (Map.Entry<String, ClassInfo> entry : springBeans.entrySet()) {
            String implClass = entry.getKey();
            ClassInfo classInfo = entry.getValue();

            // 处理实现的接口
            for (String iface : classInfo.getInterfaces()) {
                String fullIfaceName = resolveFullName(iface, classInfo.getPackageName(), classMap);
                interfaceToImpls.computeIfAbsent(fullIfaceName, k -> new ArrayList<>()).add(implClass);
            }

            // 处理继承的父类
            if (classInfo.getSuperClass() != null) {
                String fullSuperName = resolveFullName(classInfo.getSuperClass(), classInfo.getPackageName(), classMap);
                interfaceToImpls.computeIfAbsent(fullSuperName, k -> new ArrayList<>()).add(implClass);
            }

            // Bean名称映射（类名首字母小写）
            String simpleName = implClass.substring(implClass.lastIndexOf('.') + 1);
            String beanName = Character.toLowerCase(simpleName.charAt(0)) + simpleName.substring(1);
            context.getBeanNameMapping().put(beanName, implClass);

            // 检查@Primary
            if (classInfo.getAnnotations().contains("@Primary")) {
                for (String iface : classInfo.getInterfaces()) {
                    String fullIfaceName = resolveFullName(iface, classInfo.getPackageName(), classMap);
                    context.getPrimaryBeans().put(fullIfaceName, implClass);
                }
            }

            // 检查@Qualifier (在类级别)
            classInfo.getAnnotations().stream()
                    .filter(a -> a.startsWith("@Qualifier"))
                    .findFirst()
                    .ifPresent(qualifier -> {
                        String value = extractAnnotationValue(qualifier);
                        if (value != null) {
                            context.getQualifierMapping().put(value, implClass);
                        }
                    });
        }

        context.setBeans(interfaceToImpls);
        return context;
    }

    /**
     * 根据接口类型和Spring上下文，解析实际注入的实现类
     */
    public String resolveInjectionTarget(String interfaceType, String qualifierValue,
                                          SpringContextInfo context) {
        // 有@Qualifier指定的，精确匹配
        if (qualifierValue != null && context.getQualifierMapping().containsKey(qualifierValue)) {
            return context.getQualifierMapping().get(qualifierValue);
        }

        // 有@Primary的，优先
        if (context.getPrimaryBeans().containsKey(interfaceType)) {
            return context.getPrimaryBeans().get(interfaceType);
        }

        // 只有一个实现类的，直接绑定
        List<String> impls = context.getBeans().get(interfaceType);
        if (impls != null && impls.size() == 1) {
            return impls.get(0);
        }

        // 多实现无限定符，返回null表示不确定
        return null;
    }

    private boolean isSpringBean(ClassInfo classInfo) {
        return classInfo.getAnnotations().stream()
                .anyMatch(SPRING_BEAN_ANNOTATIONS::contains);
    }

    private String resolveFullName(String simpleName, String currentPackage, Map<String, ClassInfo> classMap) {
        // 先尝试同包下查找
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

        return simpleName;
    }

    private String extractAnnotationValue(String annotation) {
        int start = annotation.indexOf('(');
        int end = annotation.lastIndexOf(')');
        if (start >= 0 && end > start) {
            String value = annotation.substring(start + 1, end);
            return value.replace("\"", "").replace("value=", "").trim();
        }
        return null;
    }
}
