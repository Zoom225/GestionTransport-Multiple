import { en } from './en';
import { fr } from './fr';
import type { Locale, TranslationKey } from './translation.types';

export type { Locale, TranslationKey, TranslationParams } from './translation.types';

export const TRANSLATIONS: Record<Locale, Partial<Record<TranslationKey, string>>> = { fr, en };
