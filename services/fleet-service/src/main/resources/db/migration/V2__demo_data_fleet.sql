-- Données de démo fleet-service : 20 camions (10 par entreprise), conducteurs fictifs,
-- profils, affectations et dispositifs GPS. Toutes ces données sont des données de démo.

-- Profils camion (réutilisables par entreprise)
INSERT INTO fleet.vehicle_profiles (company_id, name, max_weight_kg, height_cm, width_cm, length_cm, payload_kg, consumption_l_per_100km) VALUES
(1, 'Semi-remorque 40t', 40000, 400, 255, 1650, 26000, 32.5),
(1, 'Porteur 19t', 19000, 350, 250, 1200, 11000, 24.0),
(1, 'Utilitaire 3.5t', 3500, 250, 200, 700, 1500, 9.5),
(2, 'Semi-remorque 40t', 40000, 400, 255, 1650, 26000, 32.5),
(2, 'Porteur 19t', 19000, 350, 250, 1200, 11000, 24.0),
(2, 'Utilitaire 3.5t', 3500, 250, 200, 700, 1500, 9.5)
ON CONFLICT (company_id, name) DO NOTHING;

-- Véhicules ACME Transport (company_id = 1) — immatriculations marocaines
INSERT INTO fleet.vehicles (company_id, registration, brand, model, year, status, profile_id) VALUES
(1, '12345 AB 20', 'Mercedes-Benz', 'Actros', 2021, 'ACTIVE', 1),
(1, '23456 CD 20', 'Renault', 'Truck', 2020, 'ACTIVE', 2),
(1, '34567 EF 20', 'Volvo', 'FH', 2022, 'ACTIVE', 1),
(1, '45678 GH 20', 'DAF', 'XF', 2019, 'ACTIVE', 2),
(1, '56789 IJ 20', 'Iveco', 'Stralis', 2021, 'ACTIVE', 2),
(1, '67890 KL 20', 'MAN', 'TGX', 2020, 'ACTIVE', 1),
(1, '78901 MN 20', 'Mercedes-Benz', 'Actros', 2022, 'ACTIVE', 1),
(1, '89012 OP 20', 'Renault', 'Truck', 2018, 'MAINTENANCE', 2),
(1, '90123 QR 20', 'Volvo', 'FH', 2021, 'ACTIVE', 1),
(1, '01234 ST 20', 'DAF', 'XF', 2020, 'ACTIVE', 2)
ON CONFLICT (company_id, registration) DO NOTHING;

-- Véhicules Globex Logistique (company_id = 2)
INSERT INTO fleet.vehicles (company_id, registration, brand, model, year, status, profile_id) VALUES
(2, '11111 AA 05', 'Mercedes-Benz', 'Actros', 2021, 'ACTIVE', 4),
(2, '22222 BB 05', 'Renault', 'Truck', 2020, 'ACTIVE', 5),
(2, '33333 CC 05', 'Volvo', 'FH', 2022, 'ACTIVE', 4),
(2, '44444 DD 05', 'DAF', 'XF', 2019, 'ACTIVE', 5),
(2, '55555 EE 05', 'Iveco', 'Stralis', 2021, 'ACTIVE', 5),
(2, '66666 FF 05', 'MAN', 'TGX', 2020, 'ACTIVE', 4),
(2, '77777 GG 05', 'Mercedes-Benz', 'Actros', 2022, 'ACTIVE', 4),
(2, '88888 HH 05', 'Renault', 'Truck', 2018, 'MAINTENANCE', 5),
(2, '99999 II 05', 'Volvo', 'FH', 2021, 'ACTIVE', 4),
(2, '00000 JJ 05', 'DAF', 'XF', 2020, 'ACTIVE', 5)
ON CONFLICT (company_id, registration) DO NOTHING;

-- Conducteurs ACME (company_id = 1)
INSERT INTO fleet.drivers (company_id, first_name, last_name, email, phone, hire_date) VALUES
(1, 'Youssef', 'Alami', 'youssef.alami@acme.ma', '+212 6 00 00 01 01', '2020-03-15'),
(1, 'Nadia', 'Bennani', 'nadia.bennani@acme.ma', '+212 6 00 00 01 02', '2019-07-22'),
(1, 'Mehdi', 'Tazi', 'mehdi.tazi@acme.ma', '+212 6 00 00 01 03', '2021-01-10'),
(1, 'Fatima', 'Settat', 'fatima.settat@acme.ma', '+212 6 00 00 01 04', '2018-11-05'),
(1, 'Karim', 'Fes', 'karim.fes@acme.ma', '+212 6 00 00 01 05', '2022-02-18')
ON CONFLICT (id) DO NOTHING;

-- Conducteurs Globex (company_id = 2)
INSERT INTO fleet.drivers (company_id, first_name, last_name, email, phone, hire_date) VALUES
(2, 'Rachid', 'Chraibi', 'rachid.chraibi@globex.ma', '+212 6 00 00 02 01', '2020-05-12'),
(2, 'Sara', 'Idrissi', 'sara.idrissi@globex.ma', '+212 6 00 00 02 02', '2019-09-30'),
(2, 'Omar', 'Benali', 'omar.benali@globex.ma', '+212 6 00 00 02 03', '2021-06-01'),
(2, 'Leila', 'Marrakech', 'leila.marrakech@globex.ma', '+212 6 00 00 02 04', '2020-03-03'),
(2, 'Anass', 'Tanger', 'anass.tanger@globex.ma', '+212 6 00 00 02 05', '2021-11-11')
ON CONFLICT (id) DO NOTHING;

-- Permis de conduire
INSERT INTO fleet.driver_licenses (driver_id, category, number, issued_at, expires_at) VALUES
(1, 'C', 'PER-100001', '2015-03-15', '2030-03-15'),
(2, 'C', 'PER-100002', '2014-07-22', '2029-07-22'),
(3, 'CE', 'PER-100003', '2016-01-10', '2031-01-10'),
(4, 'C', 'PER-100004', '2013-11-05', '2028-11-05'),
(5, 'C', 'PER-100005', '2017-02-18', '2032-02-18'),
(6, 'CE', 'PER-200001', '2015-05-12', '2030-05-12'),
(7, 'C', 'PER-200002', '2014-09-30', '2029-09-30'),
(8, 'C', 'PER-200003', '2016-06-01', '2031-06-01'),
(9, 'C', 'PER-200004', '2015-03-03', '2030-03-03'),
(10, 'CE', 'PER-200005', '2017-11-11', '2032-11-11')
ON CONFLICT (number) DO NOTHING;

-- Affectations ACME (périodes)
INSERT INTO fleet.assignments (company_id, driver_id, vehicle_id, start_at, end_at) VALUES
(1, 1, 1, '2025-01-01 08:00:00+00', NULL),
(1, 2, 2, '2025-02-01 08:00:00+00', NULL),
(1, 3, 3, '2025-03-01 08:00:00+00', NULL),
(1, 4, 4, '2025-04-01 08:00:00+00', NULL),
(1, 5, 5, '2025-05-01 08:00:00+00', NULL)
ON CONFLICT (id) DO NOTHING;

-- Dispositifs GPS (simulés pour démo)
INSERT INTO fleet.devices (company_id, label, kind, serial, vehicle_id) VALUES
(1, 'GPS-ACME-001', 'SIMULATED', 'SIM-ACME-0001', 1),
(1, 'GPS-ACME-002', 'SIMULATED', 'SIM-ACME-0002', 2),
(1, 'GPS-ACME-003', 'SIMULATED', 'SIM-ACME-0003', 3),
(1, 'GPS-ACME-004', 'SIMULATED', 'SIM-ACME-0004', 4),
(1, 'GPS-ACME-005', 'SIMULATED', 'SIM-ACME-0005', 5),
(2, 'GPS-GLOBEX-001', 'SIMULATED', 'SIM-GLOBEX-0001', 11),
(2, 'GPS-GLOBEX-002', 'SIMULATED', 'SIM-GLOBEX-0002', 12),
(2, 'GPS-GLOBEX-003', 'SIMULATED', 'SIM-GLOBEX-0003', 13),
(2, 'GPS-GLOBEX-004', 'SIMULATED', 'SIM-GLOBEX-0004', 14),
(2, 'GPS-GLOBEX-005', 'SIMULATED', 'SIM-GLOBEX-0005', 15)
ON CONFLICT (company_id, serial) DO NOTHING;

SELECT setval('fleet.vehicle_profiles_id_seq', (SELECT MAX(id) FROM fleet.vehicle_profiles));
SELECT setval('fleet.vehicles_id_seq', (SELECT MAX(id) FROM fleet.vehicles));
SELECT setval('fleet.drivers_id_seq', (SELECT MAX(id) FROM fleet.drivers));
SELECT setval('fleet.driver_licenses_id_seq', (SELECT MAX(id) FROM fleet.driver_licenses));
SELECT setval('fleet.assignments_id_seq', (SELECT MAX(id) FROM fleet.assignments));
SELECT setval('fleet.devices_id_seq', (SELECT MAX(id) FROM fleet.devices));