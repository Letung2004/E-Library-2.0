"use client";

import React, { useState } from "react";
import Link from "next/link";
import { BookOpen, Calendar, Heart, User as UserIcon } from "lucide-react";
import type { DocumentDto } from "@/types";
import { useAuth } from "@/contexts/auth-context";
import { getCoverImageUrl } from "@/lib/document-url";
import { Badge } from "@/components/ui/badge";
import { cn, formatNumber } from "@/lib/utils";

interface DocumentCardProps {
  document: DocumentDto;
  onFavoriteChanged?: (documentId: number, favorited: boolean) => void;
}

export function DocumentCard({
  document,
  onFavoriteChanged,
}: DocumentCardProps) {
  const { isFavorited, toggleFavorite } = useAuth();
  const [imgError, setImgError] = useState(false);
  const [favoriteDelta, setFavoriteDelta] = useState(0);
  const [toggling, setToggling] = useState(false);

  const coverUrl = getCoverImageUrl(document.coverImageUrl);
  const favorited = isFavorited(document.documentId);
  const displayedCount = Math.max(0, document.favoriteCount + favoriteDelta);

  const handleToggleFavorite = async (e: React.MouseEvent) => {
    e.preventDefault();
    e.stopPropagation();
    if (toggling) return;

    const wasFavorited = favorited;
    setToggling(true);
    const nextState = await toggleFavorite(document.documentId);
    if (nextState !== wasFavorited) {
      setFavoriteDelta((d) => d + (nextState ? 1 : -1));
      onFavoriteChanged?.(document.documentId, nextState);
    }
    setToggling(false);
  };

  return (
    <Link
      href={`/documents/${document.documentId}`}
      className="group flex h-full flex-col overflow-hidden rounded-xl border border-border bg-white shadow-xs transition-all duration-200 hover:-translate-y-1 hover:border-indigo-300/80 hover:shadow-lg focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring"
    >
      {/* Cover */}
      <div className="relative aspect-[4/3] w-full overflow-hidden bg-gradient-to-br from-indigo-50 via-slate-50 to-sky-50">
        {coverUrl && !imgError ? (
          <img
            src={coverUrl}
            alt={document.title}
            className="h-full w-full object-cover transition-transform duration-300 group-hover:scale-105"
            onError={() => setImgError(true)}
          />
        ) : (
          <div className="relative flex h-full w-full flex-col items-center justify-center gap-2.5 overflow-hidden bg-gradient-to-br from-indigo-50 via-white to-indigo-100/70 p-5 text-center">
            <div
              aria-hidden="true"
              className="absolute inset-y-0 left-0 w-2 bg-gradient-to-b from-indigo-500 to-indigo-700 opacity-85"
            />
            <div className="flex h-12 w-12 items-center justify-center rounded-xl bg-white text-indigo-600 shadow-xs ring-1 ring-indigo-100 transition-transform duration-200 group-hover:scale-105">
              <BookOpen className="h-6 w-6 stroke-[1.6]" />
            </div>
            <span className="text-xs font-medium tracking-wide text-indigo-700/85">
              Tài liệu số E-Library
            </span>
          </div>
        )}

        {/* Quick Favorite Button */}
        <button
          type="button"
          onClick={handleToggleFavorite}
          disabled={toggling}
          aria-label={favorited ? "Bỏ yêu thích" : "Thêm vào yêu thích"}
          className={cn(
            "absolute right-2.5 top-2.5 flex h-9 w-9 items-center justify-center rounded-full border bg-white/90 shadow-xs backdrop-blur transition-colors cursor-pointer",
            favorited
              ? "border-rose-200 text-rose-500 hover:bg-rose-50"
              : "border-border text-slate-500 hover:bg-white hover:text-rose-500"
          )}
        >
          <Heart className={cn("h-4 w-4", favorited && "fill-current")} />
        </button>

        {/* Publish Year Badge */}
        {document.publishYear && (
          <span className="absolute bottom-2.5 left-2.5 inline-flex items-center gap-1 rounded-md bg-slate-900/75 px-2 py-0.5 text-xs font-medium text-white backdrop-blur">
            <Calendar className="h-3 w-3" />
            {document.publishYear}
          </span>
        )}
      </div>

      {/* Content */}
      <div className="flex flex-1 flex-col p-4">
        <h3 className="line-clamp-2 min-h-[2.75rem] text-[15px] font-semibold leading-snug text-foreground transition-colors group-hover:text-primary">
          {document.title}
        </h3>

        <div className="mt-1.5 flex items-center gap-1.5 text-xs text-muted-foreground">
          <UserIcon className="h-3.5 w-3.5 shrink-0 text-slate-400" />
          <span className="truncate">
            {document.author || "Chưa cập nhật tác giả"}
          </span>
        </div>

        {/* Categories */}
        {document.categories && document.categories.length > 0 && (
          <div className="mt-3 flex flex-wrap gap-1.5">
            {document.categories.slice(0, 2).map((cat) => (
              <Badge
                key={cat.categoryId}
                variant="accent"
                className="max-w-[140px] truncate font-medium"
              >
                {cat.categoryName}
              </Badge>
            ))}
            {document.categories.length > 2 && (
              <Badge variant="secondary" className="font-medium">
                +{document.categories.length - 2}
              </Badge>
            )}
          </div>
        )}

        {/* Footer */}
        <div className="mt-auto flex items-center justify-between border-t border-border/80 pt-3 text-xs text-muted-foreground">
          <span className="inline-flex items-center gap-1 font-medium">
            <Heart
              className={cn(
                "h-3.5 w-3.5",
                favorited ? "fill-rose-500 text-rose-500" : "text-slate-400"
              )}
            />
            {formatNumber(displayedCount)} yêu thích
          </span>
          <span className="font-semibold text-primary group-hover:underline">
            Xem chi tiết &rarr;
          </span>
        </div>
      </div>
    </Link>
  );
}
