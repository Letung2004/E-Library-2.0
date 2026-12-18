"use client";

import React, { useCallback, useEffect, useState } from "react";
import { BookOpen, Search, SlidersHorizontal, X } from "lucide-react";
import { toast } from "sonner";
import type { CategoryDto, DocumentDto, Page } from "@/types";
import { documentApi } from "@/services/document.api";
import { categoryApi } from "@/services/category.api";
import { DocumentCard } from "@/components/features/documents/document-card";
import { EmptyState } from "@/components/common/empty-state";
import { ErrorState } from "@/components/common/error-state";
import { Pagination } from "@/components/common/pagination";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Skeleton } from "@/components/ui/skeleton";
import { cn } from "@/lib/utils";

const PAGE_SIZE = 12;

export default function HomePage() {
  const [searchInput, setSearchInput] = useState("");
  const [appliedTitle, setAppliedTitle] = useState("");
  const [selectedCategoryId, setSelectedCategoryId] = useState<number | null>(
    null
  );
  const [page, setPage] = useState(0);

  const [categories, setCategories] = useState<CategoryDto[]>([]);
  const [categoriesLoading, setCategoriesLoading] = useState(true);

  const [docPage, setDocPage] = useState<Page<DocumentDto> | null>(null);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState<string | null>(null);

  const loadCategories = useCallback(async () => {
    setCategoriesLoading(true);
    try {
      const { data } = await categoryApi.getCategories();
      setCategories(data);
    } catch (error) {
      toast.error(
        error instanceof Error
          ? error.message
          : "Không thể tải danh sách danh mục"
      );
    } finally {
      setCategoriesLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadCategories();
  }, [loadCategories]);

  const fetchDocuments = useCallback(async () => {
    setLoading(true);
    setLoadError(null);
    try {
      if (selectedCategoryId !== null) {
        const data = await documentApi.getDocumentsByCategory(
          selectedCategoryId,
          appliedTitle,
          page,
          PAGE_SIZE
        );
        setDocPage(data);
      } else {
        const { data } = await documentApi.getDocuments({
          title: appliedTitle || undefined,
          page,
          size: PAGE_SIZE,
        });
        setDocPage(data);
      }
    } catch (error) {
      const msg =
        error instanceof Error
          ? error.message
          : "Không thể tải danh sách tài liệu. Vui lòng kiểm tra kết nối máy chủ.";
      setLoadError(msg);
      toast.error(msg);
      setDocPage(null);
    } finally {
      setLoading(false);
    }
  }, [appliedTitle, selectedCategoryId, page]);

  useEffect(() => {
    void fetchDocuments();
  }, [fetchDocuments]);

  const handleSearchSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    setPage(0);
    setAppliedTitle(searchInput.trim());
  };

  const handleCategorySelect = (categoryId: number | null) => {
    setSelectedCategoryId(categoryId);
    setPage(0);
  };

  const handleResetFilters = () => {
    setSearchInput("");
    setAppliedTitle("");
    setSelectedCategoryId(null);
    setPage(0);
  };

  const selectedCategoryName = categories.find(
    (c) => c.categoryId === selectedCategoryId
  )?.categoryName;

  const hasActiveFilters = Boolean(appliedTitle) || selectedCategoryId !== null;

  return (
    <div className="mx-auto max-w-7xl px-4 py-6 sm:px-6 sm:py-8 lg:px-8">
      {/* Hero / Search Header */}
      <section className="relative overflow-hidden rounded-2xl border border-indigo-200/60 bg-gradient-to-br from-indigo-600 via-indigo-700 to-slate-900 px-5 py-7 text-white shadow-md sm:px-9 sm:py-9">
        <div
          aria-hidden="true"
          className="pointer-events-none absolute -right-20 -top-24 h-64 w-64 rounded-full bg-indigo-400/20 blur-3xl"
        />
        <div className="relative z-10 max-w-3xl">
          <div className="inline-flex items-center gap-2 rounded-full border border-white/15 bg-white/10 px-3 py-1 text-xs font-medium text-indigo-50 backdrop-blur">
            <BookOpen className="h-3.5 w-3.5" />
            Thư viện Tài liệu Số E-Library 2.0
          </div>
          <h1 className="mt-3 text-2xl font-bold tracking-tight sm:text-3xl lg:text-4xl">
            Khám phá kho tri thức số mọi lúc, mọi nơi
          </h1>
          <p className="mt-2 max-w-2xl text-sm leading-relaxed text-indigo-100/90 sm:text-base">
            Tra cứu nhanh giáo trình, sách tham khảo và báo cáo học thuật; đọc
            trực tiếp PDF sắc nét và lưu giữ tài liệu yêu thích của bạn.
          </p>

          <form
            onSubmit={handleSearchSubmit}
            className="mt-5 flex flex-col gap-2.5 sm:flex-row"
          >
            <div className="relative flex-1">
              <Search className="pointer-events-none absolute left-3.5 top-1/2 h-4 w-4 -translate-y-1/2 text-slate-400" />
              <Input
                value={searchInput}
                onChange={(e) => setSearchInput(e.target.value)}
                placeholder="Nhập tiêu đề tài liệu (ví dụ: Java, Spring Boot, Kinh tế)..."
                className="h-11 border-0 bg-white pl-10 pr-10 text-foreground shadow-sm placeholder:text-slate-400"
              />
              {searchInput && (
                <button
                  type="button"
                  onClick={() => {
                    setSearchInput("");
                    if (appliedTitle) {
                      setAppliedTitle("");
                      setPage(0);
                    }
                  }}
                  className="absolute right-2.5 top-1/2 flex h-7 w-7 -translate-y-1/2 items-center justify-center rounded-full text-slate-400 transition-colors hover:bg-slate-100 hover:text-slate-700 cursor-pointer"
                  aria-label="Xóa từ khóa tìm kiếm"
                >
                  <X className="h-4 w-4" />
                </button>
              )}
            </div>
            <Button
              type="submit"
              size="lg"
              className="h-11 shrink-0 bg-white font-semibold text-indigo-700 shadow-sm hover:bg-indigo-50"
            >
              <Search className="h-4 w-4" />
              Tìm kiếm
            </Button>
          </form>
        </div>
      </section>

      {/* Category Filter Bar */}
      <section className="mt-6">
        <div className="mb-2.5 flex items-center justify-between gap-2">
          <div className="flex items-center gap-2 text-sm font-semibold text-foreground">
            <SlidersHorizontal className="h-4 w-4 text-primary" />
            <span>Lọc theo danh mục</span>
          </div>
          {hasActiveFilters && (
            <Button
              variant="ghost"
              size="sm"
              onClick={handleResetFilters}
              className="h-8 text-muted-foreground hover:text-foreground"
            >
              <X className="h-3.5 w-3.5" />
              Xóa bộ lọc
            </Button>
          )}
        </div>

        <div className="no-scrollbar flex gap-2 overflow-x-auto py-1">
          {categoriesLoading ? (
            Array.from({ length: 6 }).map((_, idx) => (
              <Skeleton key={idx} className="h-9 w-28 shrink-0 rounded-full" />
            ))
          ) : (
            <>
              <button
                type="button"
                onClick={() => handleCategorySelect(null)}
                aria-pressed={selectedCategoryId === null}
                className={cn(
                  "shrink-0 rounded-full border px-4 py-1.5 text-sm font-medium transition-all focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring cursor-pointer",
                  selectedCategoryId === null
                    ? "border-primary bg-primary text-primary-foreground shadow-sm ring-2 ring-primary/20"
                    : "border-border bg-white text-muted-foreground hover:border-indigo-200 hover:bg-indigo-50/50 hover:text-foreground"
                )}
              >
                Tất cả
              </button>
              {categories.map((category) => (
                <button
                  key={category.categoryId}
                  type="button"
                  onClick={() => handleCategorySelect(category.categoryId)}
                  aria-pressed={selectedCategoryId === category.categoryId}
                  className={cn(
                    "shrink-0 rounded-full border px-4 py-1.5 text-sm font-medium transition-all focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring cursor-pointer",
                    selectedCategoryId === category.categoryId
                      ? "border-primary bg-primary text-primary-foreground shadow-sm ring-2 ring-primary/20"
                      : "border-border bg-white text-muted-foreground hover:border-indigo-200 hover:bg-indigo-50/50 hover:text-foreground"
                  )}
                >
                  {category.categoryName}
                </button>
              ))}
            </>
          )}
        </div>
      </section>

      {/* Active filter summary */}
      <div className="mt-4 flex flex-wrap items-center justify-between gap-2">
        <p className="text-sm text-muted-foreground">
          {loading ? (
            "Đang tải danh sách tài liệu..."
          ) : (
            <>
              Hiển thị{" "}
              <span className="font-semibold text-foreground">
                {docPage?.totalElements ?? 0}
              </span>{" "}
              tài liệu
              {appliedTitle && (
                <>
                  {" "}
                  cho từ khóa{" "}
                  <span className="font-semibold text-foreground">
                    &ldquo;{appliedTitle}&rdquo;
                  </span>
                </>
              )}
              {selectedCategoryName && (
                <>
                  {" "}
                  trong danh mục{" "}
                  <span className="font-semibold text-primary">
                    {selectedCategoryName}
                  </span>
                </>
              )}
            </>
          )}
        </p>
      </div>

      {/* Document Grid */}
      <section className="mt-5">
        {loading ? (
          <div className="grid grid-cols-1 gap-6 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-4">
            {Array.from({ length: 8 }).map((_, idx) => (
              <div
                key={idx}
                className="overflow-hidden rounded-xl border border-border bg-white"
              >
                <Skeleton className="aspect-[4/3] w-full rounded-none" />
                <div className="space-y-3 p-4">
                  <Skeleton className="h-5 w-4/5" />
                  <Skeleton className="h-4 w-1/2" />
                  <div className="flex gap-2">
                    <Skeleton className="h-5 w-20 rounded-full" />
                    <Skeleton className="h-5 w-16 rounded-full" />
                  </div>
                  <Skeleton className="h-4 w-full" />
                </div>
              </div>
            ))}
          </div>
        ) : loadError ? (
          <ErrorState
            title="Không thể tải danh sách tài liệu"
            description={loadError}
            onRetry={() => {
              if (categories.length === 0) void loadCategories();
              void fetchDocuments();
            }}
            retrying={loading}
          />
        ) : docPage && docPage.content.length > 0 ? (
          <>
            <div className="grid grid-cols-1 gap-6 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-4">
              {docPage.content.map((doc) => (
                <DocumentCard key={doc.documentId} document={doc} />
              ))}
            </div>

            <div className="mt-6">
              <Pagination
                page={docPage.number}
                totalPages={docPage.totalPages}
                totalElements={docPage.totalElements}
                onPageChange={(nextPage) => {
                  setPage(nextPage);
                  window.scrollTo({ top: 0, behavior: "smooth" });
                }}
              />
            </div>
          </>
        ) : (
          <EmptyState
            icon={<BookOpen className="h-6 w-6" />}
            title="Không tìm thấy tài liệu phù hợp"
            description={
              hasActiveFilters
                ? "Hãy thử đổi từ khóa tìm kiếm hoặc chọn danh mục khác để xem thêm tài liệu."
                : "Thư viện hiện chưa có tài liệu nào được đăng tải."
            }
            action={
              hasActiveFilters ? (
                <Button variant="outline" onClick={handleResetFilters}>
                  Xem tất cả tài liệu
                </Button>
              ) : undefined
            }
          />
        )}
      </section>
    </div>
  );
}
