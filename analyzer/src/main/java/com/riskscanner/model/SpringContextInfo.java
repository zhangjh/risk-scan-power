package com.riskscanner.model;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class SpringContextInfo {

    // Interface/AbstractClass -> 实现类列表
    private Map<String, List<String>> beans = new HashMap<>();
    // Bean名称 -> 完整限定类名
    private Map<String, String> beanNameMapping = new HashMap<>();
    // 带@Primary的实现类
    private Map<String, String> primaryBeans = new HashMap<>();
    // @Qualifier映射: "qualifierValue" -> 实现类
    private Map<String, String> qualifierMapping = new HashMap<>();

    public Map<String, List<String>> getBeans() {
        return beans;
    }

    public void setBeans(Map<String, List<String>> beans) {
        this.beans = beans;
    }

    public Map<String, String> getBeanNameMapping() {
        return beanNameMapping;
    }

    public void setBeanNameMapping(Map<String, String> beanNameMapping) {
        this.beanNameMapping = beanNameMapping;
    }

    public Map<String, String> getPrimaryBeans() {
        return primaryBeans;
    }

    public void setPrimaryBeans(Map<String, String> primaryBeans) {
        this.primaryBeans = primaryBeans;
    }

    public Map<String, String> getQualifierMapping() {
        return qualifierMapping;
    }

    public void setQualifierMapping(Map<String, String> qualifierMapping) {
        this.qualifierMapping = qualifierMapping;
    }
}
