-- DEV ONLY. Вымышленные заведения и аккаунты для демо. Никогда не запускать в prod.
-- Идемпотентно: повторный запуск ничего не дублирует.
-- Пароль всех демо-аккаунтов: demo12345
BEGIN;

INSERT INTO users (id, email, password_hash, full_name, role, created_at) VALUES
  ('d0000000-0000-4000-8000-000000000001', 'owner@demo.kg', '$2a$10$2i9LglwyeUt82L7EYDFwleg5aWrWIwxu8TOGRPJhEj7.3q8C40kv.', 'Демо Владелец', 'BUSINESS_OWNER', now()),
  ('d0000000-0000-4000-8000-000000000002', 'staff@demo.kg', '$2a$10$2i9LglwyeUt82L7EYDFwleg5aWrWIwxu8TOGRPJhEj7.3q8C40kv.', 'Демо Кассир', 'STAFF', now()),
  ('d0000000-0000-4000-8000-000000000003', 'buyer@demo.kg', '$2a$10$2i9LglwyeUt82L7EYDFwleg5aWrWIwxu8TOGRPJhEj7.3q8C40kv.', 'Демо Покупатель', 'CUSTOMER', now())
ON CONFLICT DO NOTHING;

INSERT INTO organizations (id, name, created_at) VALUES
  ('d1000000-0000-4000-8000-000000000001', 'Демо Пекарня «Таң»', now()),
  ('d1000000-0000-4000-8000-000000000002', 'Демо Кофейня «Бук»', now())
ON CONFLICT DO NOTHING;

INSERT INTO memberships (id, user_id, organization_id, role, created_at) VALUES
  ('d2000000-0000-4000-8000-000000000001', 'd0000000-0000-4000-8000-000000000001', 'd1000000-0000-4000-8000-000000000001', 'BUSINESS_OWNER', now()),
  ('d2000000-0000-4000-8000-000000000002', 'd0000000-0000-4000-8000-000000000001', 'd1000000-0000-4000-8000-000000000002', 'BUSINESS_OWNER', now()),
  ('d2000000-0000-4000-8000-000000000003', 'd0000000-0000-4000-8000-000000000002', 'd1000000-0000-4000-8000-000000000001', 'STAFF', now())
ON CONFLICT DO NOTHING;

INSERT INTO locations (id, organization_id, name, address, latitude, longitude, timezone, created_at) VALUES
  ('d3000000-0000-4000-8000-000000000001', 'd1000000-0000-4000-8000-000000000001', 'Центр', 'демо-адрес, Бишкек', 42.8746, 74.5698, 'Asia/Bishkek', now()),
  ('d3000000-0000-4000-8000-000000000002', 'd1000000-0000-4000-8000-000000000001', 'Восток', 'демо-адрес, Бишкек', 42.8520, 74.6650, 'Asia/Bishkek', now()),
  ('d3000000-0000-4000-8000-000000000003', 'd1000000-0000-4000-8000-000000000002', 'Филармония', 'демо-адрес, Бишкек', 42.8770, 74.5900, 'Asia/Bishkek', now())
ON CONFLICT DO NOTHING;

INSERT INTO products (id, organization_id, name, sku, category, allergens, base_price_minor, floor_price_minor, cost_price_minor, created_at) VALUES
  ('d4000000-0000-4000-8000-000000000001', 'd1000000-0000-4000-8000-000000000001', 'Круассан', 'TAN-CR', 'bakery', 'gluten,milk,egg', 12000, 6000, 4000, now()),
  ('d4000000-0000-4000-8000-000000000002', 'd1000000-0000-4000-8000-000000000001', 'Самса с говядиной', 'TAN-SM', 'bakery', 'gluten', 9000, 5000, 3500, now()),
  ('d4000000-0000-4000-8000-000000000003', 'd1000000-0000-4000-8000-000000000002', 'Чизкейк', 'BUK-CC', 'bakery', 'gluten,milk,egg', 25000, 12000, 9000, now())
ON CONFLICT DO NOTHING;

-- Партии со сроком до конца текущего дня по Бишкеку
INSERT INTO inventory_batches (id, location_id, product_id, quantity_received, quantity_on_hand, unit_cost_minor, sell_by, received_at)
SELECT v.id::uuid, v.loc::uuid, v.prod::uuid, v.qty, v.qty, v.cost,
       (date_trunc('day', now() AT TIME ZONE 'Asia/Bishkek') + interval '23 hours') AT TIME ZONE 'Asia/Bishkek', now()
FROM (VALUES
  ('d5000000-0000-4000-8000-000000000001', 'd3000000-0000-4000-8000-000000000001', 'd4000000-0000-4000-8000-000000000001', 12, 4000),
  ('d5000000-0000-4000-8000-000000000002', 'd3000000-0000-4000-8000-000000000001', 'd4000000-0000-4000-8000-000000000002', 20, 3500),
  ('d5000000-0000-4000-8000-000000000003', 'd3000000-0000-4000-8000-000000000003', 'd4000000-0000-4000-8000-000000000003', 6, 9000)
) AS v(id, loc, prod, qty, cost)
ON CONFLICT DO NOTHING;

COMMIT;
