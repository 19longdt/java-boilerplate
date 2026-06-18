domain product

```
create table product
(
    id                        int identity
        primary key,
    com_id                    int,
    code                      nvarchar(50),
    name                      nvarchar(500),
    unit                      nvarchar(255),
    in_price                  decimal(21, 6),
    out_price                 decimal(21, 6),
    bar_code                  varchar(50),
    bar_code_2                varchar(50),
    vat_rate                  decimal(21, 6),
    inventory_id              int,
    inventory_count           decimal(21, 6),
    description               nvarchar(max),
    active                    bit,
    creator                   int,
    updater                   int,
    create_time               datetime,
    update_time               datetime,
    image                     nvarchar(500),
    inventory_tracking        bit
)
```

domain product_group

```
create table product_group
(
    id              int identity
        primary key,
    com_id          int,
    name            nvarchar(512),
    code            nvarchar(512),
    description     nvarchar(512),
    creator         int,
    updater         int,
    create_time     datetime,
    update_time     datetime,
    normalized_name nvarchar(512),
    parent_id       bigint
)
go
```

domain product_product_group

```
create table product_product_group
(
    id               int identity
        primary key,
    product_id       int not null
        constraint product_product_group_product_id_fk
            references product,
    product_group_id int not null
        constraint product_product_group_product_group_id_fk_2
            references product_group,
    updater          int,
    creator          int,
    create_time      datetime,
    update_time      datetime
)
go
```

domain product_unit

```
create table product_unit
(
    id          int identity
        constraint product_unit_pk
            primary key,
    com_id      int,
    name        nvarchar(255),
    description nvarchar(512),
    eb_id       int,
    active      bit,
    create_time datetime,
    updater     int,
    update_time datetime,
    creator     int
)
go
```

domain product_product_unit

```
create table product_product_unit
(
    id                   int identity
        constraint product_product_unit_pk
            primary key,
    com_id               int,
    product_id           int,
    product_unit_id      int,
    unit_name            nvarchar(255),
    is_primary           bit,
    convert_rate         decimal(21, 6),
    formula              bit,
    purchase_price       decimal(21, 6),
    sale_price           decimal(21, 6),
    direct_sale          bit,
    description          nvarchar(100),
    on_hand              decimal(21, 6),
    unit_normalized_name nvarchar(512),
    bar_code             varchar(50),
    product_name         nvarchar(512),
    normalized_name      varchar(800),
        creator              int,
    updater              int,
    create_time          datetime,
    update_time          datetime
)
go
```
