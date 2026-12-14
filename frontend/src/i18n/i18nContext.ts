import { createContext } from 'react';
import type { Lang } from '../types';

export interface I18n {
  lang: Lang;
  setLang: (lang: Lang) => void;
  t: (key: string, params?: Record<string, string | number>) => string;
}

export const I18nContext = createContext<I18n | null>(null);
