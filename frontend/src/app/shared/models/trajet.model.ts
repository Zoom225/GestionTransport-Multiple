import { StatutTrajet, TypeTrajet } from './enums.model';

export interface TrajetRequest {
  villeDepart?: string;
  villeArrivee?: string;
  geographie?: import("./geographie.model").GeographieTrajet;
  vehiculeId: number;
  organisateurId: number;
  date: string;
  heureDebut: string;
  typeTrajet: TypeTrajet;
}

export interface TrajetResponse {
  geographie?: {typeDeplacement: import('./geographie.model').TypeDeplacement; communeDepartLibelle?: string; communeDepart?: string; zoneDepart?: string; communeArriveeLibelle?: string; communeArrivee?: string; zoneArrivee?: string} | null;
  villeDepartLibelle?: string | null;
  villeArriveeLibelle?: string | null;
  villeDepart?: string | null;
  villeArrivee?: string | null;
  chauffeurId?: number;
  chauffeurNom?: string;
  placesRestantes?: number;
  placesMaximum?: number;
  agenceId?: number;
  id: number;
  vehiculeId: number;
  vehiculeNom: string;
  agenceNom: string;
  organisateurId: number;
  organisateurNom: string;
  date: string;
  heureDebut: string;
  heureFin: string;
  typeTrajet: TypeTrajet;
  statut: StatutTrajet;
  nbPassagersActuels: number;
  prixParPassager: number;
  dateConversionPublic: string | null;
  sanctionImputeeLe?: string | null;
  sanctionPayeeLe?: string | null;
}

export interface CreateTrajetRequest {
  geographie: import("./geographie.model").GeographieTrajet;
  villeDepart: string;
  villeArrivee: string;
  consentementFinancier: boolean;
  publicationAutomatiqueAutorisee: boolean;
  chauffeurId?: number;
  vehiculeId: number;
  trajetDate: string;
  trajetType: TypeTrajet;
}

export interface VilleOption { typeDeplacement?: import("./geographie.model").TypeDeplacement; code: string; libelle: string; nature?: string; groupe?: string; }
export interface RechercheTrajet { typeDeplacement?: string; depart?: string; arrivee?: string; date?: string; }
