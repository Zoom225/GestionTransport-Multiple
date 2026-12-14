-- HISTORIQUE BELGE : ne pas utiliser pour la démonstration ivoirienne.
-- La nouvelle démonstration utilise demo.ps1 Prepare avec le profil Spring demo-fixture sur une base neuve.
-- A appliquer uniquement a une copie fraiche de la base locale historique.
-- Les mots de passe et les montants de l'historique ne sont pas modifies.
BEGIN;

DO $$
BEGIN
    IF current_database() !~ '^transport_demo_presentation_[0-9]{14}$' THEN
        RAISE EXCEPTION 'Une copie transport_demo_presentation_<horodatage> est obligatoire.';
    END IF;
    IF (SELECT count(*) FROM trajets) <> 4
       OR (SELECT count(*) FROM voyageurs WHERE matricule IN ('G1001','S10001','L10001','F10002')) <> 4
       OR (SELECT solde FROM voyageurs WHERE matricule='F10002') <> 100.00
       OR NOT EXISTS (SELECT 1 FROM restrictions r JOIN voyageurs v ON v.id=r.voyageur_id WHERE v.matricule='F10002') THEN
        RAISE EXCEPTION 'La copie ne correspond pas au jeu historique attendu ; aucune modification.';
    END IF;
END $$;

-- Completer les libelles des anciens trajets sans deplacer leurs dates.
UPDATE trajets t SET ville_depart=p.depart, ville_arrivee=p.arrivee
FROM (VALUES (1,'MONS','BRUXELLES'), (2,'BRUXELLES','NAMUR'),
             (3,'CHARLEROI','BRUXELLES'), (4,'NAMUR','LIEGE')) p(id,depart,arrivee)
WHERE t.id=p.id AND t.ville_depart IS NULL AND t.ville_arrivee IS NULL;

UPDATE agences SET nom=CASE id
    WHEN 1 THEN 'Agence Transport Élégant — Bruxelles'
    WHEN 2 THEN 'Agence Transport Design — Namur' END WHERE id IN (1,2);
UPDATE vehicules SET nom=CASE id
    WHEN 1 THEN 'Renault Clio' WHEN 2 THEN 'Peugeot 308' WHEN 3 THEN 'Citroën C3'
    WHEN 4 THEN 'Volkswagen Golf' WHEN 5 THEN 'Toyota Yaris' END,
    disponible=true, prix=100.00 WHERE id IN (1,2,3,4,5);
UPDATE voyageurs SET peut_proposer_trajet=true WHERE matricule IN ('G1001','S10001');

CREATE TEMP TABLE demo_trajets (scenario text PRIMARY KEY, trajet_id bigint NOT NULL) ON COMMIT DROP;

DO $$
DECLARE parcours record; nouveau_id bigint; depart timestamp;
BEGIN
    FOR parcours IN SELECT * FROM (VALUES
        ('public_mons',2,'09:00','MONS','BRUXELLES','PUBLIC','G1001','G1001',1),
        ('public_namur',2,'14:00','BRUXELLES','NAMUR','PUBLIC','S10001','S10001',2),
        ('prive_liege',3,'10:00','NAMUR','LIEGE','PRIVE','G1001','S10001',3),
        ('public_anvers',4,'09:00','BRUXELLES','ANVERS','PUBLIC','G1001','G1001',1),
        ('public_louvain',5,'14:00','GAND','LOUVAIN','PUBLIC','S10001','S10001',2),
        ('public_retour',6,'10:00','LIEGE','NAMUR','PUBLIC','G1001','G1001',3),
        ('penalite_historique',-1,'10:00','MONS','BRUXELLES','PRIVE','G1001','F10002',1)
    ) AS p(scenario,jours,heure,ville_depart,ville_arrivee,type_trajet,chauffeur,organisateur,vehicule_id)
    LOOP
        depart := (CURRENT_DATE + parcours.jours) + parcours.heure::time;
        INSERT INTO trajets (created_at,updated_at,chauffeur_id,voyageur_organisateur_id,vehicule_id,
            date_debut,date_fin,ville_depart,ville_arrivee,type_trajet,statut,
            prix_total,prix_par_passager,nb_passagers_actuels,publication_automatique_autorisee,
            sanction_incomplet_imputee_le)
        SELECT CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,c.id,o.id,parcours.vehicule_id,
            depart,depart+interval '90 minutes',parcours.ville_depart,parcours.ville_arrivee,
            parcours.type_trajet,'PLANIFIE',100.00,25.00,0,false,
            CASE WHEN parcours.scenario='penalite_historique' THEN depart-interval '24 hours' END
        FROM voyageurs c CROSS JOIN voyageurs o
        WHERE c.matricule=parcours.chauffeur AND o.matricule=parcours.organisateur
        RETURNING id INTO STRICT nouveau_id;
        INSERT INTO demo_trajets VALUES (parcours.scenario,nouveau_id);
    END LOOP;
END $$;

-- Des reservations payees pour chaque profil, et un paiement en attente pour L10001.
WITH nouvelles AS (
    INSERT INTO reservations (created_at,updated_at,trajet_id,voyageur_id,statut)
    SELECT CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,d.trajet_id,v.id,p.statut
    FROM (VALUES
        ('public_mons','S10001','CONFIRMEE'), ('public_mons','L10001','EN_ATTENTE'),
        ('public_namur','L10001','CONFIRMEE'), ('public_namur','G1001','CONFIRMEE'),
        ('prive_liege','S10001','CONFIRMEE'), ('prive_liege','L10001','CONFIRMEE'),
        ('public_retour','L10001','CONFIRMEE')
    ) p(scenario,matricule,statut)
    JOIN demo_trajets d ON d.scenario=p.scenario JOIN voyageurs v ON v.matricule=p.matricule
    RETURNING id,statut
)
INSERT INTO paiements (created_at,updated_at,reservation_id,montant,statut,date_paiement)
SELECT CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,id,25.00,
       CASE WHEN statut='CONFIRMEE' THEN 'PAYE' ELSE 'EN_ATTENTE' END,
       CASE WHEN statut='CONFIRMEE' THEN CURRENT_TIMESTAMP END FROM nouvelles;

UPDATE trajets t SET nb_passagers_actuels=(
    SELECT count(*) FROM reservations r WHERE r.trajet_id=t.id AND r.statut='CONFIRMEE'
) WHERE t.id IN (SELECT trajet_id FROM demo_trajets);

-- Relier la sanction deja presente : aucune nouvelle dette, aucune prolongation.
UPDATE restrictions r SET trajet_origine_id=d.trajet_id,montant_sanction=100.00
FROM demo_trajets d,voyageurs v
WHERE d.scenario='penalite_historique' AND v.matricule='F10002'
  AND r.voyageur_id=v.id AND r.trajet_origine_id IS NULL;

DO $$
BEGIN
    IF (SELECT count(*) FROM trajets) <> 11 OR (SELECT count(*) FROM reservations) <> 15
       OR (SELECT count(*) FROM paiements) <> 15
       OR (SELECT solde FROM voyageurs WHERE matricule='F10002') <> 100.00 THEN
        RAISE EXCEPTION 'Jeu de demonstration incomplet ; transaction annulee.';
    END IF;
    IF EXISTS (SELECT 1 FROM trajets a JOIN trajets b ON a.id<b.id
        AND (a.chauffeur_id=b.chauffeur_id OR a.vehicule_id=b.vehicule_id)
        AND a.date_debut<b.date_fin AND a.date_fin>b.date_debut
        WHERE a.statut<>'ANNULE' AND b.statut<>'ANNULE') THEN
        RAISE EXCEPTION 'Chevauchement de chauffeur ou de vehicule ; transaction annulee.';
    END IF;
    IF EXISTS (SELECT 1 FROM trajets WHERE ville_depart IS NULL OR ville_arrivee IS NULL
        OR ville_depart=ville_arrivee OR date_fin<=date_debut) THEN
        RAISE EXCEPTION 'Villes ou horaires incorrects ; transaction annulee.';
    END IF;
END $$;
COMMIT;
