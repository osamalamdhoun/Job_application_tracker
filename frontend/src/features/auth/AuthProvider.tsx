import { createContext, useCallback, useContext, useEffect, useState } from 'react';
import type { ReactNode } from 'react';
import { api, getTokens, restoreSession, setSessionExpiredHandler, setTokens } from '../../api/client';
import type { LoginRequest, RegisterRequest, User } from '../../types';

type AuthContextValue = { user: User | null; loading: boolean; login: (input: LoginRequest) => Promise<void>; register: (input: RegisterRequest) => Promise<void>; logout: () => Promise<void> };
const AuthContext = createContext<AuthContextValue | null>(null);
export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<User | null>(null);
  const [loading, setLoading] = useState(true);
  useEffect(() => { let active = true; setSessionExpiredHandler(() => setUser(null));
    void (async () => { try { if (await restoreSession()) { const profile = await api.me(); if (active) setUser(profile); } } catch { setTokens(null); } finally { if (active) setLoading(false); } })();
    return () => { active = false; setSessionExpiredHandler(); };
  }, []);
  const complete = async (action: Promise<Awaited<ReturnType<typeof api.login>>>) => {
    const response = await action; setTokens(response);
    try { setUser(await api.me()); } catch (error) { setTokens(null); throw error; }
  };
  const login = (input: LoginRequest) => complete(api.login(input));
  const register = (input: RegisterRequest) => complete(api.register(input));
  const logout = useCallback(async () => {
    const refreshToken = getTokens()?.refreshToken; setTokens(null); setUser(null);
    if (refreshToken) { try { await api.logout(refreshToken); } catch { /* Local session is already cleared. */ } }
  }, []);
  return <AuthContext.Provider value={{ user, loading, login, register, logout }}>{children}</AuthContext.Provider>;
}
export function useAuth() { const value = useContext(AuthContext); if (!value) throw new Error('useAuth must be used within AuthProvider'); return value; }
