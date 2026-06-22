package com.company.boilerplate.infrastructure.relational.group.entity;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import lombok.Getter;
import lombok.Setter;

/** JPA entity for product-group assignments. */
@Getter
@Setter
@Entity
@Table(
        name = "product_product_group",
        uniqueConstraints = @UniqueConstraint(columnNames = {"product_id", "product_group_id"}))
public class ProductProductGroupJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int id;

    @Column(name = "product_id", nullable = false)
    private int productId;

    @Column(name = "product_group_id", nullable = false)
    private int productGroupId;

    @Column(name = "updater")
    private Integer updater;

    @Column(name = "creator")
    private Integer creator;

    @Column(name = "create_time")
    private LocalDateTime createTime;

    @Column(name = "update_time")
    private LocalDateTime updateTime;
}
