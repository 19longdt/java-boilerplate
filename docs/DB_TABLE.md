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
    inventory_tracking        bit,
    code2                     nvarchar(100),
    unit_id                   int,
    feature                   int,
    eb_id                     int,
    minimum_stock             decimal(21, 6),
    normalized_name           nvarchar(512),
    is_topping                bit,
    discount_vat_rate         int,
    out_price_tax             decimal(21, 6),
    platform                  nvarchar(max),
    type                      int,
    extra                     nvarchar(max),
    status                    int,
    has_batch                 int,
    id_medicine               varchar(100),
    registration_number       nvarchar(100),
    active_ingredient         nvarchar(512),
    excise_tax_rate           int,
    is_medicine               bit
        constraint DF_product_is_medicine_bit default 0,
    treatment_info            nvarchar(max),
    is_imei_serial_management bit
        constraint df_product_is_imei_serial_management default 0 not null,
    career_tax                nvarchar(max),
    scale_product             bit,
    is_warranty               bit default 0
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
    parent_id       bigint,
    level           int default 1,
    path            varchar(1024)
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

domain prouct_unit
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
    creator              int,
    updater              int,
    create_time          datetime,
    update_time          datetime,
    on_hand              decimal(21, 6),
    unit_normalized_name nvarchar(512),
    bar_code             varchar(50),
    other_prices         ntext,
    product_name         nvarchar(512),
    parent_id            int,
    min_quantity         decimal(21, 6),
    ext_sale_price       nvarchar(max),
    normalized_name      varchar(800)
)
go
```