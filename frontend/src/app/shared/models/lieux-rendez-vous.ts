import catalogue from '../data/lieux-rendez-vous.json';
import { PointTrajet } from './geographie.model';

export interface LieuReel {
  id: string;
  destination: string;
  ville: string;
  commune?: string;
  zone: string;
  nom: string;
  type: string;
  adresse?: string;
  latitude?: number;
  longitude?: number;
  source: string;
  verifieLe: string;
}

export const lieuxRendezVous: readonly LieuReel[] = catalogue;

export function lieuxDe(destination: string, commune?: string | null): readonly LieuReel[] {
  const code = destination === 'ABIDJAN' ? commune : destination;
  return lieuxRendezVous.filter((lieu) => lieu.destination === code);
}

function normaliser(texte: string): string {
  return texte.normalize('NFD').replace(/\p{M}/gu, '').toLowerCase();
}

export function rechercherLieux(
  lieux: readonly LieuReel[],
  recherche: string,
  zone: string,
): readonly LieuReel[] {
  const mots = normaliser(recherche).trim().split(/\s+/);
  return lieux.filter((lieu) => {
    const description = normaliser([lieu.nom, lieu.zone, lieu.commune, lieu.ville, lieu.type].join(' '));
    return (!zone || lieu.zone === zone) && mots.every((mot) => description.includes(mot));
  });
}

export function lieuVerifie(destination: string, point?: PointTrajet | null): LieuReel | undefined {
  if (!point?.lieu) return undefined;
  return lieuxDe(destination, point.communePrecision).find(
    (lieu) => lieu.zone === point.zone && lieu.nom === point.lieu,
  );
}

export function carteDuLieu(destination: string, point: PointTrajet | null): string | undefined {
  const source = lieuVerifie(destination, point)?.source;
  return source?.startsWith('https://www.openstreetmap.org/') ? source : undefined;
}
