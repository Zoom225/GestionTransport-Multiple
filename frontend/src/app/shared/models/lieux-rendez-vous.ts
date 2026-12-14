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

export function lieuxDe(
  catalogue: readonly LieuReel[], destination: string, commune?: string | null,
): readonly LieuReel[] {
  const code = destination === 'ABIDJAN' ? commune : destination;
  return catalogue.filter((lieu) => lieu.destination === code);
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

export function lieuVerifie(
  catalogue: readonly LieuReel[], destination: string, point?: PointTrajet | null,
): LieuReel | undefined {
  if (!point?.lieu) return undefined;
  return lieuxDe(catalogue, destination, point.communePrecision).find(
    (lieu) => lieu.zone === point.zone && lieu.nom === point.lieu,
  );
}

export function carteDuLieu(
  catalogue: readonly LieuReel[], destination: string, point: PointTrajet | null,
): string | undefined {
  const source = lieuVerifie(catalogue, destination, point)?.source;
  return source?.startsWith('https://www.openstreetmap.org/') ? source : undefined;
}
