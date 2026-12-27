-- Extension explicite du parc de démonstration. Exécuter avec psql -1 -v ON_ERROR_STOP=1.
-- Les codes internes distinguent les modèles communs à plusieurs agences.
DO $parc$
BEGIN
    LOCK TABLE agences IN SHARE MODE;
    LOCK TABLE vehicules IN SHARE ROW EXCLUSIVE MODE;
    IF EXISTS (
        SELECT ville FROM unnest(ARRAY['Abidjan','Bouaké','Yamoussoukro','San-Pédro','Korhogo']) ville
        LEFT JOIN agences a ON a.nom = 'Agence Mobilité ' || ville
        GROUP BY ville HAVING count(a.id) <> 1
    ) THEN
        RAISE EXCEPTION 'Les cinq agences de démonstration doivent exister une seule fois.';
    END IF;

    UPDATE vehicules v SET nom = 'Nissan Qashqai · YAK-01', updated_at = CURRENT_TIMESTAMP
    FROM agences a
    WHERE a.id = v.agence_id AND a.nom = 'Agence Mobilité Yamoussoukro'
      AND v.nom = 'Véhicule fictif en entretien' AND NOT v.disponible
      AND NOT EXISTS (SELECT 1 FROM vehicules WHERE nom = 'Nissan Qashqai · YAK-01');

    INSERT INTO vehicules (nom, agence_id, disponible, prix, created_at, updated_at)
    SELECT ajout.modele, a.id, true, 10000.00, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
    FROM (VALUES
        (1, 'Abidjan', 'Toyota RAV4 · ABJ-04'),
        (2, 'Bouaké', 'Hyundai Tucson · BKE-02'),
        (3, 'Bouaké', 'Kia Sportage · BKE-03'),
        (4, 'Yamoussoukro', 'Toyota Corolla Cross · YAK-02'),
        (5, 'Yamoussoukro', 'Hyundai Creta · YAK-03'),
        (6, 'San-Pédro', 'Renault Duster · SPD-01'),
        (7, 'San-Pédro', 'Toyota RAV4 · SPD-02'),
        (8, 'San-Pédro', 'Suzuki Vitara · SPD-03'),
        (9, 'Korhogo', 'Hyundai Tucson · KGO-01'),
        (10, 'Korhogo', 'Kia Sportage · KGO-02'),
        (11, 'Korhogo', 'Nissan Qashqai · KGO-03')
    ) AS ajout(ordre, ville, modele)
    JOIN agences a ON a.nom = 'Agence Mobilité ' || ajout.ville
    WHERE NOT EXISTS (SELECT 1 FROM vehicules v WHERE v.nom = ajout.modele)
    ORDER BY ajout.ordre;
END
$parc$;
