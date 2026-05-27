package com.riskscanner.model;

public class CatchBlockInfo {

    private String exceptionType;
    private int line;
    private boolean empty;
    private boolean hasRethrow;
    private boolean hasLogOnly;
    private String bodySnippet;

    public String getExceptionType() {
        return exceptionType;
    }

    public void setExceptionType(String exceptionType) {
        this.exceptionType = exceptionType;
    }

    public int getLine() {
        return line;
    }

    public void setLine(int line) {
        this.line = line;
    }

    public boolean isEmpty() {
        return empty;
    }

    public void setEmpty(boolean empty) {
        this.empty = empty;
    }

    public boolean isHasRethrow() {
        return hasRethrow;
    }

    public void setHasRethrow(boolean hasRethrow) {
        this.hasRethrow = hasRethrow;
    }

    public boolean isHasLogOnly() {
        return hasLogOnly;
    }

    public void setHasLogOnly(boolean hasLogOnly) {
        this.hasLogOnly = hasLogOnly;
    }

    public String getBodySnippet() {
        return bodySnippet;
    }

    public void setBodySnippet(String bodySnippet) {
        this.bodySnippet = bodySnippet;
    }
}
