# Architecture - Java Boilerplate

`docs/ADR/` is the source of truth. This file summarizes the current module shape after the product schema sync refactor.

## Overview

The codebase keeps the 4-layer rule:

`presentation -> application -> domain <- infrastructure`

- `presentation` contains REST, gRPC, and Kafka inbound adapters.
- `application` contains business flow and transaction boundaries.
- `domain` contains repository contracts and exception hierarchy.
- `infrastructure` contains JPA/Elasticsearch implementations.

## Product Module Shape

The current product capability set is intentionally narrowed to the schema that exists in `docs/DB_TABLE.md`.

- `catalog`
  - `ProductCatalogService`
  - `CreateProductCommand`, `UpdateProductCommand`
  - `ProductFilterQuery` for RDBMS list/filter
  - `ProductSearchQuery` for Elasticsearch full-text search
- `group`
  - `ProductGroupService`
  - `ProductGroupRepository`
  - `ProductProductGroupRepository`
- `unit`
  - `ProductUnitService`
  - `ProductUnitRepository`
  - `ProductProductUnitRepository`

Removed from current scope:

- `ProductRelationshipService`
- `ProductImportService`
- `ProductPricingService`

These are de-scoped business capabilities, not temporary stubs.

## Persistence Split

- `ProductRepository` is the RDBMS write/read-by-id and simple filter contract.
- `ProductSearchRepository` is the Elasticsearch read-only full-text contract.
- `ProductCatalogService` injects both and chooses the correct path per use case.

## Current Tables

- `product`
- `product_group`
- `product_product_group`
- `product_unit`
- `product_product_unit`

## Inbound Adapters

- REST
  - `ProductController`
  - `ProductGroupController`
  - `ProductUnitController`
- gRPC
  - `ProductGrpcService`
- Kafka
  - `ProductConsumer`

## Notes

- `active` replaces the previous lifecycle state model.
- Product-group assignment is handled through `product_product_group`, not through a `group_id` column on `product`.
- Product-unit replacement enforces exactly one primary unit in the application layer.
