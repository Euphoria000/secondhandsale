package com.campus.pojo;

public enum OrderStatus {
    COMPLETED(2, "已完成"),
    CANCELLED(3, "已取消或已退款"),
    IN_PROGRESS(5, "交易中");

    private final int value;
    private final String desc;

    OrderStatus(int value, String desc) {
        this.value = value;
        this.desc = desc;
    }

    public int getValue() {
        return value;
    }

    public String getDesc() {
        return desc;
    }
}
