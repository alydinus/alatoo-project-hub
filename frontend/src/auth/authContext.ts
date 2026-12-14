import { createContext, useContext } from 'react';
import type { UserView } from '../types';

export interface Auth {
  user: UserView | null;
  googleSignIn: boolean;
  loading: boolean;
  refresh: () => Promise<void>;
  forget: () => void;
}

export const AuthContext = createContext<Auth | null>(null);

export function useAuth(): Auth {
  const value = useContext(AuthContext);
  if (value === null) {
    throw new Error('useAuth must be used inside AuthProvider');
  }
  return value;
}
