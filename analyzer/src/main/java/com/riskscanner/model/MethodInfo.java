package com.riskscanner.model;

import java.util.ArrayList;
import java.util.List;

public class MethodInfo {

    private String name;
    private String signature;
    private List<String> annotations = new ArrayList<>();
    private List<String> modifiers = new ArrayList<>();
    private String returnType;
    private List<ParameterInfo> parameters = new ArrayList<>();
    private int[] lineRange; // [startLine, endLine]
    private List<MethodCallInfo> calls = new ArrayList<>();
    private List<CatchBlockInfo> catches = new ArrayList<>();
    private List<LockInfo> locks = new ArrayList<>();
    private List<LoopInfo> loops = new ArrayList<>();
    private String sourceCode;
    private int lineCount;

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getSignature() {
        return signature;
    }

    public void setSignature(String signature) {
        this.signature = signature;
    }

    public List<String> getAnnotations() {
        return annotations;
    }

    public void setAnnotations(List<String> annotations) {
        this.annotations = annotations;
    }

    public List<String> getModifiers() {
        return modifiers;
    }

    public void setModifiers(List<String> modifiers) {
        this.modifiers = modifiers;
    }

    public String getReturnType() {
        return returnType;
    }

    public void setReturnType(String returnType) {
        this.returnType = returnType;
    }

    public List<ParameterInfo> getParameters() {
        return parameters;
    }

    public void setParameters(List<ParameterInfo> parameters) {
        this.parameters = parameters;
    }

    public int[] getLineRange() {
        return lineRange;
    }

    public void setLineRange(int[] lineRange) {
        this.lineRange = lineRange;
    }

    public List<MethodCallInfo> getCalls() {
        return calls;
    }

    public void setCalls(List<MethodCallInfo> calls) {
        this.calls = calls;
    }

    public List<CatchBlockInfo> getCatches() {
        return catches;
    }

    public void setCatches(List<CatchBlockInfo> catches) {
        this.catches = catches;
    }

    public List<LockInfo> getLocks() {
        return locks;
    }

    public void setLocks(List<LockInfo> locks) {
        this.locks = locks;
    }

    public List<LoopInfo> getLoops() {
        return loops;
    }

    public void setLoops(List<LoopInfo> loops) {
        this.loops = loops;
    }

    public String getSourceCode() {
        return sourceCode;
    }

    public void setSourceCode(String sourceCode) {
        this.sourceCode = sourceCode;
    }

    public int getLineCount() {
        return lineCount;
    }

    public void setLineCount(int lineCount) {
        this.lineCount = lineCount;
    }
}
