import { useCallback, useEffect, useMemo, useState, type ReactNode } from 'react';
import { api } from '../api';
import type { Me, UserView } from '../types';
import { AuthContext, type Auth } from './authContext';

interface State {
  user: UserView | null;
  googleSignIn: boolean;
  loading: boolean;
}

function readMe(): Promise<Omit<State, 'loading'>> {
  return api.get<Me>('/api/me').then((me) => ({ user: me.user, googleSignIn: me.googleSignIn }));
}

export function AuthProvider({ children }: { children: ReactNode }) {
  const [state, setState] = useState<State>({ user: null, googleSignIn: false, loading: true });

  useEffect(() => {
    let active = true;
    void readMe()
      .catch(() => ({ user: null, googleSignIn: false }))
      .then((next) => {
        if (active) {
          setState({ ...next, loading: false });
        }
      });
    return () => {
      active = false;
    };
  }, []);

  const refresh = useCallback(
    () => readMe().then((next) => setState({ ...next, loading: false })),
    [],
  );

  const forget = useCallback(() => setState((current) => ({ ...current, user: null })), []);

  const value = useMemo<Auth>(
    () => ({ user: state.user, googleSignIn: state.googleSignIn, loading: state.loading, refresh, forget }),
    [state, refresh, forget],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}
