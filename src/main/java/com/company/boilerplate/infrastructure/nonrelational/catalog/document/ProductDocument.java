package com.company.boilerplate.infrastructure.nonrelational.catalog.document;

import java.math.BigDecimal;

import com.fasterxml.jackson.annotation.JsonProperty;

import lombok.Getter;
import lombok.Setter;

/** Elasticsearch document for product search index. */
@Getter
@Setter
public class ProductDocument {

    private String id;

    @JsonProperty("com_id")
    private int comId;

    private String code;

    private String name;

    private String unit;

    @JsonProperty("in_price")
    private BigDecimal inPrice;

    @JsonProperty("out_price")
    private BigDecimal outPrice;

    @JsonProperty("bar_code")
    private String barCode;

    @JsonProperty("bar_code_2")
    private String barCode2;

    private Boolean active;
}
