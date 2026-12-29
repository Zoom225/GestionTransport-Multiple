-- Diagnostic non destructif avant retrait de l'ancien conducteur voyageur.
-- PostgreSQL 15. Executer avec un compte en lecture seule sur une COPIE restauree.
-- Ce script NE MODIFIE aucune table, aucun compte ni aucun historique.
BEGIN READ ONLY;

SELECT current_database() AS base_analysee, current_user AS executant,
       now() AS instant_du_controle;

-- Le modele actuel autorise exactement UNE reference de conducteur par trajet.
SELECT COUNT(*) AS trajets_total,
       COUNT(*) FILTER (WHERE chauffeur_id IS NOT NULL) AS conducteurs_voyageurs_historiques,
       COUNT(*) FILTER (WHERE chauffeur_agence_code IS NOT NULL) AS chauffeurs_agence,
       COUNT(*) FILTER (WHERE chauffeur_id IS NULL AND chauffeur_agence_code IS NULL) AS sans_conducteur,
       COUNT(*) FILTER (WHERE chauffeur_id IS NOT NULL AND chauffeur_agence_code IS NOT NULL) AS doubles_conducteurs,
       COUNT(*) FILTER (WHERE voyageur_organisateur_id IS NULL) AS sans_organisateur
FROM public.trajets;

-- Etat du patrimoine lie aux trajets historiques : tout retrait doit le conserver.
SELECT t.id AS trajet_id,
       t.chauffeur_id AS conducteur_voyageur_historique,
       t.voyageur_organisateur_id AS organisateur_id,
       t.vehicule_id,
       t.date_debut,
       t.date_fin,
       COUNT(DISTINCT r.id) AS reservations,
       COUNT(DISTINCT p.id) AS paiements
FROM public.trajets t
LEFT JOIN public.reservations r ON r.trajet_id = t.id
LEFT JOIN public.paiements p ON p.reservation_id = r.id
WHERE t.chauffeur_id IS NOT NULL
GROUP BY t.id, t.chauffeur_id, t.voyageur_organisateur_id,
         t.vehicule_id, t.date_debut, t.date_fin
ORDER BY t.id;

-- Verifier les chauffeurs d'agence, y compris les agences sans personnel actif.
SELECT a.id AS agence_id, a.nom AS agence,
       COUNT(c.code) AS chauffeurs_enregistres,
       COUNT(c.code) FILTER (WHERE c.actif) AS chauffeurs_actifs
FROM public.agences a
LEFT JOIN public.chauffeurs_agence c ON c.agence_id = a.id
GROUP BY a.id, a.nom
ORDER BY a.id;

-- Releves d'integrite : aucun changement implicite de FK n'est autorise.
SELECT con.conname, con.contype, pg_get_constraintdef(con.oid) AS definition
FROM pg_constraint con
WHERE con.conrelid IN ('public.trajets'::regclass,
                       'public.chauffeurs_agence'::regclass,
                       'public.reservations'::regclass,
                       'public.paiements'::regclass)
ORDER BY con.conrelid::regclass::text, con.conname;

COMMIT;
