package com.company.boilerplate.infrastructure.relational.catalog.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import lombok.Getter;
import lombok.Setter;

/** JPA entity for product. */
@Getter
@Setter
@Entity
@Table(name = "product")
public class ProductJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int id;

    @Column(name = "com_id")
    private int comId;

    @Column(name = "code", length = 50)
    private String code;

    @Column(name = "name", length = 500)
    private String name;

    @Column(name = "unit", length = 255)
    private String unit;

    @Column(name = "in_price", precision = 21, scale = 6)
    private BigDecimal inPrice;

    @Column(name = "out_price", precision = 21, scale = 6)
    private BigDecimal outPrice;

    @Column(name = "bar_code", length = 50)
    private String barCode;

    @Column(name = "bar_code_2", length = 50)
    private String barCode2;

    @Column(name = "vat_rate", precision = 21, scale = 6)
    private BigDecimal vatRate;

    @Column(name = "inventory_id")
    private Integer inventoryId;

    @Column(name = "inventory_count", precision = 21, scale = 6)
    private BigDecimal inventoryCount;

    @Column(name = "description", columnDefinition = "nvarchar(max)")
    private String description;

    @Column(name = "active")
    private Boolean active;

    @Column(name = "creator")
    private Integer creator;

    @Column(name = "updater")
    private Integer updater;

    @Column(name = "create_time")
    private LocalDateTime createTime;

    @Column(name = "update_time")
    private LocalDateTime updateTime;

    @Column(name = "image", length = 500)
    private String image;

    @Column(name = "inventory_tracking")
    private Boolean inventoryTracking;
}
