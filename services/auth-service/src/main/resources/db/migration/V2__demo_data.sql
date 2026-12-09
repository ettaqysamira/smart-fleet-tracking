-- Données de démo : 2 entreprises, chacune 1 admin + 1 dispatcher + 2 conducteurs.
-- Mot de passe de tous les comptes de démo : "password"
-- Hash bcrypt ci-dessous = BCrypt("password").
INSERT INTO auth.companies (id, name) VALUES
    (1, 'ACME Transport'),
    (2, 'Globex Logistique')
ON CONFLICT (id) DO NOTHING;

INSERT INTO auth.app_users (company_id, email, password_hash, first_name, last_name, role, enabled) VALUES
    (1, 'admin@acme.ma',    '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy', 'Amine',  'Admin',    'ADMIN',     TRUE),
    (1, 'dispatch@acme.ma', '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy', 'Salma',  'Dispatch', 'DISPATCHER',TRUE),
    (1, 'driver1@acme.ma',  '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy', 'Youssef','Alami',   'DRIVER',    TRUE),
    (1, 'driver2@acme.ma',  '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy', 'Nadia',  'Bennani', 'DRIVER',    TRUE),
    (2, 'admin@globex.ma',    '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy', 'Omar',  'Admin',    'ADMIN',     TRUE),
    (2, 'dispatch@globex.ma', '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy', 'Imane', 'Dispatch', 'DISPATCHER',TRUE),
    (2, 'driver1@globex.ma',  '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy', 'Rachid','Chraibi', 'DRIVER',    TRUE),
    (2, 'driver2@globex.ma',  '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy', 'Sara',  'Idrissi', 'DRIVER',    TRUE)
ON CONFLICT (company_id, email) DO NOTHING;

SELECT setval('auth.companies_id_seq', (SELECT MAX(id) FROM auth.companies));
SELECT setval('auth.app_users_id_seq', (SELECT MAX(id) FROM auth.app_users));