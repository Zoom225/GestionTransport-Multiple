-- Renommage explicite des libellés hérités. Sauvegarder la base avant exécution.
-- Réexécutable : seuls les noms correspondant au référentiel sont remplacés.
BEGIN;

LOCK TABLE public.vehicules IN SHARE ROW EXCLUSIVE MODE;

CREATE TEMP TABLE controle_libelles_vehicules ON COMMIT DROP AS
SELECT id, to_jsonb(v) - 'nom' AS donnees
FROM public.vehicules v;

WITH correspondances(ancien, nouveau) AS (
    VALUES ('COURTA', 'Renault Clio'),
           ('COURTB', 'Peugeot 308'),
           ('COURTC', 'Citroën C3'),
           ('COURT1', 'Volkswagen Golf'),
           ('COURT2', 'Toyota Yaris')
)
UPDATE public.vehicules v
SET nom = c.nouveau
FROM correspondances c
WHERE upper(regexp_replace(v.nom, '[[:space:]_-]+', '', 'g')) = c.ancien;

DO $$
BEGIN
    IF EXISTS (
        SELECT 1
        FROM controle_libelles_vehicules avant
        FULL JOIN public.vehicules apres USING (id)
        WHERE avant.id IS NULL OR apres.id IS NULL
           OR avant.donnees IS DISTINCT FROM (to_jsonb(apres) - 'nom')
    ) THEN
        RAISE EXCEPTION 'Une propriété autre que le nom a changé ; renommage annulé.';
    END IF;
END $$;

COMMIT;
