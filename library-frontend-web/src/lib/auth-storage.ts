import type { UserDto } from "@/types";

const TOKEN_KEY = "elibrary_access_token";
const USER_KEY = "elibrary_current_user";

export const AUTH_FORCE_LOGOUT_EVENT = "elibrary:force-logout";

export type ForceLogoutReason = "expired" | "restricted";

export interface ForceLogoutDetail {
  reason: ForceLogoutReason;
  message?: string;
}

const isBrowser = () => typeof window !== "undefined";

const VALID_ROLES: ReadonlySet<string> = new Set(["QUAN_TRI_VIEN", "DOC_GIA"]);
const VALID_STATUSES: ReadonlySet<string> = new Set([
  "ACTIVE",
  "INACTIVE",
  "BLOCKED",
]);

export function isValidUserDto(value: unknown): value is UserDto {
  if (!value || typeof value !== "object") return false;
  const candidate = value as Record<string, unknown>;
  return (
    typeof candidate.userId === "number" &&
    Number.isFinite(candidate.userId) &&
    typeof candidate.username === "string" &&
    candidate.username.trim().length > 0 &&
    typeof candidate.email === "string" &&
    (candidate.fullName === null || typeof candidate.fullName === "string") &&
    typeof candidate.role === "string" &&
    VALID_ROLES.has(candidate.role) &&
    typeof candidate.status === "string" &&
    VALID_STATUSES.has(candidate.status)
  );
}

export function getAccessToken(): string | null {
  if (!isBrowser()) return null;
  try {
    return window.localStorage.getItem(TOKEN_KEY);
  } catch {
    return null;
  }
}

export function setAccessToken(token: string): void {
  if (!isBrowser()) return;
  try {
    window.localStorage.setItem(TOKEN_KEY, token);
  } catch {
    // Ignore storage quota errors
  }
}

export function getCachedUser(): UserDto | null {
  if (!isBrowser()) return null;
  try {
    const raw = window.localStorage.getItem(USER_KEY);
    if (!raw) return null;
    const parsed: unknown = JSON.parse(raw);
    if (!isValidUserDto(parsed)) {
      window.localStorage.removeItem(USER_KEY);
      return null;
    }
    return parsed;
  } catch {
    try {
      window.localStorage.removeItem(USER_KEY);
    } catch {
      // Ignore storage errors
    }
    return null;
  }
}

export function setCachedUser(user: UserDto): void {
  if (!isBrowser()) return;
  try {
    window.localStorage.setItem(USER_KEY, JSON.stringify(user));
  } catch {
    // Ignore storage quota errors
  }
}

export function clearAuthStorage(): void {
  if (!isBrowser()) return;
  try {
    window.localStorage.removeItem(TOKEN_KEY);
    window.localStorage.removeItem(USER_KEY);
  } catch {
    // Ignore
  }
}

export function emitForceLogout(detail: ForceLogoutDetail): void {
  clearAuthStorage();
  if (!isBrowser()) return;
  window.dispatchEvent(
    new CustomEvent<ForceLogoutDetail>(AUTH_FORCE_LOGOUT_EVENT, { detail })
  );
}
