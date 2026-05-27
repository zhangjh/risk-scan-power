package com.riskscanner.model;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ProjectAnalysisResult {

    private ProjectInfo project;
    private Map<String, ClassInfo> classes = new HashMap<>();
    private Map<String, List<String>> callGraph = new HashMap<>();
    private SpringContextInfo springContext = new SpringContextInfo();

    public ProjectInfo getProject() {
        return project;
    }

    public void setProject(ProjectInfo project) {
        this.project = project;
    }

    public Map<String, ClassInfo> getClasses() {
        return classes;
    }

    public void setClasses(Map<String, ClassInfo> classes) {
        this.classes = classes;
    }

    public Map<String, List<String>> getCallGraph() {
        return callGraph;
    }

    public void setCallGraph(Map<String, List<String>> callGraph) {
        this.callGraph = callGraph;
    }

    public SpringContextInfo getSpringContext() {
        return springContext;
    }

    public void setSpringContext(SpringContextInfo springContext) {
        this.springContext = springContext;
    }
}
