package com.company.boilerplate.infrastructure.relational.unit.entity;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import lombok.Getter;
import lombok.Setter;

/** JPA entity for product units. */
@Getter
@Setter
@Entity
@Table(name = "product_unit")
public class ProductUnitJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int id;

    @Column(name = "com_id")
    private int comId;

    @Column(name = "name", length = 255)
    private String name;

    @Column(name = "description", length = 512)
    private String description;

    @Column(name = "eb_id")
    private Integer ebId;

    @Column(name = "active")
    private Boolean active;

    @Column(name = "create_time")
    private LocalDateTime createTime;

    @Column(name = "updater")
    private Integer updater;

    @Column(name = "update_time")
    private LocalDateTime updateTime;

    @Column(name = "creator")
    private Integer creator;
}
