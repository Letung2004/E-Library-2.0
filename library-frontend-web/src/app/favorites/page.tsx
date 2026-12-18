"use client";

import React, { useCallback, useEffect, useState } from "react";
import Link from "next/link";
import { Heart, Search } from "lucide-react";
import { toast } from "sonner";
import type { DocumentDto } from "@/types";
import { userApi } from "@/services/user.api";
import { AuthGuard } from "@/components/layout/auth-guard";
import { DocumentCard } from "@/components/features/documents/document-card";
import { EmptyState } from "@/components/common/empty-state";
import { ErrorState } from "@/components/common/error-state";
import { Button } from "@/components/ui/button";
import { Skeleton } from "@/components/ui/skeleton";

function FavoritesContent() {
  const [documents, setDocuments] = useState<DocumentDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState<string | null>(null);

  const loadFavorites = useCallback(async () => {
    setLoading(true);
    setLoadError(null);
    try {
      const { data } = await userApi.getMyFavorites();
      setDocuments(data);
    } catch (error) {
      const msg =
        error instanceof Error
          ? error.message
          : "Không thể tải danh sách tài liệu yêu thích";
      setLoadError(msg);
      toast.error(msg);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadFavorites();
  }, [loadFavorites]);

  const handleFavoriteChanged = (documentId: number, favorited: boolean) => {
    if (!favorited) {
      setDocuments((prev) =>
        prev.filter((doc) => doc.documentId !== documentId)
      );
    }
  };

  return (
    <div className="mx-auto max-w-7xl px-4 py-8 sm:px-6 lg:px-8">
      <div className="mb-7 flex flex-col justify-between gap-3 sm:flex-row sm:items-center">
        <div>
          <h1 className="flex items-center gap-2.5 text-2xl font-bold tracking-tight text-foreground">
            <Heart className="h-6 w-6 fill-rose-500 text-rose-500" />
            Tài liệu yêu thích
          </h1>
          <p className="mt-1 text-sm text-muted-foreground">
            Các tài liệu bạn đã lưu để tiện tra cứu và đọc lại nhanh chóng.
          </p>
        </div>

        {!loading && documents.length > 0 && (
          <p className="text-sm text-muted-foreground">
            Đang lưu{" "}
            <span className="font-semibold text-foreground">
              {documents.length}
            </span>{" "}
            tài liệu
          </p>
        )}
      </div>

      {loading ? (
        <div className="grid grid-cols-1 gap-6 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-4">
          {Array.from({ length: 4 }).map((_, idx) => (
            <div
              key={idx}
              className="overflow-hidden rounded-xl border border-border bg-white"
            >
              <Skeleton className="aspect-[4/3] w-full rounded-none" />
              <div className="space-y-3 p-4">
                <Skeleton className="h-5 w-4/5" />
                <Skeleton className="h-4 w-1/2" />
                <Skeleton className="h-4 w-full" />
              </div>
            </div>
          ))}
        </div>
      ) : loadError ? (
        <ErrorState
          title="Không thể tải danh sách yêu thích"
          description={loadError}
          onRetry={loadFavorites}
          retrying={loading}
          secondaryAction={
            <Button variant="outline" asChild>
              <Link href="/">Về trang chủ</Link>
            </Button>
          }
        />
      ) : documents.length > 0 ? (
        <div className="grid grid-cols-1 gap-6 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-4">
          {documents.map((doc) => (
            <DocumentCard
              key={doc.documentId}
              document={doc}
              onFavoriteChanged={handleFavoriteChanged}
            />
          ))}
        </div>
      ) : (
        <EmptyState
          icon={<Heart className="h-6 w-6" />}
          title="Bạn chưa lưu tài liệu yêu thích nào"
          description="Nhấn biểu tượng trái tim trên bất kỳ tài liệu nào trong thư viện để thêm vào danh sách này."
          action={
            <Button asChild>
              <Link href="/">
                <Search className="h-4 w-4" />
                Khám phá thư viện
              </Link>
            </Button>
          }
        />
      )}
    </div>
  );
}

export default function FavoritesPage() {
  return (
    <AuthGuard>
      <FavoritesContent />
    </AuthGuard>
  );
}
