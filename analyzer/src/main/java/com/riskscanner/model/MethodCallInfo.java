package com.riskscanner.model;

public class MethodCallInfo {

    private String target; // 完整限定名: com.example.OrderDao.insert
    private String methodName;
    private String scopeExpression; // 调用对象表达式: orderDao, this, ClassName
    private int line;
    private boolean inLoop;
    private boolean inTryCatch;

    public String getTarget() {
        return target;
    }

    public void setTarget(String target) {
        this.target = target;
    }

    public String getMethodName() {
        return methodName;
    }

    public void setMethodName(String methodName) {
        this.methodName = methodName;
    }

    public String getScopeExpression() {
        return scopeExpression;
    }

    public void setScopeExpression(String scopeExpression) {
        this.scopeExpression = scopeExpression;
    }

    public int getLine() {
        return line;
    }

    public void setLine(int line) {
        this.line = line;
    }

    public boolean isInLoop() {
        return inLoop;
    }

    public void setInLoop(boolean inLoop) {
        this.inLoop = inLoop;
    }

    public boolean isInTryCatch() {
        return inTryCatch;
    }

    public void setInTryCatch(boolean inTryCatch) {
        this.inTryCatch = inTryCatch;
    }
}
