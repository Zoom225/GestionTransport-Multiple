export const TRANSPORT_LOCALISATION = {
  devise: 'XOF', libelle: 'FCFA', prixPlace: 2500, fuseau: 'Africa/Abidjan',
} as const;

/** LocalDateTime de l’API : heure ivoirienne, même depuis un navigateur étranger. */
export function instantIvoirien(value: string): Date {
  return new Date(/^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}(?::\d{2}(?:\.\d+)?)?$/.test(value) ? `${value}Z` : value);
}
