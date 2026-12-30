-- Aucun consentement n’est déduit des anciens trajets ni de la publication.
ALTER TABLE public.trajets
    ADD COLUMN IF NOT EXISTS consentement_financier_le timestamp(6) with time zone;
