import { useCallback, useEffect, useMemo, useState, type ReactNode } from 'react';
import type { Lang } from '../types';
import { I18nContext, type I18n } from './i18nContext';
import { dictionaries, formatText, LANG_STORAGE_KEY, readStoredLang } from './dictionaries';

export function I18nProvider({ children }: { children: ReactNode }) {
  const [lang, setLangState] = useState<Lang>(readStoredLang);

  useEffect(() => {
    document.documentElement.lang = lang;
  }, [lang]);

  const setLang = useCallback((next: Lang) => {
    localStorage.setItem(LANG_STORAGE_KEY, next);
    setLangState(next);
  }, []);

  const value = useMemo<I18n>(
    () => ({
      lang,
      setLang,
      t: (key, params) => formatText(dictionaries[lang][key] ?? key, params),
    }),
    [lang, setLang],
  );

  return <I18nContext.Provider value={value}>{children}</I18nContext.Provider>;
}
