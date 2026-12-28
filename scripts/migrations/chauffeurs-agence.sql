CREATE TABLE IF NOT EXISTS public.chauffeurs_agence (
    code varchar(64) PRIMARY KEY,
    agence_id bigint NOT NULL REFERENCES public.agences(id),
    nom varchar(120) NOT NULL,
    actif boolean NOT NULL DEFAULT true
);
CREATE INDEX IF NOT EXISTS idx_chauffeurs_agence ON public.chauffeurs_agence(agence_id, code);
ALTER TABLE public.trajets ADD COLUMN IF NOT EXISTS chauffeur_agence_code varchar(64)
    REFERENCES public.chauffeurs_agence(code);
ALTER TABLE public.trajets ALTER COLUMN chauffeur_id DROP NOT NULL;
ALTER TABLE public.trajets DROP CONSTRAINT IF EXISTS ck_trajet_chauffeur_unique;
ALTER TABLE public.trajets ADD CONSTRAINT ck_trajet_chauffeur_unique
    CHECK ((chauffeur_id IS NULL) <> (chauffeur_agence_code IS NULL));
CREATE INDEX IF NOT EXISTS idx_planning_chauffeur_agence
    ON public.trajets(chauffeur_agence_code, date_debut, date_fin);
