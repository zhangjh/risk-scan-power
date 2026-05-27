package com.riskscanner.model;

import java.util.ArrayList;
import java.util.List;

public class ProjectInfo {

    private String name;
    private String basePath;
    private List<String> modules = new ArrayList<>();
    private List<DependencyInfo> dependencies = new ArrayList<>();
    private int totalJavaFiles;
    private int totalLines;

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getBasePath() {
        return basePath;
    }

    public void setBasePath(String basePath) {
        this.basePath = basePath;
    }

    public List<String> getModules() {
        return modules;
    }

    public void setModules(List<String> modules) {
        this.modules = modules;
    }

    public List<DependencyInfo> getDependencies() {
        return dependencies;
    }

    public void setDependencies(List<DependencyInfo> dependencies) {
        this.dependencies = dependencies;
    }

    public int getTotalJavaFiles() {
        return totalJavaFiles;
    }

    public void setTotalJavaFiles(int totalJavaFiles) {
        this.totalJavaFiles = totalJavaFiles;
    }

    public int getTotalLines() {
        return totalLines;
    }

    public void setTotalLines(int totalLines) {
        this.totalLines = totalLines;
    }
}
