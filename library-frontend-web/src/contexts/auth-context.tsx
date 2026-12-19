"use client";

import React, {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useRef,
  useState,
} from "react";
import { usePathname, useRouter } from "next/navigation";
import { toast } from "sonner";
import type { LoginRequest, UserDto } from "@/types";
import { authApi } from "@/services/auth.api";
import { userApi } from "@/services/user.api";
import { ApiError } from "@/lib/api-client";
import {
  AUTH_FORCE_LOGOUT_EVENT,
  clearAuthStorage,
  type ForceLogoutDetail,
  getAccessToken,
  getCachedUser,
  setAccessToken,
  setCachedUser,
} from "@/lib/auth-storage";

interface AuthContextValue {
  user: UserDto | null;
  token: string | null;
  isLoading: boolean;
  isAuthenticated: boolean;
  isAdmin: boolean;
  favoriteIds: Set<number>;
  login: (credentials: LoginRequest) => Promise<UserDto>;
  logout: (showToast?: boolean) => void;
  refreshUser: () => Promise<UserDto | null>;
  refreshFavorites: () => Promise<void>;
  toggleFavorite: (documentId: number) => Promise<boolean>;
  isFavorited: (documentId: number) => boolean;
}

const AuthContext = createContext<AuthContextValue | undefined>(undefined);

export function AuthProvider({ children }: { children: React.ReactNode }) {
  const router = useRouter();
  const pathname = usePathname();
  const pathnameRef = useRef(pathname);
  const [user, setUser] = useState<UserDto | null>(null);
  const [token, setToken] = useState<string | null>(null);
  const [isServerVerified, setIsServerVerified] = useState(false);
  const [isLoading, setIsLoading] = useState(true);
  const [favoriteIds, setFavoriteIds] = useState<Set<number>>(new Set());
  const forceLogoutHandledRef = useRef(false);

  useEffect(() => {
    pathnameRef.current = pathname;
  }, [pathname]);

  const refreshFavorites = useCallback(async () => {
    try {
      const { data } = await userApi.getMyFavorites();
      setFavoriteIds(new Set(data.map((doc) => doc.documentId)));
    } catch {
      // Ignore silent favorite refresh error
    }
  }, []);

  const refreshUser = useCallback(async (): Promise<UserDto | null> => {
    const currentToken = getAccessToken();
    if (!currentToken) {
      setUser(null);
      setToken(null);
      setIsServerVerified(false);
      setFavoriteIds(new Set());
      return null;
    }

    try {
      const { data } = await userApi.getMe(true);
      setUser(data);
      setToken(currentToken);
      setIsServerVerified(true);
      setCachedUser(data);
      return data;
    } catch (error) {
      setIsServerVerified(false);
      if (
        error instanceof ApiError &&
        (error.status === 401 || error.status === 403)
      ) {
        clearAuthStorage();
        setUser(null);
        setToken(null);
        setFavoriteIds(new Set());
      }
      return null;
    }
  }, []);

  // Hydrate auth state on initial mount
  useEffect(() => {
    let active = true;
    const init = async () => {
      const storedToken = getAccessToken();
      if (!storedToken) {
        if (active) setIsLoading(false);
        return;
      }

      const cached = getCachedUser();
      if (cached && active) {
        setUser(cached);
        setToken(storedToken);
      }

      const freshUser = await refreshUser();
      if (freshUser && active) {
        await refreshFavorites();
      }
      if (active) {
        setIsLoading(false);
      }
    };

    void init();
    return () => {
      active = false;
    };
  }, [refreshUser, refreshFavorites]);

  // Listen to global 401 / blocked-account 403 events from api-client
  useEffect(() => {
    const handleForceLogout = (event: Event) => {
      if (forceLogoutHandledRef.current) return;
      forceLogoutHandledRef.current = true;

      const customEvent = event as CustomEvent<ForceLogoutDetail>;
      const reason = customEvent.detail?.reason || "expired";
      const message =
        customEvent.detail?.message ||
        "Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại.";

      clearAuthStorage();
      setUser(null);
      setToken(null);
      setIsServerVerified(false);
      setFavoriteIds(new Set());
      toast.error(message);

      const currentPath = pathnameRef.current;
      const redirectParam =
        currentPath &&
        !currentPath.startsWith("/login") &&
        !currentPath.startsWith("/register")
          ? `&redirect=${encodeURIComponent(currentPath)}`
          : "";
      router.replace(`/login?reason=${reason}${redirectParam}`);

      window.setTimeout(() => {
        forceLogoutHandledRef.current = false;
      }, 1500);
    };

    window.addEventListener(AUTH_FORCE_LOGOUT_EVENT, handleForceLogout);
    return () => {
      window.removeEventListener(AUTH_FORCE_LOGOUT_EVENT, handleForceLogout);
    };
  }, [router]);

  const login = useCallback(
    async (credentials: LoginRequest): Promise<UserDto> => {
      const { data: authData } = await authApi.login(credentials);
      setAccessToken(authData.accessToken);
      setToken(authData.accessToken);

      let resolvedUser: UserDto;
      try {
        const { data: profile } = await userApi.getMe(true);
        resolvedUser = profile;
        setIsServerVerified(true);
        setCachedUser(profile);
      } catch {
        setIsServerVerified(false);
        resolvedUser = {
          userId: 0,
          username: authData.username,
          email: authData.email,
          fullName: null,
          role: authData.role,
          status: "ACTIVE",
        };
      }

      setUser(resolvedUser);
      await refreshFavorites();
      return resolvedUser;
    },
    [refreshFavorites]
  );

  const logout = useCallback(
    (showToast = true) => {
      clearAuthStorage();
      setUser(null);
      setToken(null);
      setIsServerVerified(false);
      setFavoriteIds(new Set());
      if (showToast) {
        toast.success("Đã đăng xuất thành công");
      }
      router.push("/");
    },
    [router]
  );

  const isFavorited = useCallback(
    (documentId: number) => favoriteIds.has(documentId),
    [favoriteIds]
  );

  const toggleFavorite = useCallback(
    async (documentId: number): Promise<boolean> => {
      if (!user) {
        toast.info("Vui lòng đăng nhập để lưu tài liệu yêu thích");
        const redirectParam =
          pathname &&
          !pathname.startsWith("/login") &&
          !pathname.startsWith("/register")
            ? `?redirect=${encodeURIComponent(pathname)}`
            : "";
        router.push(`/login${redirectParam}`);
        return false;
      }

      const currentlyFavorited = favoriteIds.has(documentId);
      // Optimistic update
      setFavoriteIds((prev) => {
        const next = new Set(prev);
        if (currentlyFavorited) {
          next.delete(documentId);
        } else {
          next.add(documentId);
        }
        return next;
      });

      try {
        if (currentlyFavorited) {
          const res = await userApi.removeFavorite(documentId);
          toast.success(res.message || "Đã xóa khỏi danh sách yêu thích");
          return false;
        } else {
          const res = await userApi.addFavorite(documentId);
          toast.success(res.message || "Đã thêm vào danh sách yêu thích");
          return true;
        }
      } catch (error) {
        // Rollback optimistic update
        setFavoriteIds((prev) => {
          const next = new Set(prev);
          if (currentlyFavorited) {
            next.add(documentId);
          } else {
            next.delete(documentId);
          }
          return next;
        });
        const msg =
          error instanceof Error
            ? error.message
            : "Không thể cập nhật trạng thái yêu thích";
        toast.error(msg);
        return currentlyFavorited;
      }
    },
    [user, favoriteIds, router, pathname]
  );

  const value = useMemo<AuthContextValue>(
    () => ({
      user,
      token,
      isLoading,
      isAuthenticated: Boolean(user && token),
      isAdmin: isServerVerified && user?.role === "QUAN_TRI_VIEN",
      favoriteIds,
      login,
      logout,
      refreshUser,
      refreshFavorites,
      toggleFavorite,
      isFavorited,
    }),
    [
      user,
      token,
      isServerVerified,
      isLoading,
      favoriteIds,
      login,
      logout,
      refreshUser,
      refreshFavorites,
      toggleFavorite,
      isFavorited,
    ]
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error("useAuth must be used within an AuthProvider");
  }
  return ctx;
}
