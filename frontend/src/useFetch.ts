import { useEffect, useState } from 'react';
import { api } from './api';

interface FetchResult<T> {
  loading: boolean;
  data?: T;
  error?: unknown;
}

interface Settled<T> {
  token: number;
  data?: T;
  error?: unknown;
}

export function useFetch<T>(url: string | null, token = 0): FetchResult<T> {
  const [settled, setSettled] = useState<Settled<T> | null>(null);
  const [scope, setScope] = useState(url);

  if (scope !== url) {
    setScope(url);
    setSettled(null);
  }

  useEffect(() => {
    if (url === null) {
      return;
    }
    let active = true;
    api.get<T>(url).then(
      (data) => {
        if (active) {
          setSettled({ token, data });
        }
      },
      (error: unknown) => {
        if (active) {
          setSettled({ token, error });
        }
      },
    );
    return () => {
      active = false;
    };
  }, [url, token]);

  if (url === null) {
    return { loading: false };
  }
  if (settled === null) {
    return { loading: true };
  }
  if (settled.token !== token) {
    return { loading: true, data: settled.data };
  }
  return { loading: false, data: settled.data, error: settled.error };
}
