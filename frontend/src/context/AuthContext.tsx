import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useState,
  type ReactNode,
} from 'react';
import { apiClient, ApiError, setUnauthorizedHandler } from '@/lib/apiClient';
import { clearCsrfToken, fetchCsrfToken } from '@/lib/csrf';
import { queryClient } from '@/lib/queryClient';
import type { CurrentProfile, LoginRequest } from '@/types/api';

interface AuthContextValue {
  user: CurrentProfile | null;
  isLoading: boolean;
  isAuthenticated: boolean;
  sessionExpired: boolean;
  clearSessionExpired: () => void;
  login: (credentials: LoginRequest) => Promise<CurrentProfile>;
  logout: () => Promise<void>;
  refreshProfile: () => Promise<void>;
  hasPermission: (permission: string) => boolean;
}

const AuthContext = createContext<AuthContextValue | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<CurrentProfile | null>(null);
  const [isLoading, setIsLoading] = useState(true);
  const [sessionExpired, setSessionExpired] = useState(false);

  const clearSessionExpired = useCallback(() => {
    setSessionExpired(false);
  }, []);

  const refreshProfile = useCallback(async () => {
    try {
      const profile = await apiClient.get<CurrentProfile>('/api/v1/auth/me');
      setUser(profile);
    } catch (error) {
      if (error instanceof ApiError && error.status === 401) {
        setUser(null);
      } else {
        setUser(null);
      }
    }
  }, []);

  // Register centralized 401 / expired-session handler
  useEffect(() => {
    setUnauthorizedHandler(() => {
      setUser(null);
      setSessionExpired(true);
      clearCsrfToken();
      queryClient.clear();
    });
    return () => {
      setUnauthorizedHandler(null);
    };
  }, []);

  // Resolve current session on initial mount / page refresh
  useEffect(() => {
    let active = true;
    (async () => {
      try {
        await fetchCsrfToken();
      } catch {
        // CSRF fetch failure will surface on next mutating request
      }
      try {
        const profile = await apiClient.get<CurrentProfile>('/api/v1/auth/me');
        if (active) setUser(profile);
      } catch {
        if (active) setUser(null);
      } finally {
        if (active) setIsLoading(false);
      }
    })();
    return () => {
      active = false;
    };
  }, []);

  const login = useCallback(async (credentials: LoginRequest) => {
    setSessionExpired(false);
    await fetchCsrfToken(true);
    await apiClient.post<CurrentProfile>('/api/v1/auth/login', credentials);
    // Explicitly retrieve the current user profile after login
    const profile = await apiClient.get<CurrentProfile>('/api/v1/auth/me');
    setUser(profile);
    await fetchCsrfToken(true).catch(() => undefined);
    return profile;
  }, []);

  const logout = useCallback(async () => {
    try {
      await apiClient.post<void>('/api/v1/auth/logout');
    } finally {
      setUser(null);
      setSessionExpired(false);
      clearCsrfToken();
      queryClient.clear();
      await fetchCsrfToken(true).catch(() => undefined);
    }
  }, []);

  const hasPermission = useCallback(
    (permission: string) => {
      if (!user) return false;
      return user.permissions.includes(permission);
    },
    [user],
  );

  const value = useMemo<AuthContextValue>(
    () => ({
      user,
      isLoading,
      isAuthenticated: user !== null,
      sessionExpired,
      clearSessionExpired,
      login,
      logout,
      refreshProfile,
      hasPermission,
    }),
    [user, isLoading, sessionExpired, clearSessionExpired, login, logout, refreshProfile, hasPermission],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error('useAuth must be used within an AuthProvider');
  }
  return ctx;
}
