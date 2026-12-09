-- Données de démo mission-service : clients, expéditions et missions des deux
-- entreprises démo (ACME = 1, Globex = 2). MARQUÉES COMME DES DONNES DE DÉMO.

-- Clients
INSERT INTO mission.clients (company_id, name, email, phone) VALUES
(1, 'Maroc Ciment', 'contact@marocciment.ma', '+212 5 22 00 01 00'),
(1, 'Alimentation Générale Maghrébine', 'cmd@agma.ma', '+212 5 22 00 02 00'),
(2, 'Souss Primeurs', 'achat@soussprimeurs.ma', '+212 5 22 00 03 00'),
(2, 'BTP Sud', 'chantier@btpsud.ma', '+212 5 22 00 04 00')
ON CONFLICT (id) DO NOTHING;

-- Expéditions (ACME)
INSERT INTO mission.shipments (company_id, reference, client_id, origin_name, origin_lat, origin_lon,
                               dest_name, dest_lat, dest_lon, cargo_description, cargo_weight_kg,
                               pickup_at, delivery_at, status) VALUES
(1, 'EXP-2025-001', 1, 'Derb Omar, Casablanca', 33.6285, -7.6050,
 'EMSI Roudani, Casablanca', 33.5690, -7.5850, 'Ciment en vrac', 24000,
 '2025-06-01T06:00:00+00', '2025-06-01T12:00:00+00', 'CONFIRMÉE'),
(1, 'EXP-2025-002', 2, 'Ain Sebaâ, Casablanca', 33.5800, -7.6100,
 'Centre ville, Casablanca', 33.5730, -7.5900, 'Produits alimentaires', 11000,
 '2025-06-02T07:00:00+00', '2025-06-02T13:00:00+00', 'CONFIRMÉE')
ON CONFLICT (company_id, reference) DO NOTHING;

-- Expéditions (Globex)
INSERT INTO mission.shipments (company_id, reference, client_id, origin_name, origin_lat, origin_lon,
                               dest_name, dest_lat, dest_lon, cargo_description, cargo_weight_kg,
                               pickup_at, delivery_at, status) VALUES
(2, 'EXP-G-001', 3, 'Marché central, Casablanca', 33.5850, -7.6150,
 'Agadir centre', 30.4278, -9.5981, 'Fruits et légumes', 12000,
 '2025-06-03T05:00:00+00', '2025-06-04T08:00:00+00', 'CONFIRMÉE')
ON CONFLICT (company_id, reference) DO NOTHING;

-- Missions (ACME)
INSERT INTO mission.missions (company_id, reference, shipment_id, driver_id, vehicle_id, status,
                              origin_name, origin_lat, origin_lon, dest_name, dest_lat, dest_lon,
                              cargo_description, cargo_weight_kg, created_by) VALUES
(1, 'MIS-2025-001', 1, 1, 1, 'BROUILLON',
 'Derb Omar, Casablanca', 33.6285, -7.6050, 'EMSI Roudani, Casablanca', 33.5690, -7.5850,
 'Ciment en vrac', 24000, 'dispatcher@acme.ma'),
(1, 'MIS-2025-002', 2, 2, 2, 'ASSIGNÉE',
 'Ain Sebaâ, Casablanca', 33.5800, -7.6100, 'Centre ville, Casablanca', 33.5730, -7.5900,
 'Produits alimentaires', 11000, 'dispatcher@acme.ma')
ON CONFLICT (company_id, reference) DO NOTHING;

-- Missions (Globex)
INSERT INTO mission.missions (company_id, reference, shipment_id, driver_id, vehicle_id, status,
                              origin_name, origin_lat, origin_lon, dest_name, dest_lat, dest_lon,
                              cargo_description, cargo_weight_kg, created_by) VALUES
(2, 'MIS-G-001', 3, 6, 11, 'BROUILLON',
 'Marché central, Casablanca', 33.5850, -7.6150, 'Agadir centre', 30.4278, -9.5981,
 'Fruits et légumes', 12000, 'dispatcher@globex.ma')
ON CONFLICT (company_id, reference) DO NOTHING;

-- Arrêts de mission (chargement / livraison)
INSERT INTO mission.mission_stops (mission_id, seq, type, location_name, lat, lon, planned_at, status) VALUES
(1, 1, 'CHARGEUR', 'Derb Omar, Casablanca', 33.6285, -7.6050, '2025-06-01T06:00:00+00', 'PLANIFIÉ'),
(1, 2, 'LIVRAISON', 'EMSI Roudani, Casablanca', 33.5690, -7.5850, '2025-06-01T10:30:00+00', 'PLANIFIÉ'),
(2, 1, 'CHARGEUR', 'Ain Sebaâ, Casablanca', 33.5800, -7.6100, '2025-06-02T07:00:00+00', 'PLANIFIÉ'),
(2, 2, 'LIVRAISON', 'Centre ville, Casablanca', 33.5730, -7.5900, '2025-06-02T11:30:00+00', 'PLANIFIÉ')
ON CONFLICT (id) DO NOTHING;

SELECT setval('mission.clients_id_seq', (SELECT MAX(id) FROM mission.clients));
SELECT setval('mission.shipments_id_seq', (SELECT MAX(id) FROM mission.shipments));
SELECT setval('mission.missions_id_seq', (SELECT MAX(id) FROM mission.missions));
SELECT setval('mission.mission_stops_id_seq', (SELECT MAX(id) FROM mission.mission_stops));
SELECT setval('mission.mission_status_history_id_seq', (SELECT MAX(id) FROM mission.mission_status_history));
SELECT setval('mission.mission_audit_id_seq', (SELECT MAX(id) FROM mission.mission_audit));
SELECT setval('mission.proofs_of_delivery_id_seq', (SELECT MAX(id) FROM mission.proofs_of_delivery));
