import type { ApiResponse, ErrorResponse, ValidationErrorResponse } from "@/types";
import {
  clearAuthStorage,
  emitForceLogout,
  getAccessToken,
} from "./auth-storage";
import { parseFileNameFromDisposition } from "./utils";

const DEFAULT_API_URL = "http://localhost:8080/api";

export function getApiBaseUrl(): string {
  const raw = process.env.NEXT_PUBLIC_API_URL || DEFAULT_API_URL;
  return raw.replace(/\/+$/, "");
}

export class ApiError extends Error {
  public readonly status: number;
  public readonly error: string;
  public readonly path?: string;
  public readonly fieldErrors?: Record<string, string>;

  constructor(params: {
    status: number;
    error: string;
    message: string;
    path?: string;
    fieldErrors?: Record<string, string>;
  }) {
    super(params.message);
    this.name = "ApiError";
    this.status = params.status;
    this.error = params.error;
    this.path = params.path;
    this.fieldErrors = params.fieldErrors;
  }
}

export interface ApiResult<T> {
  data: T;
  message: string | null;
}

type QueryValue = string | number | boolean | null | undefined;

interface RequestOptions {
  method?: "GET" | "POST" | "PUT" | "PATCH" | "DELETE";
  body?: unknown;
  query?: Record<string, QueryValue>;
  isMultipart?: boolean;
  skipAuthRedirect?: boolean;
  signal?: AbortSignal;
}

function buildUrl(path: string, query?: Record<string, QueryValue>): string {
  const normalizedPath = path.startsWith("/") ? path : `/${path}`;
  const url = new URL(`${getApiBaseUrl()}${normalizedPath}`);
  if (query) {
    Object.entries(query).forEach(([key, value]) => {
      if (value !== undefined && value !== null && value !== "") {
        url.searchParams.set(key, String(value));
      }
    });
  }
  return url.toString();
}

function isAuthEndpoint(path: string): boolean {
  return path.startsWith("/auth/login") || path.startsWith("/auth/register");
}

async function parseErrorResponse(response: Response): Promise<{
  parsed: Partial<ErrorResponse & ValidationErrorResponse> | null;
  hasJsonBody: boolean;
}> {
  const contentType = response.headers.get("content-type") || "";
  if (!contentType.includes("application/json")) {
    return { parsed: null, hasJsonBody: false };
  }
  try {
    const json = (await response.json()) as Partial<
      ErrorResponse & ValidationErrorResponse
    >;
    return { parsed: json, hasJsonBody: true };
  } catch {
    return { parsed: null, hasJsonBody: false };
  }
}

function handleAuthFailureIfNeeded(
  response: Response,
  path: string,
  hadToken: boolean,
  parsed: Partial<ErrorResponse> | null,
  hasJsonBody: boolean,
  skipAuthRedirect?: boolean
): void {
  if (skipAuthRedirect || isAuthEndpoint(path)) {
    return;
  }

  if (response.status === 401) {
    emitForceLogout({
      reason: "expired",
      message:
        parsed?.message || "Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại.",
    });
    return;
  }

  if (response.status === 403) {
    const isAccountRestricted = parsed?.error === "Account Restricted";
    // Spring Security returns 403 with empty body when JWT is rejected or user was blocked/deactivated
    const isFilterRejectedSession = hadToken && !hasJsonBody;

    if (isAccountRestricted || isFilterRejectedSession) {
      clearAuthStorage();
      emitForceLogout({
        reason: "restricted",
        message:
          parsed?.message ||
          "Tài khoản đã bị khóa hoặc phiên đăng nhập không còn hợp lệ.",
      });
    }
  }
}

async function requestInternal<T>(
  path: string,
  options: RequestOptions = {}
): Promise<ApiResult<T>> {
  const {
    method = "GET",
    body,
    query,
    isMultipart = false,
    skipAuthRedirect = false,
    signal,
  } = options;

  const token = getAccessToken();
  const headers: Record<string, string> = {
    Accept: "application/json",
  };

  if (token) {
    headers["Authorization"] = `Bearer ${token}`;
  }

  let fetchBody: BodyInit | undefined;
  if (body !== undefined) {
    if (isMultipart && body instanceof FormData) {
      fetchBody = body;
    } else {
      headers["Content-Type"] = "application/json";
      fetchBody = JSON.stringify(body);
    }
  }

  let response: Response;
  try {
    response = await fetch(buildUrl(path, query), {
      method,
      headers,
      body: fetchBody,
      signal,
    });
  } catch {
    throw new ApiError({
      status: 0,
      error: "Network Error",
      message:
        "Không thể kết nối đến máy chủ. Vui lòng kiểm tra kết nối mạng hoặc trạng thái Backend.",
      path,
    });
  }

  if (!response.ok) {
    const { parsed, hasJsonBody } = await parseErrorResponse(response);
    handleAuthFailureIfNeeded(
      response,
      path,
      Boolean(token),
      parsed,
      hasJsonBody,
      skipAuthRedirect
    );

    const fallbackMessage =
      response.status === 401
        ? "Phiên đăng nhập không hợp lệ hoặc đã hết hạn."
        : response.status === 403
          ? "Bạn không có quyền thực hiện thao tác này."
          : response.status === 404
            ? "Không tìm thấy dữ liệu yêu cầu."
            : response.status === 409
              ? "Dữ liệu bị xung đột hoặc đã tồn tại."
              : response.status === 413
                ? "Tệp tải lên vượt quá kích thước cho phép (tối đa 100MB)."
                : "Đã xảy ra lỗi khi xử lý yêu cầu.";

    throw new ApiError({
      status: parsed?.status ?? response.status,
      error: parsed?.error ?? response.statusText ?? "Request Failed",
      message: parsed?.message ?? fallbackMessage,
      path: parsed?.path ?? path,
      fieldErrors: parsed?.fieldErrors,
    });
  }

  if (response.status === 204) {
    return { data: undefined as T, message: null };
  }

  const envelope = (await response.json()) as ApiResponse<T>;
  return {
    data: envelope.data,
    message: envelope.message ?? null,
  };
}

export async function downloadBlob(
  path: string,
  fallbackFileName: string,
  query?: Record<string, QueryValue>
): Promise<string> {
  const token = getAccessToken();
  const headers: Record<string, string> = {};
  if (token) {
    headers["Authorization"] = `Bearer ${token}`;
  }

  let response: Response;
  try {
    response = await fetch(buildUrl(path, query), {
      method: "GET",
      headers,
    });
  } catch {
    throw new ApiError({
      status: 0,
      error: "Network Error",
      message: "Không thể kết nối đến máy chủ để tải tệp.",
      path,
    });
  }

  if (!response.ok) {
    const { parsed, hasJsonBody } = await parseErrorResponse(response);
    handleAuthFailureIfNeeded(
      response,
      path,
      Boolean(token),
      parsed,
      hasJsonBody
    );
    throw new ApiError({
      status: parsed?.status ?? response.status,
      error: parsed?.error ?? "Download Failed",
      message: parsed?.message ?? "Không thể xuất tệp báo cáo.",
      path,
    });
  }

  const blob = await response.blob();
  const disposition = response.headers.get("content-disposition");
  const fileName = parseFileNameFromDisposition(disposition, fallbackFileName);

  const objectUrl = window.URL.createObjectURL(blob);
  const anchor = document.createElement("a");
  anchor.href = objectUrl;
  anchor.download = fileName;
  document.body.appendChild(anchor);
  anchor.click();
  anchor.remove();
  window.URL.revokeObjectURL(objectUrl);

  return fileName;
}

export const apiClient = {
  get: <T>(
    path: string,
    query?: Record<string, QueryValue>,
    options?: Pick<RequestOptions, "skipAuthRedirect" | "signal">
  ) => requestInternal<T>(path, { method: "GET", query, ...options }),

  post: <T>(
    path: string,
    body?: unknown,
    options?: Pick<RequestOptions, "skipAuthRedirect" | "query">
  ) => requestInternal<T>(path, { method: "POST", body, ...options }),

  put: <T>(
    path: string,
    body?: unknown,
    options?: Pick<RequestOptions, "skipAuthRedirect" | "query">
  ) => requestInternal<T>(path, { method: "PUT", body, ...options }),

  delete: <T = void>(
    path: string,
    options?: Pick<RequestOptions, "skipAuthRedirect" | "query">
  ) => requestInternal<T>(path, { method: "DELETE", ...options }),

  postMultipart: <T>(path: string, formData: FormData) =>
    requestInternal<T>(path, {
      method: "POST",
      body: formData,
      isMultipart: true,
    }),

  downloadBlob,
};
