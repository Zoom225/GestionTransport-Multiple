import { VilleOption } from './trajet.model';

export type TypeDeplacement = 'DISTRICT_ABIDJAN' | 'INTERURBAIN';
export interface PointTrajet {
  communePrecisionLibelle?: string | null;
  communePrecision?: string | null;
  zone?: string | null;
  lieu: string;
  instructions?: string | null;
}
export interface GeographieTrajet {
  typeDeplacement: TypeDeplacement;
  depart: PointTrajet;
  arrivee: PointTrajet;
}
export interface RendezVousTrajet {
  typeDeplacement: TypeDeplacement | null;
  depart: PointTrajet | null;
  arrivee: PointTrajet | null;
}
export function modeDestination(destination: VilleOption): TypeDeplacement {
  return (
    destination.typeDeplacement ??
    (destination.groupe === 'ABIDJAN' && destination.code !== 'ABIDJAN'
      ? 'DISTRICT_ABIDJAN'
      : 'INTERURBAIN')
  );
}
