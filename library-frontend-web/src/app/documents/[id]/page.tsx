"use client";

import React, { useCallback, useEffect, useRef, useState } from "react";
import Link from "next/link";
import { useParams } from "next/navigation";
import {
  ArrowLeft,
  BookOpen,
  Calendar,
  Columns2,
  Download,
  Eye,
  FileText,
  Heart,
  Sparkles,
  Tag,
  User as UserIcon,
} from "lucide-react";
import { toast } from "sonner";
import type { DocumentDto } from "@/types";
import { documentApi } from "@/services/document.api";
import { ApiError } from "@/lib/api-client";
import { useAuth } from "@/contexts/auth-context";
import {
  getCoverImageUrl,
  getDocumentMediaKind,
  getDownloadUrl,
} from "@/lib/document-url";
import { DocumentAiChatPanel } from "@/components/features/documents/document-ai-chat";
import {
  DocumentViewer,
  type PdfPageJump,
} from "@/components/features/documents/document-viewer";
import { EmptyState } from "@/components/common/empty-state";
import { ErrorState } from "@/components/common/error-state";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent } from "@/components/ui/card";
import { Skeleton } from "@/components/ui/skeleton";
import { cn, formatNumber } from "@/lib/utils";

export default function DocumentDetailPage() {
  const params = useParams<{ id: string }>();
  const documentId = Number(params.id);

  const { isFavorited, toggleFavorite } = useAuth();
  const [document, setDocument] = useState<DocumentDto | null>(null);
  const [loading, setLoading] = useState(true);
  const [notFound, setNotFound] = useState(false);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [imgError, setImgError] = useState(false);
  const [togglingFav, setTogglingFav] = useState(false);
  const [rightPaneMode, setRightPaneMode] = useState<"viewer" | "ai" | "split">(
    "viewer"
  );
  const [targetPage, setTargetPage] = useState<PdfPageJump | null>(null);

  const viewerRef = useRef<HTMLDivElement | null>(null);

  const loadDocument = useCallback(async () => {
    if (!documentId || Number.isNaN(documentId)) {
      setNotFound(true);
      setLoadError(null);
      setLoading(false);
      return;
    }

    setLoading(true);
    setNotFound(false);
    setLoadError(null);
    setImgError(false);
    setTargetPage(null);

    try {
      const { data } = await documentApi.getDocumentById(documentId);
      setDocument(data);
    } catch (error) {
      if (error instanceof ApiError && error.status === 404) {
        setNotFound(true);
      } else {
        const msg =
          error instanceof Error
            ? error.message
            : "Không thể tải thông tin tài liệu. Vui lòng thử lại.";
        setLoadError(msg);
        toast.error(msg);
      }
      setDocument(null);
    } finally {
      setLoading(false);
    }
  }, [documentId]);

  useEffect(() => {
    void loadDocument();
  }, [loadDocument]);

  const handleToggleFavorite = async () => {
    if (!document || togglingFav) return;
    const wasFavorited = isFavorited(document.documentId);
    setTogglingFav(true);
    const nextState = await toggleFavorite(document.documentId);
    if (nextState !== wasFavorited) {
      setDocument((prev) =>
        prev
          ? {
              ...prev,
              favoriteCount: Math.max(
                0,
                prev.favoriteCount + (nextState ? 1 : -1)
              ),
            }
          : prev
      );
    }
    setTogglingFav(false);
  };

  const handleScrollToViewer = () => {
    viewerRef.current?.scrollIntoView({ behavior: "smooth", block: "start" });
  };

  const handleOpenAiChat = () => {
    setRightPaneMode((prev) => (prev === "ai" ? "split" : "ai"));
    viewerRef.current?.scrollIntoView({ behavior: "smooth", block: "start" });
  };

  const handleSelectCitationPage = (pageNumber: number) => {
    setTargetPage((prev) => ({
      page: pageNumber,
      nonce: (prev?.nonce ?? 0) + 1,
    }));
    const isBelowSm =
      typeof window !== "undefined" && window.innerWidth < 640;
    if (isBelowSm) {
      setRightPaneMode("viewer");
    } else if (rightPaneMode === "ai") {
      setRightPaneMode("split");
    }
    viewerRef.current?.scrollIntoView({ behavior: "smooth", block: "start" });
  };

  if (loading) {
    return (
      <div className="mx-auto max-w-7xl px-4 py-6 sm:px-6 sm:py-8 lg:px-8">
        <Skeleton className="mb-5 h-5 w-44" />
        <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
          <div className="space-y-4 lg:col-span-4">
            <Skeleton className="aspect-[4/3] w-full rounded-xl" />
            <Skeleton className="h-8 w-4/5" />
            <Skeleton className="h-24 w-full rounded-xl" />
            <Skeleton className="h-11 w-full" />
          </div>
          <div className="lg:col-span-8">
            <Skeleton className="h-[72vh] min-h-[520px] w-full rounded-xl" />
          </div>
        </div>
      </div>
    );
  }

  if (loadError) {
    return (
      <div className="mx-auto max-w-4xl px-4 py-12 sm:px-6 lg:px-8">
        <ErrorState
          title="Không thể tải thông tin tài liệu"
          description={loadError}
          onRetry={loadDocument}
          retrying={loading}
          secondaryAction={
            <Button variant="outline" asChild>
              <Link href="/">Quay về thư viện</Link>
            </Button>
          }
        />
      </div>
    );
  }

  if (notFound || !document) {
    return (
      <div className="mx-auto max-w-4xl px-4 py-12 sm:px-6 lg:px-8">
        <EmptyState
          icon={<BookOpen className="h-6 w-6" />}
          title="Không tìm thấy tài liệu"
          description="Tài liệu bạn đang tìm có thể đã bị xóa hoặc đường dẫn không hợp lệ."
          action={
            <Button asChild>
              <Link href="/">Quay về thư viện</Link>
            </Button>
          }
        />
      </div>
    );
  }

  const coverUrl = getCoverImageUrl(document.coverImageUrl);
  const downloadUrl = getDownloadUrl(document.fileUrl);
  const isPdfFile = getDocumentMediaKind(document.fileUrl) === "pdf";
  const favorited = isFavorited(document.documentId);

  return (
    <div className="mx-auto max-w-7xl px-4 py-6 sm:px-6 sm:py-8 lg:px-8">
      {/* Breadcrumb */}
      <div className="mb-5">
        <Link
          href="/"
          className="inline-flex items-center gap-1.5 text-sm font-medium text-muted-foreground transition-colors hover:text-primary"
        >
          <ArrowLeft className="h-4 w-4" />
          Quay lại danh sách tài liệu
        </Link>
      </div>

      {/* Responsive 2-Column Layout: Left Metadata & Actions, Right Embedded Viewer */}
      <div className="grid grid-cols-1 items-start gap-6 lg:grid-cols-12">
        {/* Left Column: Cover + Metadata + Actions */}
        <Card className="overflow-hidden lg:sticky lg:top-20 lg:col-span-4">
          <CardContent className="p-5 sm:p-6">
            {/* Cover Preview */}
            <div className="relative aspect-[16/10] w-full overflow-hidden rounded-xl border border-border bg-gradient-to-br from-indigo-50 via-white to-indigo-100/70">
              {coverUrl && !imgError ? (
                <img
                  src={coverUrl}
                  alt={document.title}
                  className="h-full w-full object-cover"
                  onError={() => setImgError(true)}
                />
              ) : (
                <div className="relative flex h-full w-full flex-col items-center justify-center gap-2 p-5 text-center">
                  <div
                    aria-hidden="true"
                    className="absolute inset-y-0 left-0 w-2 bg-gradient-to-b from-indigo-500 to-indigo-700 opacity-85"
                  />
                  <div className="flex h-12 w-12 items-center justify-center rounded-xl bg-white text-indigo-600 shadow-xs ring-1 ring-indigo-100">
                    <BookOpen className="h-6 w-6 stroke-[1.6]" />
                  </div>
                  <span className="text-xs font-medium text-indigo-700/85">
                    Tài liệu số E-Library
                  </span>
                </div>
              )}
            </div>

            {/* Title */}
            <h1 className="mt-4 text-xl font-bold leading-snug tracking-tight text-foreground sm:text-2xl">
              {document.title}
            </h1>

            {/* Meta info */}
            <div className="mt-3.5 space-y-2 text-sm text-muted-foreground">
              <div className="flex items-center gap-2">
                <UserIcon className="h-4 w-4 shrink-0 text-primary" />
                <span className="truncate">
                  <strong className="font-medium text-foreground">
                    Tác giả:
                  </strong>{" "}
                  {document.author || "Chưa cập nhật"}
                </span>
              </div>

              <div className="flex flex-wrap items-center gap-x-5 gap-y-1.5">
                {document.publishYear && (
                  <span className="inline-flex items-center gap-1.5">
                    <Calendar className="h-4 w-4 text-primary" />
                    <strong className="font-medium text-foreground">
                      Năm:
                    </strong>{" "}
                    {document.publishYear}
                  </span>
                )}

                <span className="inline-flex items-center gap-1.5">
                  <Heart
                    className={cn(
                      "h-4 w-4",
                      favorited
                        ? "fill-rose-500 text-rose-500"
                        : "text-rose-400"
                    )}
                  />
                  <strong className="font-medium text-foreground">
                    {formatNumber(document.favoriteCount)}
                  </strong>{" "}
                  lượt yêu thích
                </span>
              </div>
            </div>

            {/* Categories */}
            {document.categories && document.categories.length > 0 && (
              <div className="mt-4 flex flex-wrap items-center gap-1.5">
                <Tag className="h-3.5 w-3.5 text-muted-foreground" />
                {document.categories.map((cat) => (
                  <Badge key={cat.categoryId} variant="accent">
                    {cat.categoryName}
                  </Badge>
                ))}
              </div>
            )}

            {/* Action Buttons */}
            <div className="mt-5 flex flex-col gap-2.5">
              <Button
                size="default"
                onClick={handleScrollToViewer}
                className="w-full lg:hidden"
              >
                <Eye className="h-4 w-4" />
                Đọc trực tiếp ngay
              </Button>

              <div className="grid grid-cols-1 gap-2 sm:grid-cols-2 lg:grid-cols-1">
                {downloadUrl && (
                  <Button size="default" asChild className="w-full">
                    <a href={downloadUrl} download>
                      <Download className="h-4 w-4" />
                      Tải tài liệu về máy
                    </a>
                  </Button>
                )}

                <Button
                  variant={favorited ? "secondary" : "outline"}
                  size="default"
                  disabled={togglingFav}
                  onClick={handleToggleFavorite}
                  className={cn(
                    "w-full",
                    favorited &&
                      "border-rose-200 bg-rose-50 text-rose-600 hover:bg-rose-100"
                  )}
                >
                  <Heart
                    className={cn("h-4 w-4", favorited && "fill-current")}
                  />
                  {favorited ? "Bỏ yêu thích" : "Thêm vào yêu thích"}
                </Button>
              </div>

              {isPdfFile && (
                <Button
                  type="button"
                  variant={rightPaneMode !== "viewer" ? "secondary" : "outline"}
                  size="default"
                  onClick={handleOpenAiChat}
                  className={cn(
                    "w-full border-indigo-200 text-indigo-700 hover:bg-indigo-50",
                    rightPaneMode !== "viewer" && "bg-indigo-50"
                  )}
                >
                  <Sparkles className="h-4 w-4" />
                  Hỏi đáp AI với tài liệu
                </Button>
              )}
            </div>

            {/* Description */}
            <div className="mt-5 rounded-xl border border-border/60 bg-slate-50/80 p-4">
              <h2 className="text-xs font-semibold uppercase tracking-wider text-muted-foreground">
                Mô tả tài liệu
              </h2>
              <p className="mt-2 whitespace-pre-line text-sm leading-relaxed text-foreground">
                {document.description?.trim() ||
                  "Tài liệu này chưa có mô tả chi tiết."}
              </p>
            </div>
          </CardContent>
        </Card>

        {/* Right Column: Spacious Embedded Document Viewer + AI RAG Panel */}
        <div ref={viewerRef} className="scroll-mt-20 space-y-4 lg:col-span-8">
          {isPdfFile && (
            <div className="flex flex-wrap items-center justify-between gap-2 rounded-xl border border-border bg-white px-3 py-2 shadow-xs">
              <div className="flex items-center gap-1.5">
                <Button
                  type="button"
                  size="sm"
                  variant={rightPaneMode === "viewer" ? "default" : "ghost"}
                  onClick={() => setRightPaneMode("viewer")}
                >
                  <FileText className="h-3.5 w-3.5" />
                  Trình xem PDF
                </Button>
                <Button
                  type="button"
                  size="sm"
                  variant={rightPaneMode === "ai" ? "default" : "ghost"}
                  onClick={() => setRightPaneMode("ai")}
                >
                  <Sparkles className="h-3.5 w-3.5" />
                  Hỏi đáp AI
                </Button>
                <Button
                  type="button"
                  size="sm"
                  variant={rightPaneMode === "split" ? "default" : "ghost"}
                  onClick={() => setRightPaneMode("split")}
                  className="hidden sm:inline-flex"
                >
                  <Columns2 className="h-3.5 w-3.5" />
                  Xem song song
                </Button>
              </div>

              {targetPage && (
                <span className="text-xs font-medium text-indigo-600">
                  Đang mở trích dẫn tại Trang {targetPage.page}
                </span>
              )}
            </div>
          )}

          <div
            className={cn(
              "grid grid-cols-1 gap-4",
              isPdfFile && rightPaneMode === "split" && "xl:grid-cols-12"
            )}
          >
            {(rightPaneMode === "viewer" ||
              rightPaneMode === "split" ||
              !isPdfFile) && (
              <div
                className={cn(
                  isPdfFile && rightPaneMode === "split" && "xl:col-span-7"
                )}
              >
                <DocumentViewer
                  title={document.title}
                  fileUrl={document.fileUrl}
                  targetPage={targetPage}
                />
              </div>
            )}

            {isPdfFile && (
              <div
                className={cn(
                  rightPaneMode === "viewer" && "hidden",
                  rightPaneMode === "split" && "xl:col-span-5"
                )}
              >
                <DocumentAiChatPanel
                  documentId={document.documentId}
                  documentTitle={document.title}
                  isPdfFile={isPdfFile}
                  onSelectPage={handleSelectCitationPage}
                />
              </div>
            )}
          </div>
        </div>
      </div>
    </div>
  );
}
