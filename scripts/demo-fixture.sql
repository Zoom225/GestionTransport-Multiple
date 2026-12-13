-- Paramètres fictifs XOF du jeu neuf ; jamais appliqués aux historiques.
\set prix_place 2500.00
\set prix_total 10000.00
-- Chargement dans la transaction qui installe schema-transport.sql.
-- Les valeurs psql demo_admin et demo_voyageur viennent du poste local.
DO $$
BEGIN
    IF current_database() !~ '^transport_demo_ci_[0-9a-f]{12}$'
       OR current_user <> 'transport_demo' THEN
        RAISE EXCEPTION 'Base dédiée à la démonstration TFE obligatoire';
    END IF;
END $$;

SET search_path TO public;
SET TIME ZONE 'Africa/Abidjan';
CREATE SCHEMA encodage_demo;
CREATE EXTENSION pgcrypto WITH SCHEMA encodage_demo;
CREATE TEMP TABLE secrets_demo AS
SELECT encodage_demo.crypt(:'demo_admin', encodage_demo.gen_salt('bf', 10)) AS admin,
       encodage_demo.crypt(:'demo_voyageur', encodage_demo.gen_salt('bf', 10)) AS voyageur;
DROP EXTENSION pgcrypto;
DROP SCHEMA encodage_demo;

INSERT INTO agences (id, nom, adresse, annee_civile, duree_trajet_minutes,
    duree_entre_trajet_minutes, heure_ouverture, heure_fermeture)
VALUES (1, 'Agence Mobilité Abidjan', 'Plateau, adresse fictive — projet académique', extract(year FROM current_date), 90, 15, '08:00', '22:00'),
       (2, 'Agence Mobilité Bouaké', 'Bouaké, adresse fictive — projet académique', extract(year FROM current_date), 90, 15, '08:00', '22:00'),
       (3, 'Agence Mobilité Yamoussoukro', 'Adresse fictive — projet académique', extract(year FROM current_date), 90, 15, '08:00', '22:00'),
       (4, 'Agence Mobilité San-Pédro', 'Adresse fictive — projet académique', extract(year FROM current_date), 90, 15, '08:00', '22:00'),
       (5, 'Agence Mobilité Korhogo', 'Adresse fictive — projet académique', extract(year FROM current_date), 90, 15, '08:00', '22:00');

INSERT INTO administrateurs (matricule, nom, prenom, email, password_hash, type_administrateur, agence_id)
SELECT p.matricule, 'Démo', p.prenom, p.email, s.admin, p.type, p.agence
FROM secrets_demo s CROSS JOIN (VALUES
    ('AD1001', 'Ariane', 'admin@transport.com', 'GLOBAL', NULL::bigint),
    ('AD1002', 'Camille', 'admin.lyon@transport.com', 'AGENCE', 1)
) p(matricule, prenom, email, type, agence);

INSERT INTO voyageurs (id, matricule, nom, prenom, email, password_hash, type_voyageur,
    agence_id, solde, peut_proposer_trajet)
SELECT p.id, p.matricule, 'Démo', p.prenom, lower(p.matricule) || '@example.test',
       s.voyageur, p.type, p.agence, p.solde, p.peut_proposer
FROM secrets_demo s CROSS JOIN (VALUES
    (1, 'G1001', 'Alex', 'GLOBAL', 1, 0.00, true),
    (2, 'S10001', 'Sam', 'AGENCE', 1, 0.00, true),
    (3, 'L10001', 'Lou', 'LIBRE', 1, 0.00, true),
    (4, 'F10002', 'Charlie', 'LIBRE', 1, :prix_total, true),
    (5, 'G1002', 'Robin', 'GLOBAL', 2, 0.00, true),
    (6, 'S10002', 'Noa', 'AGENCE', 1, 0.00, false)
) p(id, matricule, prenom, type, agence, solde, peut_proposer);

INSERT INTO vehicules (id, nom, agence_id, disponible, prix)
VALUES (1, 'Renault Clio', 1, true, :prix_total), (2, 'Peugeot 308', 1, true, :prix_total),
       (3, 'Toyota Yaris', 2, true, :prix_total), (4, 'Citroën C3', 1, true, :prix_total),
       (5, 'Véhicule fictif en entretien', 3, false, :prix_total);

INSERT INTO indisponibilites_service (date, global, agence_id, raison)
VALUES (current_date+9, false, 2, 'Entretien des véhicules de démonstration'),
       (current_date+12, true, NULL, 'Fermeture de démonstration'),
       (current_date+1, false, 5, 'Agence fermée — scénario académique');

INSERT INTO trajets (id, created_at, updated_at, date_debut, date_fin, ville_depart, ville_arrivee,
    chauffeur_id, voyageur_organisateur_id, vehicule_id, type_trajet, statut,
    nb_passagers_actuels, prix_par_passager, prix_total, sanction_incomplet_imputee_le)
SELECT p.id, localtimestamp-interval '4 days', localtimestamp,
       d.depart, d.depart+interval '90 minutes', p.origine, p.destination, p.chauffeur,
       p.organisateur, p.vehicule, p.type, p.statut, p.places, :prix_place, :prix_total,
       CASE WHEN p.id=8 THEN d.depart-interval '12 hours' END
FROM (VALUES
    (1, 1, '10:00', 'YOPOUGON', 'PLATEAU', 1, 1, 1, 'PUBLIC', 'PLANIFIE', 0),
    (2, 3, '14:00', 'PLATEAU', 'COCODY', 2, 2, 2, 'PUBLIC', 'PLANIFIE', 1),
    (3, 7, '10:00', 'BOUAKE', 'KORHOGO', 5, 5, 3, 'PUBLIC', 'PLANIFIE', 0),
    (4, 3, '17:00', 'COCODY', 'PLATEAU', 1, 2, 4, 'PRIVE', 'PLANIFIE', 1),
    (5, 1, '14:00', 'KOUMASSI', 'TREICHVILLE', 1, 1, 1, 'PUBLIC', 'COMPLET', 4),
    (6, -2, '10:00', 'PLATEAU', 'MARCORY', 2, 2, 2, 'PUBLIC', 'PLANIFIE', 1),
    (7, 18, '10:00', 'YAMOUSSOUKRO', 'BOUAKE', 5, 5, 3, 'PUBLIC', 'PLANIFIE', 0),
    (8, -2, '16:00', 'YOPOUGON', 'PLATEAU', 1, 4, 1, 'PRIVE', 'PLANIFIE', 0),
    (9, 0, '20:00', 'ATTECOUBE', 'PLATEAU', 2, 2, 2, 'PUBLIC', 'PLANIFIE', 0),
    (10, 4, '11:00', 'PLATEAU', 'YOPOUGON', 1, 1, 1, 'PUBLIC', 'PLANIFIE', 0)
) p(id, jour, heure, origine, destination, chauffeur, organisateur, vehicule, type, statut, places)
CROSS JOIN LATERAL (SELECT current_date+p.jour+p.heure::time AS depart) d
WHERE p.jour<>0 OR d.depart>localtimestamp + interval '30 minutes';

WITH nouvelles AS (
    INSERT INTO reservations (trajet_id, voyageur_id, statut, created_at, updated_at)
    SELECT p.trajet, p.voyageur, p.statut, localtimestamp-p.age::interval, localtimestamp
    FROM (VALUES
        (1, 3, 'EN_ATTENTE', '0 minutes'), (2, 1, 'CONFIRMEE', '0 minutes'),
        (4, 3, 'CONFIRMEE', '0 minutes'),
        (5, 2, 'CONFIRMEE', '0 minutes'), (5, 3, 'CONFIRMEE', '0 minutes'),
        (5, 5, 'CONFIRMEE', '0 minutes'), (5, 6, 'CONFIRMEE', '0 minutes'),
        (6, 1, 'CONFIRMEE', '3 days'), (10, 3, 'EXPIREE', '45 minutes'),
        (10, 2, 'ANNULEE', '1 day'), (10, 2, 'EN_ATTENTE', '45 minutes')
    ) p(trajet, voyageur, statut, age)
    RETURNING id, statut, created_at
)
INSERT INTO paiements (reservation_id, created_at, updated_at, date_paiement, montant, statut)
SELECT id, created_at, localtimestamp,
       CASE WHEN statut IN ('CONFIRMEE','ANNULEE') THEN created_at END, :prix_place,
       CASE statut WHEN 'CONFIRMEE' THEN 'PAYE' WHEN 'ANNULEE' THEN 'REMBOURSE'
           WHEN 'EXPIREE' THEN 'ANNULE' ELSE 'EN_ATTENTE' END
FROM nouvelles;

INSERT INTO restrictions (voyageur_id, trajet_origine_id, date_debut, date_fin,
    debut_suspension, fin_suspension, motif, montant_sanction, source_evenement)
SELECT voyageur_organisateur_id, id, debut::date, (debut+interval '168 hours')::date,
    debut, debut+interval '168 hours', 'Trajet privé incomplet', :prix_total, 'demo:tfe:trajet-incomplet'
FROM (
    SELECT t.*, t.sanction_incomplet_imputee_le AT TIME ZONE 'Africa/Abidjan' AS debut
    FROM trajets t WHERE t.id=8
) origine;

-- Nouveau scénario géographique fictif. Les autres lignes conservent le cas historique sans lieu.
UPDATE trajets SET type_deplacement='DISTRICT_ABIDJAN',
    depart_zone='Niangon', depart_lieu='Point de rendez-vous fictif de démonstration',
    depart_instructions='Attendre devant le parking fictif du scénario.',
    arrivee_zone='Plateau', arrivee_lieu='Point de dépose fictif de démonstration'
WHERE id=1;

SELECT setval(pg_get_serial_sequence('agences', 'id'), (SELECT max(id) FROM agences));
SELECT setval(pg_get_serial_sequence('voyageurs', 'id'), (SELECT max(id) FROM voyageurs));
SELECT setval(pg_get_serial_sequence('vehicules', 'id'), (SELECT max(id) FROM vehicules));
SELECT setval(pg_get_serial_sequence('trajets', 'id'), (SELECT max(id) FROM trajets));
