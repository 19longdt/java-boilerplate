package com.company.boilerplate.infrastructure.relational.group.entity;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import lombok.Getter;
import lombok.Setter;

/** JPA entity for product groups. */
@Getter
@Setter
@Entity
@Table(name = "product_group")
public class ProductGroupJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int id;

    @Column(name = "com_id")
    private int comId;

    @Column(name = "name", length = 512)
    private String name;

    @Column(name = "code", length = 512)
    private String code;

    @Column(name = "description", length = 512)
    private String description;

    @Column(name = "creator")
    private Integer creator;

    @Column(name = "updater")
    private Integer updater;

    @Column(name = "create_time")
    private LocalDateTime createTime;

    @Column(name = "update_time")
    private LocalDateTime updateTime;

    @Column(name = "normalized_name", length = 512)
    private String normalizedName;

    @Column(name = "parent_id")
    private Long parentId;
}
