package com.kuiliu.myBatisPlus.entity;


import java.io.Serializable;

/**
 * <p>
 * 
 * </p>
 *
 * @author Jeff
 * @since 2026-11-11
 */
public class Student implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;

    private String name;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    @Override
    public String toString() {
        return "Student{" +
            "id = " + id +
            ", name = " + name +
            "}";
    }
}
