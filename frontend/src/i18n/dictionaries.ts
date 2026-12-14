import en from './en.json';
import ky from './ky.json';
import ru from './ru.json';
import type { Lang } from '../types';

type Dictionary = Record<string, string>;

export const dictionaries: Record<Lang, Dictionary> = { ru, ky, en };

export const LANG_STORAGE_KEY = 'hub.lang';

export function readStoredLang(): Lang {
  const stored = localStorage.getItem(LANG_STORAGE_KEY);
  return stored === 'ru' || stored === 'ky' || stored === 'en' ? stored : 'ru';
}

export function formatText(template: string, params?: Record<string, string | number>): string {
  if (!params) {
    return template;
  }
  return template.replace(/\{(\w+)\}/g, (match, name: string) =>
    name in params ? String(params[name]) : match,
  );
}
