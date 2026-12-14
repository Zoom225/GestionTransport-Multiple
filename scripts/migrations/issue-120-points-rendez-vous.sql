-- Issue #120. Appliquer uniquement sur une copie de demonstration autorisee.
BEGIN;
SET LOCAL lock_timeout = '5s';
DO $$
BEGIN
 IF current_database() NOT LIKE 'transport_demo_ci_%' THEN RAISE EXCEPTION 'Base de demonstration ivoirienne isolee requise'; END IF;
 IF to_regclass('public.trajets') IS NULL THEN RAISE EXCEPTION 'Table trajets absente'; END IF;
 IF EXISTS (SELECT 1 FROM public.trajets WHERE ville_depart NOT IN ('ABIDJAN','YAMOUSSOUKRO','BOUAKE','SAN_PEDRO','KORHOGO','DALOA','MAN','GAGNOA','ABENGOUROU','BONDOUKOU','ODIENNE','SEGUELA','DIVO','SOUBRE','AGBOVILLE','GRAND_BASSAM','DABOU','ADZOPE','ABOISSO','FERKESSEDOUGOU','TOUBA','BOUNA','DUEKOUE','SINFRA','ISSIA','BINGERVILLE','ANYAMA','SONGON','JACQUEVILLE','ASSINIE_MAFIA','ABOBO','ADJAME','ATTECOUBE','COCODY','KOUMASSI','MARCORY','PLATEAU','PORT_BOUET','TREICHVILLE','YOPOUGON') OR ville_arrivee NOT IN ('ABIDJAN','YAMOUSSOUKRO','BOUAKE','SAN_PEDRO','KORHOGO','DALOA','MAN','GAGNOA','ABENGOUROU','BONDOUKOU','ODIENNE','SEGUELA','DIVO','SOUBRE','AGBOVILLE','GRAND_BASSAM','DABOU','ADZOPE','ABOISSO','FERKESSEDOUGOU','TOUBA','BOUNA','DUEKOUE','SINFRA','ISSIA','BINGERVILLE','ANYAMA','SONGON','JACQUEVILLE','ASSINIE_MAFIA','ABOBO','ADJAME','ATTECOUBE','COCODY','KOUMASSI','MARCORY','PLATEAU','PORT_BOUET','TREICHVILLE','YOPOUGON')) THEN RAISE EXCEPTION 'Catalogue incompatible'; END IF;
END $$;
ALTER TABLE public.trajets ADD COLUMN IF NOT EXISTS type_deplacement varchar(255);
ALTER TABLE public.trajets ADD COLUMN IF NOT EXISTS depart_commune_precision varchar(255);
ALTER TABLE public.trajets ADD COLUMN IF NOT EXISTS depart_zone varchar(120);
ALTER TABLE public.trajets ADD COLUMN IF NOT EXISTS depart_lieu varchar(200);
ALTER TABLE public.trajets ADD COLUMN IF NOT EXISTS depart_instructions varchar(500);
ALTER TABLE public.trajets ADD COLUMN IF NOT EXISTS arrivee_commune_precision varchar(255);
ALTER TABLE public.trajets ADD COLUMN IF NOT EXISTS arrivee_zone varchar(120);
ALTER TABLE public.trajets ADD COLUMN IF NOT EXISTS arrivee_lieu varchar(200);
ALTER TABLE public.trajets ADD COLUMN IF NOT EXISTS arrivee_instructions varchar(500);
DO $$
BEGIN
 IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname='ck_trajets_geographie_120' AND conrelid='public.trajets'::regclass) THEN
 ALTER TABLE public.trajets ADD CONSTRAINT ck_trajets_geographie_120 CHECK (
 type_deplacement IS NULL OR (
   ((type_deplacement='DISTRICT_ABIDJAN' AND ville_depart IN ('BINGERVILLE','ANYAMA','SONGON','ABOBO','ADJAME','ATTECOUBE','COCODY','KOUMASSI','MARCORY','PLATEAU','PORT_BOUET','TREICHVILLE','YOPOUGON') AND ville_arrivee IN ('BINGERVILLE','ANYAMA','SONGON','ABOBO','ADJAME','ATTECOUBE','COCODY','KOUMASSI','MARCORY','PLATEAU','PORT_BOUET','TREICHVILLE','YOPOUGON'))
    OR (type_deplacement='INTERURBAIN' AND ville_depart NOT IN ('BINGERVILLE','ANYAMA','SONGON','ABOBO','ADJAME','ATTECOUBE','COCODY','KOUMASSI','MARCORY','PLATEAU','PORT_BOUET','TREICHVILLE','YOPOUGON') AND ville_arrivee NOT IN ('BINGERVILLE','ANYAMA','SONGON','ABOBO','ADJAME','ATTECOUBE','COCODY','KOUMASSI','MARCORY','PLATEAU','PORT_BOUET','TREICHVILLE','YOPOUGON')))
   AND ville_depart IS NOT NULL AND ville_arrivee IS NOT NULL AND ville_depart <> ville_arrivee
   AND depart_lieu IS NOT NULL AND length(trim(depart_lieu)) > 0
   AND arrivee_lieu IS NOT NULL AND length(trim(arrivee_lieu)) > 0
   AND (depart_commune_precision IS NULL OR (ville_depart='ABIDJAN' AND depart_commune_precision IN ('BINGERVILLE','ANYAMA','SONGON','ABOBO','ADJAME','ATTECOUBE','COCODY','KOUMASSI','MARCORY','PLATEAU','PORT_BOUET','TREICHVILLE','YOPOUGON')))
   AND (arrivee_commune_precision IS NULL OR (ville_arrivee='ABIDJAN' AND arrivee_commune_precision IN ('BINGERVILLE','ANYAMA','SONGON','ABOBO','ADJAME','ATTECOUBE','COCODY','KOUMASSI','MARCORY','PLATEAU','PORT_BOUET','TREICHVILLE','YOPOUGON')))
 ));
 END IF;
END $$;
COMMIT;
