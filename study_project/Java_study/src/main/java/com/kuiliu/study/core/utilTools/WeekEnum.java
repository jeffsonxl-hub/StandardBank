package com.kuiliu.study.core.utilTools;

public enum WeekEnum {
    MONDAY(1, "Monday"), //actually creates a new object of WeekEnum
    TUESDAY(2, "Tuesday"),
    WEDNESDAY(3, "Wednesday"),
    THURSDAY(4, "Thursday"),
    FRIDAY(5, "Friday"),
    SATURDAY(6, "Saturday"),
    SUNDAY(7, "Sunday");


    private Integer code;
    private String value;

    WeekEnum(Integer code, String value) {
        this.code = code;
        this.value = value;
    }

    @Override
    public String toString() {
        return "WeekEnum{ Code: " + code + ", Value: " + value + " }";
    }
    public Integer getCode() {
        return code;
    }
    public String getValue() {
        return value;
    }
}