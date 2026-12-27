import { fr } from '../../core/i18n/fr';
import type { TranslationKey } from '../../core/i18n/translations';

// Relie les messages métier connus aux traductions sans modifier le contrat HTTP.
const messages = new Map<string, TranslationKey>();
for (const key of Object.keys(fr) as TranslationKey[]) {
  const value = fr[key];
  if (key.startsWith('apiError.') && value) messages.set(value, key);
}

export interface ApiErrorResponse {
  status?: number;
  message?: string;
  errors?: Record<string, string>;
  timestamp?: string;
}

const isTechnicalHttpMessage = (message: string): boolean => {
  const normalized = message.trim().toLowerCase();
  return (
    normalized === 'bad request' ||
    normalized === 'forbidden' ||
    normalized === 'unauthorized' ||
    normalized === 'not found' ||
    normalized === 'internal server error' ||
    normalized.startsWith('http failure response')
  );
};

const toUserMessage = (value: unknown): string | null => {
  if (!value) {
    return null;
  }

  const message = String(value);
  return isTechnicalHttpMessage(message) ? null : message;
};

export const extractApiErrorMessage = (
  error: unknown,
  fallback = 'Une erreur est survenue.',
  translate?: (key: TranslationKey) => string,
): string => {
  if (!error) {
    return fallback;
  }

  const localize = (message: string): string => {
    const key = messages.get(message.trim());
    return key && translate ? translate(key) : message;
  };

  const candidate = error as any;

  if (translate) {
    if (candidate.status === 401 && !String(candidate.url ?? '').includes('/login')) {
      return translate('ui.sessionExpired');
    }
    if (candidate.status === 403) return translate('ui.accessDenied');
    if (candidate.status === 0) return translate('ui.networkError');
  }

  if (candidate?.error?.errors && typeof candidate.error.errors === 'object') {
    const firstFieldMessage = Object.values(candidate.error.errors)[0];
    const message = toUserMessage(firstFieldMessage);
    if (message) {
      return localize(message);
    }
  }

  const backendMessage = toUserMessage(candidate?.error?.message);
  if (backendMessage) {
    return localize(backendMessage);
  }

  const rootMessage = toUserMessage(candidate?.message);
  if (rootMessage) {
    return localize(rootMessage);
  }

  const stringError = typeof candidate?.error === 'string' ? toUserMessage(candidate.error) : null;
  if (stringError) {
    return localize(stringError);
  }

  if (candidate?.error && typeof candidate.error === 'object') {
    const errorObj = candidate.error as Record<string, unknown>;
    for (const key of ['message', 'msg', 'detail', 'description', 'reason', 'error']) {
      const message = toUserMessage(errorObj[key]);
      if (message) {
        return localize(message);
      }
    }
  }

  return fallback;
};
