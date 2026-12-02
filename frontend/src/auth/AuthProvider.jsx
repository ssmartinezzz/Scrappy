import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';

import * as authSession from '../lib/authSession';

const AuthContext = createContext(null);

function deriveState(snapshot, failureReason) {
  const roles = snapshot.identity?.roles || [];
  return {
    status: snapshot.authenticated ? 'authenticated' : 'anonymous',
    identity: snapshot.identity,
    isAdmin: roles.includes('ADMIN'),
    failureReason: snapshot.authenticated ? null : failureReason,
  };
}

export function AuthProvider({ children }) {
  const [state, setState] = useState({
    status: 'booting',
    identity: null,
    isAdmin: false,
    failureReason: null,
  });

  useEffect(() => {
    let cancelled = false;
    let booted = false;

    const unsubscribe = authSession.subscribe(snapshot => {
      if (!booted || cancelled) return;
      setState(deriveState(snapshot, authSession.getLastFailureReason()));
    });

    const settle = () => {
      booted = true;
      if (cancelled) return;
      setState(deriveState(authSession.getSnapshot(), authSession.getLastFailureReason()));
    };
    authSession.bootstrap().then(settle, settle);

    return () => {
      cancelled = true;
      unsubscribe();
    };
  }, []);

  const logout = useCallback(() => authSession.logout(), []);

  const value = useMemo(
    () => ({ ...state, authenticated: state.status === 'authenticated', logout }),
    [state, logout],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth must be used within an AuthProvider');
  return ctx;
}
