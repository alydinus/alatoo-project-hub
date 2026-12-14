import { useState } from 'react';

export function useDraft(urlValue: string): [string, (value: string) => void] {
  const [draft, setDraft] = useState(urlValue);
  const [seen, setSeen] = useState(urlValue);
  if (seen !== urlValue) {
    setSeen(urlValue);
    setDraft(urlValue);
  }
  return [draft, setDraft];
}
