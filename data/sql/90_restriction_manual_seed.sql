-- Exemple de restriction verifiee manuellement (source='manuel').
-- A completer selon le terrain. Aucune garantie de securite n'est implicite.
INSERT INTO gis.restrictions_manual (name, kind, value, geom, verified_by, verified_at, notes)
VALUES (
    'Pont hauteur limite - avenue Anasat (exemple)',
    'maxheight',
    '3.20 m',
    ST_SetSRID(ST_MakePoint(-7.6040, 33.5600), 4326),
    'equipe Smart Fleet',
    CURRENT_DATE,
    'A verifier sur le terrain avant mise en production'
) ON CONFLICT DO NOTHING;