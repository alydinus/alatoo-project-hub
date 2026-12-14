import { describe, expect, it } from 'vitest';
import en from './en.json';
import ky from './ky.json';
import ru from './ru.json';
import { formatText } from './dictionaries';

const dictionaries = { ru, ky, en };

function placeholders(text: string): string[] {
  return [...text.matchAll(/\{(\w+)\}/g)].map((match) => match[1]).sort();
}

describe('translation files', () => {
  it('have identical keys', () => {
    const keys = Object.keys(ru).sort();
    expect(Object.keys(ky).sort()).toEqual(keys);
    expect(Object.keys(en).sort()).toEqual(keys);
  });

  it('have no empty values', () => {
    for (const [name, dictionary] of Object.entries(dictionaries)) {
      for (const [key, value] of Object.entries(dictionary)) {
        expect(value.trim(), `${name}:${key}`).not.toBe('');
      }
    }
  });

  it('use the same placeholders in every language', () => {
    for (const key of Object.keys(ru)) {
      expect(placeholders(ky[key as keyof typeof ky]), key).toEqual(placeholders(ru[key as keyof typeof ru]));
      expect(placeholders(en[key as keyof typeof en]), key).toEqual(placeholders(ru[key as keyof typeof ru]));
    }
  });

  it('fills named placeholders', () => {
    expect(formatText('Найдено: {total}', { total: 12 })).toBe('Найдено: 12');
    expect(formatText('Текст {missing}', {})).toBe('Текст {missing}');
  });
});
