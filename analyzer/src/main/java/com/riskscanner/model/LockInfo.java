package com.riskscanner.model;

public class LockInfo {

    private String lockType; // synchronized, ReentrantLock, ReadWriteLock
    private String lockObject; // 锁对象表达式
    private int line;
    private int[] blockRange; // synchronized块的行范围

    public String getLockType() {
        return lockType;
    }

    public void setLockType(String lockType) {
        this.lockType = lockType;
    }

    public String getLockObject() {
        return lockObject;
    }

    public void setLockObject(String lockObject) {
        this.lockObject = lockObject;
    }

    public int getLine() {
        return line;
    }

    public void setLine(int line) {
        this.line = line;
    }

    public int[] getBlockRange() {
        return blockRange;
    }

    public void setBlockRange(int[] blockRange) {
        this.blockRange = blockRange;
    }
}
