import { getApiBaseUrl } from "./api-client";

export type DocumentMediaKind = "pdf" | "image" | "text" | "office" | "other";

export function extractFileNameFromUrl(url?: string | null): string | null {
  if (!url) return null;
  const trimmed = url.trim();
  if (!trimmed) return null;

  try {
    const parsed = new URL(trimmed, "http://localhost");
    const segments = parsed.pathname.split("/").filter(Boolean);
    const lastSegment = segments[segments.length - 1];
    return lastSegment ? decodeURIComponent(lastSegment) : null;
  } catch {
    const segments = trimmed.split("/").filter(Boolean);
    return segments[segments.length - 1] ?? null;
  }
}

/**
 * URL proxy cùng origin (/api/documents/view/{fileName}) giúp nhúng PDF/ảnh vào iframe/img
 * không bị chặn bởi X-Frame-Options: DENY từ Spring Security.
 */
export function getInlineViewUrl(urlOrFileName?: string | null): string | null {
  const fileName = extractFileNameFromUrl(urlOrFileName);
  if (!fileName) return null;
  return `/api/documents/view/${encodeURIComponent(fileName)}`;
}

/**
 * URL xem trực tiếp trên Backend (dùng cho nút "Mở trong tab mới").
 */
export function getDirectBackendViewUrl(
  urlOrFileName?: string | null
): string | null {
  const fileName = extractFileNameFromUrl(urlOrFileName);
  if (!fileName) return null;
  return `${getApiBaseUrl()}/documents/view/${encodeURIComponent(fileName)}`;
}

/**
 * URL tải file đính kèm từ Backend (/api/documents/download/{fileName}).
 */
export function getDownloadUrl(urlOrFileName?: string | null): string | null {
  const fileName = extractFileNameFromUrl(urlOrFileName);
  if (!fileName) return null;
  return `${getApiBaseUrl()}/documents/download/${encodeURIComponent(fileName)}`;
}

/**
 * URL hiển thị ảnh bìa (chuyển qua view proxy để có MIME image/* thay vì attachment).
 */
export function getCoverImageUrl(
  coverImageUrl?: string | null
): string | null {
  return getInlineViewUrl(coverImageUrl);
}

export function getDocumentMediaKind(
  urlOrFileName?: string | null
): DocumentMediaKind {
  const fileName = extractFileNameFromUrl(urlOrFileName);
  if (!fileName) return "other";
  const ext = fileName.split(".").pop()?.toLowerCase() ?? "";

  if (ext === "pdf") return "pdf";
  if (["jpg", "jpeg", "png", "gif", "webp"].includes(ext)) return "image";
  if (["txt", "html", "htm"].includes(ext)) return "text";
  if (["doc", "docx", "xls", "xlsx", "ppt", "pptx"].includes(ext)) {
    return "office";
  }
  return "other";
}
