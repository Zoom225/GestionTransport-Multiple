ALTER TABLE public.voyageurs ADD COLUMN IF NOT EXISTS vip boolean NOT NULL DEFAULT false;
CREATE TABLE IF NOT EXISTS public.voyageur_zones_vip (
    voyageur_id bigint NOT NULL REFERENCES public.voyageurs(id) ON DELETE CASCADE,
    agence_id bigint NOT NULL REFERENCES public.agences(id),
    PRIMARY KEY (voyageur_id, agence_id)
);
