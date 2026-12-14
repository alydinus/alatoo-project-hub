import type { Lang, Translation, Translations } from '../types';

const FALLBACK_ORDER: Lang[] = ['ru', 'en', 'ky'];

interface ShownText extends Translation {
  lang: Lang;
}

export function pickTranslation(translations: Translations, uiLang: Lang): ShownText | null {
  const order = [uiLang, ...FALLBACK_ORDER.filter((lang) => lang !== uiLang)];
  for (const lang of order) {
    const translation = translations[lang];
    if (translation) {
      return { lang, title: translation.title, abstract: translation.abstract };
    }
  }
  return null;
}
