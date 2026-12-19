"use client";

import React, { useEffect, useRef, useState } from "react";
import {
  Download,
  ExternalLink,
  FileText,
  Loader2,
  Maximize2,
  Minimize2,
} from "lucide-react";
import {
  getDirectBackendViewUrl,
  getDocumentMediaKind,
  getDownloadUrl,
  getInlineViewUrl,
} from "@/lib/document-url";
import { Button } from "@/components/ui/button";
import { cn } from "@/lib/utils";

export interface PdfPageJump {
  page: number;
  nonce: number;
}

interface DocumentViewerProps {
  title: string;
  fileUrl: string | null;
  targetPage?: PdfPageJump | null;
}

export function DocumentViewer({
  title,
  fileUrl,
  targetPage,
}: DocumentViewerProps) {
  const inlineUrl = getInlineViewUrl(fileUrl);
  const directViewUrl = getDirectBackendViewUrl(fileUrl);
  const downloadUrl = getDownloadUrl(fileUrl);
  const mediaKind = getDocumentMediaKind(fileUrl);

  const pageNumber = targetPage?.page ?? 0;
  const pageNonce = targetPage?.nonce ?? 0;

  const iframeSrc =
    mediaKind === "pdf" && inlineUrl && pageNumber > 0
      ? `${inlineUrl}#page=${pageNumber}`
      : inlineUrl;

  const iframeKey = `${inlineUrl ?? "empty"}-${pageNumber}-${pageNonce}`;

  const containerRef = useRef<HTMLDivElement | null>(null);
  const [frameLoading, setFrameLoading] = useState(true);
  const [isExpanded, setIsExpanded] = useState(false);

  useEffect(() => {
    setFrameLoading(true);
  }, [inlineUrl, pageNumber, pageNonce]);

  useEffect(() => {
    const handleKeyDown = (e: KeyboardEvent) => {
      if (e.key === "Escape" && isExpanded) {
        setIsExpanded(false);
      }
    };
    const handleFullscreenChange = () => {
      if (!document.fullscreenElement) {
        setIsExpanded(false);
      }
    };
    window.addEventListener("keydown", handleKeyDown);
    document.addEventListener("fullscreenchange", handleFullscreenChange);
    return () => {
      window.removeEventListener("keydown", handleKeyDown);
      document.removeEventListener("fullscreenchange", handleFullscreenChange);
    };
  }, [isExpanded]);

  const handleToggleFullscreen = async () => {
    if (!isExpanded) {
      setIsExpanded(true);
      if (containerRef.current?.requestFullscreen) {
        try {
          await containerRef.current.requestFullscreen();
        } catch {
          // Fallback to CSS fixed fullscreen overlay already enabled by isExpanded
        }
      }
    } else {
      if (document.fullscreenElement) {
        try {
          await document.exitFullscreen();
        } catch {
          // Ignore exit error
        }
      }
      setIsExpanded(false);
    }
  };

  if (!inlineUrl) {
    return (
      <div className="flex flex-col items-center justify-center rounded-xl border border-dashed border-border bg-slate-50 px-6 py-12 text-center">
        <FileText className="mb-3 h-10 w-10 text-muted-foreground" />
        <p className="text-sm font-medium text-foreground">
          Tài liệu này chưa có tệp đính kèm để xem trực tiếp.
        </p>
      </div>
    );
  }

  const canPreviewInline = mediaKind === "pdf" || mediaKind === "image";

  return (
    <div
      ref={containerRef}
      className={cn(
        "flex flex-col overflow-hidden rounded-xl border border-border bg-white shadow-xs",
        isExpanded && "fixed inset-0 z-50 rounded-none border-0"
      )}
    >
      {/* Toolbar */}
      <div className="flex flex-wrap items-center justify-between gap-2 border-b border-border bg-slate-50/90 px-4 py-3">
        <div className="flex min-w-0 items-center gap-2 text-sm font-semibold text-foreground">
          <FileText className="h-4 w-4 shrink-0 text-primary" />
          <span className="truncate">Trình xem tài liệu trực tiếp</span>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          {canPreviewInline && (
            <Button
              type="button"
              variant="outline"
              size="sm"
              onClick={handleToggleFullscreen}
            >
              {isExpanded ? (
                <>
                  <Minimize2 className="h-3.5 w-3.5" />
                  Thu gọn
                </>
              ) : (
                <>
                  <Maximize2 className="h-3.5 w-3.5" />
                  Toàn màn hình
                </>
              )}
            </Button>
          )}
          {directViewUrl && (
            <Button variant="outline" size="sm" asChild>
              <a
                href={directViewUrl}
                target="_blank"
                rel="noopener noreferrer"
              >
                <ExternalLink className="h-3.5 w-3.5" />
                Mở tab mới
              </a>
            </Button>
          )}
          {downloadUrl && (
            <Button variant="secondary" size="sm" asChild>
              <a href={downloadUrl} download>
                <Download className="h-3.5 w-3.5" />
                Tải về
              </a>
            </Button>
          )}
        </div>
      </div>

      {/* Viewer Canvas */}
      {mediaKind === "pdf" ? (
        <div
          className={cn(
            "relative w-full bg-slate-100",
            isExpanded ? "flex-1" : "h-[78vh] min-h-[540px]"
          )}
        >
          {frameLoading && (
            <div className="pointer-events-none absolute inset-0 z-10 flex flex-col items-center justify-center gap-2 bg-slate-50/90 text-sm text-muted-foreground">
              <Loader2 className="h-6 w-6 animate-spin text-primary" />
              <span>Đang tải nội dung tài liệu...</span>
            </div>
          )}
          <iframe
            key={iframeKey}
            src={iframeSrc ?? undefined}
            title={`Xem tài liệu: ${title}`}
            onLoad={() => setFrameLoading(false)}
            className="h-full w-full border-0"
          />
        </div>
      ) : mediaKind === "image" ? (
        <div
          className={cn(
            "flex items-center justify-center overflow-auto bg-slate-100 p-4",
            isExpanded ? "flex-1" : "max-h-[78vh] min-h-[420px]"
          )}
        >
          <img
            src={inlineUrl}
            alt={title}
            className={cn(
              "rounded-lg object-contain shadow-xs",
              isExpanded ? "max-h-full max-w-full" : "max-h-[72vh]"
            )}
          />
        </div>
      ) : (
        <div className="flex flex-col items-center justify-center px-6 py-16 text-center">
          <FileText className="mb-3 h-12 w-12 text-indigo-400" />
          <h4 className="text-base font-semibold text-foreground">
            Định dạng tệp không hỗ trợ xem trực tiếp trên trình duyệt
          </h4>
          <p className="mt-1.5 max-w-md text-sm text-muted-foreground">
            Tệp Office (Word, Excel, PowerPoint) hoặc định dạng đặc biệt cần tải
            về máy để mở với đầy đủ định dạng.
          </p>
          {downloadUrl && (
            <Button className="mt-5" asChild>
              <a href={downloadUrl} download>
                <Download className="h-4 w-4" />
                Tải tài liệu về máy
              </a>
            </Button>
          )}
        </div>
      )}
    </div>
  );
}
