package com.riskscanner.model;

import java.util.ArrayList;
import java.util.List;

public class LoopInfo {

    private String loopType; // for, while, forEach, stream
    private int line;
    private String iterableExpression; // 遍历的集合表达式
    private List<MethodCallInfo> callsInLoop = new ArrayList<>();

    public String getLoopType() {
        return loopType;
    }

    public void setLoopType(String loopType) {
        this.loopType = loopType;
    }

    public int getLine() {
        return line;
    }

    public void setLine(int line) {
        this.line = line;
    }

    public String getIterableExpression() {
        return iterableExpression;
    }

    public void setIterableExpression(String iterableExpression) {
        this.iterableExpression = iterableExpression;
    }

    public List<MethodCallInfo> getCallsInLoop() {
        return callsInLoop;
    }

    public void setCallsInLoop(List<MethodCallInfo> callsInLoop) {
        this.callsInLoop = callsInLoop;
    }
}
