-- Local and dev seed accounts for all platform roles (never executed in prod).
-- Fixed OTP mapping configured in application-local.yaml / application-dev.yaml:
--   9999999999 -> ADMIN              (OTP: 999999)
--   9999999998 -> WAREHOUSE_MANAGER  (OTP: 888888)
--   9999999997 -> WAREHOUSE_STAFF    (OTP: 777777)
--   9999999996 -> STORE_MANAGER      (OTP: 666666)
--   9999999995 -> STORE_STAFF        (OTP: 555555)
--   9999999994 -> SELLER             (OTP: 444444)
--   9999999993 -> DELIVERY_PARTNER   (OTP: 333333)
--   9999999992 -> CUSTOMER           (OTP: 222222)

INSERT INTO identity.account (
    id,
    email,
    phone_number,
    password_hash,
    status,
    email_verified,
    phone_verified,
    last_login_at,
    registration_completed_at
)
VALUES
    ('00000000-0000-0000-0000-000000000009', 'admin@minutemart.local',             '9999999999', NULL, 'ACTIVE', TRUE, TRUE, NULL, NOW()),
    ('00000000-0000-0000-0000-000000000008', 'warehouse.manager@minutemart.local', '9999999998', NULL, 'ACTIVE', TRUE, TRUE, NULL, NOW()),
    ('00000000-0000-0000-0000-000000000007', 'warehouse.staff@minutemart.local',   '9999999997', NULL, 'ACTIVE', TRUE, TRUE, NULL, NOW()),
    ('00000000-0000-0000-0000-000000000006', 'store.manager@minutemart.local',     '9999999996', NULL, 'ACTIVE', TRUE, TRUE, NULL, NOW()),
    ('00000000-0000-0000-0000-000000000005', 'store.staff@minutemart.local',       '9999999995', NULL, 'ACTIVE', TRUE, TRUE, NULL, NOW()),
    ('00000000-0000-0000-0000-000000000004', 'seller@minutemart.local',            '9999999994', NULL, 'ACTIVE', TRUE, TRUE, NULL, NOW()),
    ('00000000-0000-0000-0000-000000000003', 'delivery.partner@minutemart.local',  '9999999993', NULL, 'ACTIVE', TRUE, TRUE, NULL, NOW()),
    ('00000000-0000-0000-0000-000000000002', 'customer@minutemart.local',          '9999999992', NULL, 'ACTIVE', TRUE, TRUE, NULL, NOW())
ON CONFLICT (id) DO NOTHING;

INSERT INTO identity.account_role (id, account_id, role)
VALUES
    ('00000000-0000-0000-0001-000000000009', '00000000-0000-0000-0000-000000000009', 'ADMIN'),
    ('00000000-0000-0000-0001-000000000008', '00000000-0000-0000-0000-000000000008', 'WAREHOUSE_MANAGER'),
    ('00000000-0000-0000-0001-000000000007', '00000000-0000-0000-0000-000000000007', 'WAREHOUSE_STAFF'),
    ('00000000-0000-0000-0001-000000000006', '00000000-0000-0000-0000-000000000006', 'STORE_MANAGER'),
    ('00000000-0000-0000-0001-000000000005', '00000000-0000-0000-0000-000000000005', 'STORE_STAFF'),
    ('00000000-0000-0000-0001-000000000004', '00000000-0000-0000-0000-000000000004', 'SELLER'),
    ('00000000-0000-0000-0001-000000000003', '00000000-0000-0000-0000-000000000003', 'DELIVERY_PARTNER'),
    ('00000000-0000-0000-0001-000000000002', '00000000-0000-0000-0000-000000000002', 'CUSTOMER')
ON CONFLICT (account_id, role) DO NOTHING;

INSERT INTO customer.customer (
    id,
    account_id,
    first_name,
    last_name,
    profile_image_url,
    date_of_birth,
    status,
    created_at,
    updated_at
)
VALUES (
    '00000000-0000-0000-0002-000000000002',
    '00000000-0000-0000-0000-000000000002',
    'Demo',
    'Customer',
    NULL,
    DATE '1998-05-14',
    'ACTIVE',
    NOW(),
    NOW()
)
ON CONFLICT (account_id) DO NOTHING;
