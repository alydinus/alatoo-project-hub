import { describe, expect, it } from 'vitest';
import { pickTranslation } from './text';

const title = (text: string) => ({ title: text, abstract: `${text} abstract` });

describe('pickTranslation', () => {
  it('shows the interface language when the project has it', () => {
    const shown = pickTranslation({ ky: title('К'), en: title('E') }, 'ky');
    expect(shown?.lang).toBe('ky');
    expect(shown?.title).toBe('К');
  });

  it('falls back to ru, then en, then ky', () => {
    expect(pickTranslation({ ky: title('К'), en: title('E') }, 'ru')?.lang).toBe('en');
    expect(pickTranslation({ ky: title('К') }, 'ru')?.lang).toBe('ky');
    expect(pickTranslation({ ru: title('Р'), ky: title('К') }, 'en')?.lang).toBe('ru');
  });

  it('returns null when there is no translation', () => {
    expect(pickTranslation({}, 'ru')).toBeNull();
  });
});
