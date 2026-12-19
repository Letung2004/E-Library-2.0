import { NextRequest, NextResponse } from "next/server";

const BACKEND_API_URL = (
  process.env.NEXT_PUBLIC_API_URL || "http://localhost:8080/api"
).replace(/\/+$/, "");

const SAFE_INLINE_MIMES: ReadonlySet<string> = new Set([
  "application/pdf",
  "image/png",
  "image/jpeg",
  "image/webp",
  "image/gif",
]);

export async function GET(
  request: NextRequest,
  context: { params: Promise<{ fileName: string }> }
) {
  const { fileName } = await context.params;
  if (!fileName || fileName.includes("..") || fileName.includes("/") || fileName.includes("\\")) {
    return NextResponse.json(
      { message: "Tên tệp không hợp lệ" },
      { status: 400 }
    );
  }

  const upstreamUrl = `${BACKEND_API_URL}/documents/view/${encodeURIComponent(fileName)}`;
  const forwardHeaders: Record<string, string> = {};
  const rangeHeader = request.headers.get("range");
  if (rangeHeader) {
    forwardHeaders["Range"] = rangeHeader;
  }

  try {
    const upstreamResponse = await fetch(upstreamUrl, {
      method: "GET",
      headers: forwardHeaders,
      cache: "no-store",
    });

    if (!upstreamResponse.ok && upstreamResponse.status !== 206) {
      return NextResponse.json(
        { message: "Không thể tải tệp từ máy chủ" },
        { status: upstreamResponse.status }
      );
    }

    const responseHeaders = new Headers();
    const rawContentType =
      upstreamResponse.headers.get("content-type") || "application/octet-stream";
    const normalizedMime = rawContentType.split(";")[0].trim().toLowerCase();
    const isSafeInline = SAFE_INLINE_MIMES.has(normalizedMime);

    responseHeaders.set(
      "Content-Type",
      isSafeInline ? normalizedMime : "application/octet-stream"
    );
    responseHeaders.set(
      "Content-Disposition",
      isSafeInline
        ? "inline"
        : `attachment; filename*=UTF-8''${encodeURIComponent(fileName)}`
    );
    responseHeaders.set("X-Content-Type-Options", "nosniff");

    if (!isSafeInline || normalizedMime.startsWith("image/")) {
      responseHeaders.set("Content-Security-Policy", "sandbox");
    } else {
      // Chặn thực thi script cho PDF inline nhưng không bật sandbox opaque origin làm hỏng trình xem PDF mặc định
      responseHeaders.set(
        "Content-Security-Policy",
        "default-src 'none'; img-src 'self' data:; style-src 'unsafe-inline'; object-src 'self'"
      );
    }

    const passThroughHeaders = [
      "content-length",
      "content-range",
      "accept-ranges",
      "etag",
      "last-modified",
    ];
    for (const headerName of passThroughHeaders) {
      const value = upstreamResponse.headers.get(headerName);
      if (value) {
        responseHeaders.set(headerName, value);
      }
    }

    return new NextResponse(upstreamResponse.body, {
      status: upstreamResponse.status,
      headers: responseHeaders,
    });
  } catch {
    return NextResponse.json(
      { message: "Không thể kết nối đến máy chủ tài liệu" },
      { status: 502 }
    );
  }
}
