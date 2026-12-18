"use client";

import React from "react";
import { ChevronLeft, ChevronRight } from "lucide-react";
import { Button } from "@/components/ui/button";

interface PaginationProps {
  page: number; // 0-indexed
  totalPages: number;
  totalElements?: number;
  onPageChange: (nextPage: number) => void;
}

export function Pagination({
  page,
  totalPages,
  totalElements,
  onPageChange,
}: PaginationProps) {
  if (totalPages <= 1) return null;

  const getVisiblePages = (): (number | "ellipsis")[] => {
    if (totalPages <= 7) {
      return Array.from({ length: totalPages }, (_, i) => i);
    }
    const pages: (number | "ellipsis")[] = [0];
    const start = Math.max(1, page - 1);
    const end = Math.min(totalPages - 2, page + 1);

    if (start > 1) pages.push("ellipsis");
    for (let i = start; i <= end; i += 1) {
      pages.push(i);
    }
    if (end < totalPages - 2) pages.push("ellipsis");
    pages.push(totalPages - 1);
    return pages;
  };

  return (
    <div className="flex flex-col items-center justify-between gap-3 sm:flex-row pt-4">
      <p className="text-sm text-muted-foreground">
        Trang <span className="font-medium text-foreground">{page + 1}</span> /{" "}
        <span className="font-medium text-foreground">{totalPages}</span>
        {typeof totalElements === "number" && (
          <>
            {" "}
            &middot; Tổng{" "}
            <span className="font-medium text-foreground">{totalElements}</span>{" "}
            mục
          </>
        )}
      </p>

      <div className="flex items-center gap-1.5">
        <Button
          variant="outline"
          size="sm"
          disabled={page <= 0}
          onClick={() => onPageChange(page - 1)}
        >
          <ChevronLeft className="h-4 w-4" />
          Trước
        </Button>

        <div className="hidden sm:flex items-center gap-1">
          {getVisiblePages().map((item, index) =>
            item === "ellipsis" ? (
              <span
                key={`ellipsis-${index}`}
                className="px-2 text-sm text-muted-foreground"
              >
                ...
              </span>
            ) : (
              <Button
                key={item}
                variant={item === page ? "default" : "outline"}
                size="sm"
                className="min-w-[2.25rem]"
                onClick={() => onPageChange(item)}
              >
                {item + 1}
              </Button>
            )
          )}
        </div>

        <Button
          variant="outline"
          size="sm"
          disabled={page >= totalPages - 1}
          onClick={() => onPageChange(page + 1)}
        >
          Sau
          <ChevronRight className="h-4 w-4" />
        </Button>
      </div>
    </div>
  );
}
