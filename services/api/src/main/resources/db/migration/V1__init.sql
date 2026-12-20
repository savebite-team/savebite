-- SaveBite: базовая схема P0.
-- Деньги: bigint в тыйынах (minor units KGS). Время: timestamptz (UTC).
CREATE EXTENSION IF NOT EXISTS postgis;

CREATE TABLE users (
    id              uuid PRIMARY KEY,
    email           varchar(255) NOT NULL,
    password_hash   varchar(100) NOT NULL,
    full_name       varchar(120) NOT NULL,
    role            varchar(32)  NOT NULL CHECK (role IN ('CUSTOMER','BUSINESS_OWNER','BUSINESS_MANAGER','STAFF','PLATFORM_ADMIN')),
    created_at      timestamptz  NOT NULL
);
CREATE UNIQUE INDEX ux_users_email ON users (lower(email));

CREATE TABLE organizations (
    id          uuid PRIMARY KEY,
    name        varchar(120) NOT NULL,
    created_at  timestamptz  NOT NULL
);

CREATE TABLE memberships (
    id               uuid PRIMARY KEY,
    user_id          uuid NOT NULL REFERENCES users(id),
    organization_id  uuid NOT NULL REFERENCES organizations(id),
    role             varchar(32) NOT NULL CHECK (role IN ('BUSINESS_OWNER','BUSINESS_MANAGER','STAFF')),
    created_at       timestamptz NOT NULL,
    UNIQUE (user_id, organization_id)
);

CREATE TABLE locations (
    id               uuid PRIMARY KEY,
    organization_id  uuid NOT NULL REFERENCES organizations(id),
    name             varchar(120) NOT NULL,
    address          varchar(255) NOT NULL,
    latitude         double precision NOT NULL CHECK (latitude BETWEEN -90 AND 90),
    longitude        double precision NOT NULL CHECK (longitude BETWEEN -180 AND 180),
    timezone         varchar(64) NOT NULL DEFAULT 'Asia/Bishkek',
    geo              geography(Point, 4326) GENERATED ALWAYS AS (ST_SetSRID(ST_MakePoint(longitude, latitude), 4326)::geography) STORED,
    created_at       timestamptz NOT NULL
);
CREATE INDEX ix_locations_org ON locations (organization_id);
CREATE INDEX ix_locations_geo ON locations USING gist (geo);

CREATE TABLE products (
    id                 uuid PRIMARY KEY,
    organization_id    uuid NOT NULL REFERENCES organizations(id),
    name               varchar(120) NOT NULL,
    sku                varchar(64)  NOT NULL,
    category           varchar(64),
    composition        varchar(1000),
    allergens          varchar(500) NOT NULL DEFAULT '',
    base_price_minor   bigint NOT NULL CHECK (base_price_minor > 0),
    floor_price_minor  bigint NOT NULL CHECK (floor_price_minor >= 0),
    cost_price_minor   bigint NOT NULL CHECK (cost_price_minor >= 0),
    archived           boolean NOT NULL DEFAULT false,
    created_at         timestamptz NOT NULL,
    CHECK (floor_price_minor <= base_price_minor),
    UNIQUE (organization_id, sku)
);

CREATE TABLE inventory_batches (
    id                 uuid PRIMARY KEY,
    location_id        uuid NOT NULL REFERENCES locations(id),
    product_id         uuid NOT NULL REFERENCES products(id),
    quantity_received  integer NOT NULL CHECK (quantity_received > 0),
    quantity_on_hand   integer NOT NULL CHECK (quantity_on_hand >= 0),
    unit_cost_minor    bigint  NOT NULL CHECK (unit_cost_minor >= 0),
    sell_by            timestamptz NOT NULL,
    received_at        timestamptz NOT NULL,
    CHECK (quantity_on_hand <= quantity_received)
);
-- FEFO: ищем партии по (филиал, товар) в порядке срока реализации
CREATE INDEX ix_batches_fefo ON inventory_batches (location_id, product_id, sell_by) WHERE quantity_on_hand > 0;

-- Неизменяемая история движений. Исправления — только компенсирующими записями.
CREATE TABLE stock_movements (
    id            uuid PRIMARY KEY,
    batch_id      uuid NOT NULL REFERENCES inventory_batches(id),
    type          varchar(32) NOT NULL CHECK (type IN ('RECEIPT','SALE','PICKUP','WASTE','ADJUSTMENT','COMPENSATION')),
    quantity      integer NOT NULL CHECK (quantity <> 0),
    reference_id  uuid,
    actor_id      uuid REFERENCES users(id),
    created_at    timestamptz NOT NULL
);
CREATE INDEX ix_movements_batch ON stock_movements (batch_id);
-- Одна выдача заказа не может списать одну и ту же партию дважды
CREATE UNIQUE INDEX ux_movements_pickup ON stock_movements (reference_id, batch_id) WHERE type = 'PICKUP';

CREATE TABLE offers (
    id                 uuid PRIMARY KEY,
    location_id        uuid NOT NULL REFERENCES locations(id),
    product_id         uuid NOT NULL REFERENCES products(id),
    type               varchar(32) NOT NULL CHECK (type IN ('DISCOUNTED_PRODUCT','RESCUE_BOX')),
    status             varchar(32) NOT NULL CHECK (status IN ('DRAFT','SCHEDULED','ACTIVE','PAUSED','SOLD_OUT','EXPIRED','CANCELLED')),
    base_price_minor   bigint NOT NULL CHECK (base_price_minor > 0),
    price_minor        bigint NOT NULL CHECK (price_minor > 0),
    quantity_total     integer NOT NULL CHECK (quantity_total > 0),
    quantity_reserved  integer NOT NULL DEFAULT 0 CHECK (quantity_reserved >= 0),
    quantity_sold      integer NOT NULL DEFAULT 0 CHECK (quantity_sold >= 0),
    pickup_start       timestamptz NOT NULL,
    pickup_end         timestamptz NOT NULL,
    created_by         uuid NOT NULL REFERENCES users(id),
    created_at         timestamptz NOT NULL,
    version            bigint NOT NULL DEFAULT 0,
    CHECK (quantity_reserved + quantity_sold <= quantity_total),
    CHECK (price_minor <= base_price_minor),
    CHECK (pickup_end > pickup_start)
);
CREATE INDEX ix_offers_location_status ON offers (location_id, status);

CREATE TABLE orders (
    id                 uuid PRIMARY KEY,
    customer_id        uuid NOT NULL REFERENCES users(id),
    offer_id           uuid NOT NULL REFERENCES offers(id),
    location_id        uuid NOT NULL REFERENCES locations(id),
    status             varchar(32) NOT NULL CHECK (status IN ('RESERVED','CONFIRMED','READY','PICKED_UP','CANCELLED','EXPIRED','NO_SHOW')),
    quantity           integer NOT NULL CHECK (quantity > 0),
    unit_price_minor   bigint NOT NULL CHECK (unit_price_minor > 0),
    payment_method     varchar(32) NOT NULL DEFAULT 'PAY_AT_PICKUP',
    pickup_code_hash   varchar(64) NOT NULL,
    created_at         timestamptz NOT NULL,
    expires_at         timestamptz NOT NULL,
    picked_up_at       timestamptz,
    picked_up_by       uuid REFERENCES users(id),
    version            bigint NOT NULL DEFAULT 0
);
CREATE INDEX ix_orders_customer ON orders (customer_id, created_at DESC);
CREATE INDEX ix_orders_location_status ON orders (location_id, status);
CREATE INDEX ix_orders_expiry ON orders (expires_at) WHERE status IN ('RESERVED','CONFIRMED','READY');
CREATE UNIQUE INDEX ux_orders_pickup_code ON orders (location_id, pickup_code_hash);

CREATE TABLE idempotency_keys (
    user_id       uuid NOT NULL REFERENCES users(id),
    key           varchar(100) NOT NULL,
    request_hash  varchar(64)  NOT NULL,
    order_id      uuid NOT NULL REFERENCES orders(id),
    created_at    timestamptz NOT NULL,
    PRIMARY KEY (user_id, key)
);

-- Продажа создаётся только при фактической выдаче. Одна выдача = одна продажа.
CREATE TABLE sales (
    id                uuid PRIMARY KEY,
    organization_id   uuid NOT NULL REFERENCES organizations(id),
    location_id       uuid NOT NULL REFERENCES locations(id),
    product_id        uuid NOT NULL REFERENCES products(id),
    order_id          uuid UNIQUE REFERENCES orders(id),
    source            varchar(32) NOT NULL CHECK (source IN ('MARKETPLACE','POS','MANUAL')),
    quantity          integer NOT NULL CHECK (quantity > 0),
    revenue_minor     bigint NOT NULL CHECK (revenue_minor >= 0),
    cost_minor        bigint NOT NULL CHECK (cost_minor >= 0),
    sold_at           timestamptz NOT NULL
);
CREATE INDEX ix_sales_org_time ON sales (organization_id, sold_at);

CREATE TABLE outbox_events (
    id             uuid PRIMARY KEY,
    aggregate_type varchar(64) NOT NULL,
    aggregate_id   uuid NOT NULL,
    event_type     varchar(64) NOT NULL,
    payload        jsonb NOT NULL,
    created_at     timestamptz NOT NULL,
    published_at   timestamptz,
    attempts       integer NOT NULL DEFAULT 0
);
CREATE INDEX ix_outbox_unpublished ON outbox_events (created_at) WHERE published_at IS NULL;

CREATE TABLE audit_log (
    id               uuid PRIMARY KEY,
    actor_id         uuid REFERENCES users(id),
    organization_id  uuid REFERENCES organizations(id),
    action           varchar(64) NOT NULL,
    target_type      varchar(64) NOT NULL,
    target_id        uuid,
    created_at       timestamptz NOT NULL
);
