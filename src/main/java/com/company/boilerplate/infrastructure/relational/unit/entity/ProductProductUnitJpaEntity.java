package com.company.boilerplate.infrastructure.relational.unit.entity;

import java.math.BigDecimal;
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

/** JPA entity for product-unit links. */
@Getter
@Setter
@Entity
@Table(
        name = "product_product_unit",
        uniqueConstraints = @UniqueConstraint(columnNames = {"product_id", "product_unit_id"}))
public class ProductProductUnitJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int id;

    @Column(name = "com_id")
    private int comId;

    @Column(name = "product_id")
    private int productId;

    @Column(name = "product_unit_id")
    private int productUnitId;

    @Column(name = "unit_name", length = 255)
    private String unitName;

    @Column(name = "is_primary")
    private Boolean isPrimary;

    @Column(name = "convert_rate", precision = 21, scale = 6)
    private BigDecimal convertRate;

    @Column(name = "formula")
    private Boolean formula;

    @Column(name = "purchase_price", precision = 21, scale = 6)
    private BigDecimal purchasePrice;

    @Column(name = "sale_price", precision = 21, scale = 6)
    private BigDecimal salePrice;

    @Column(name = "direct_sale")
    private Boolean directSale;

    @Column(name = "description", length = 100)
    private String description;

    @Column(name = "on_hand", precision = 21, scale = 6)
    private BigDecimal onHand;

    @Column(name = "unit_normalized_name", length = 512)
    private String unitNormalizedName;

    @Column(name = "bar_code", length = 50)
    private String barCode;

    @Column(name = "product_name", length = 512)
    private String productName;

    @Column(name = "normalized_name", length = 800)
    private String normalizedName;

    @Column(name = "creator")
    private Integer creator;

    @Column(name = "updater")
    private Integer updater;

    @Column(name = "create_time")
    private LocalDateTime createTime;

    @Column(name = "update_time")
    private LocalDateTime updateTime;
}
