"use client";

import React, { useCallback, useEffect, useState } from "react";
import Link from "next/link";
import {
  BookOpen,
  ExternalLink,
  Heart,
  Pencil,
  Plus,
  Search,
  Trash2,
  X,
} from "lucide-react";
import { toast } from "sonner";
import type { CategoryDto, DocumentDto, Page } from "@/types";
import { documentApi } from "@/services/document.api";
import { categoryApi } from "@/services/category.api";
import { getCoverImageUrl } from "@/lib/document-url";
import { DocumentFormModal } from "@/components/features/admin/document-form-modal";
import { EmptyState } from "@/components/common/empty-state";
import { ErrorState } from "@/components/common/error-state";
import { Pagination } from "@/components/common/pagination";
import {
  AlertDialog,
  AlertDialogAction,
  AlertDialogCancel,
  AlertDialogContent,
  AlertDialogDescription,
  AlertDialogFooter,
  AlertDialogHeader,
  AlertDialogTitle,
} from "@/components/ui/alert-dialog";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { Skeleton } from "@/components/ui/skeleton";
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from "@/components/ui/table";

const PAGE_SIZE = 10;

export default function AdminDocumentsPage() {
  const [searchInput, setSearchInput] = useState("");
  const [appliedTitle, setAppliedTitle] = useState("");
  const [page, setPage] = useState(0);

  const [docPage, setDocPage] = useState<Page<DocumentDto> | null>(null);
  const [categories, setCategories] = useState<CategoryDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [brokenThumbs, setBrokenThumbs] = useState<Record<number, boolean>>({});

  const [modalOpen, setModalOpen] = useState(false);
  const [editingDoc, setEditingDoc] = useState<DocumentDto | null>(null);

  const [deletingDoc, setDeletingDoc] = useState<DocumentDto | null>(null);
  const [deleting, setDeleting] = useState(false);

  const loadDocuments = useCallback(async () => {
    setLoading(true);
    setLoadError(null);
    try {
      const { data } = await documentApi.getDocuments({
        title: appliedTitle || undefined,
        page,
        size: PAGE_SIZE,
      });
      setDocPage(data);
    } catch (error) {
      const msg =
        error instanceof Error
          ? error.message
          : "Không thể tải danh sách tài liệu";
      setLoadError(msg);
      toast.error(msg);
    } finally {
      setLoading(false);
    }
  }, [appliedTitle, page]);

  useEffect(() => {
    void loadDocuments();
  }, [loadDocuments]);

  useEffect(() => {
    categoryApi
      .getCategories()
      .then((res) => setCategories(res.data))
      .catch(() => {});
  }, []);

  const handleSearch = (e: React.FormEvent) => {
    e.preventDefault();
    setPage(0);
    setAppliedTitle(searchInput.trim());
  };

  const handleOpenCreate = () => {
    setEditingDoc(null);
    setModalOpen(true);
  };

  const handleOpenEdit = (doc: DocumentDto) => {
    setEditingDoc(doc);
    setModalOpen(true);
  };

  const handleConfirmDelete = async () => {
    if (!deletingDoc) return;
    setDeleting(true);
    try {
      const res = await documentApi.deleteDocument(deletingDoc.documentId);
      toast.success(res.message || "Tài liệu đã được xóa thành công");
      setDeletingDoc(null);
      await loadDocuments();
    } catch (error) {
      toast.error(
        error instanceof Error ? error.message : "Không thể xóa tài liệu"
      );
    } finally {
      setDeleting(false);
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-center">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-foreground">
            Quản lý tài liệu
          </h1>
          <p className="mt-1 text-sm text-muted-foreground">
            Tải lên tài liệu mới, cập nhật thông tin metadata và quản lý kho dữ
            liệu.
          </p>
        </div>

        <Button onClick={handleOpenCreate}>
          <Plus className="h-4 w-4" />
          Thêm tài liệu mới
        </Button>
      </div>

      {/* Search bar */}
      <form onSubmit={handleSearch} className="flex max-w-md gap-2">
        <div className="relative flex-1">
          <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-muted-foreground" />
          <Input
            value={searchInput}
            onChange={(e) => setSearchInput(e.target.value)}
            placeholder="Tìm theo tiêu đề tài liệu..."
            className="pl-9 pr-9"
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
              className="absolute right-2.5 top-1/2 -translate-y-1/2 rounded-full p-1 text-muted-foreground hover:bg-secondary hover:text-foreground cursor-pointer"
              aria-label="Xóa từ khóa tìm kiếm"
            >
              <X className="h-3.5 w-3.5" />
            </button>
          )}
        </div>
        <Button type="submit" variant="secondary">
          Tìm
        </Button>
      </form>

      {/* Table */}
      <Card>
        <CardContent className="p-0">
          {loading ? (
            <div className="space-y-3 p-6">
              {Array.from({ length: 5 }).map((_, i) => (
                <Skeleton key={i} className="h-14 w-full" />
              ))}
            </div>
          ) : loadError ? (
            <ErrorState
              title="Không thể tải danh sách tài liệu"
              description={loadError}
              onRetry={loadDocuments}
              retrying={loading}
              className="border-0 shadow-none"
            />
          ) : docPage && docPage.content.length > 0 ? (
            <>
              <Table className="min-w-[680px]">
                <TableHeader>
                  <TableRow>
                    <TableHead>Tài liệu</TableHead>
                    <TableHead className="whitespace-nowrap">Tác giả / Năm</TableHead>
                    <TableHead>Danh mục</TableHead>
                    <TableHead className="whitespace-nowrap text-center">Yêu thích</TableHead>
                    <TableHead className="whitespace-nowrap text-right">Thao tác</TableHead>
                  </TableRow>
                </TableHeader>
                <TableBody>
                  {docPage.content.map((doc) => {
                    const coverUrl = getCoverImageUrl(doc.coverImageUrl);
                    const showThumb = Boolean(coverUrl) && !brokenThumbs[doc.documentId];
                    return (
                      <TableRow key={doc.documentId}>
                        <TableCell className="max-w-xs">
                          <div className="flex items-center gap-3">
                            <div className="flex h-12 w-10 shrink-0 items-center justify-center overflow-hidden rounded-md border border-border bg-indigo-50">
                              {showThumb && coverUrl ? (
                                <img
                                  src={coverUrl}
                                  alt={doc.title}
                                  className="h-full w-full object-cover"
                                  onError={() =>
                                    setBrokenThumbs((prev) => ({
                                      ...prev,
                                      [doc.documentId]: true,
                                    }))
                                  }
                                />
                              ) : (
                                <BookOpen className="h-4 w-4 text-indigo-400" />
                              )}
                            </div>
                            <div className="min-w-0">
                              <Link
                                href={`/documents/${doc.documentId}`}
                                className="line-clamp-1 font-medium text-foreground hover:text-primary hover:underline"
                              >
                                {doc.title}
                              </Link>
                              <p className="text-xs text-muted-foreground">
                                ID: #{doc.documentId}
                              </p>
                            </div>
                          </div>
                        </TableCell>
                        <TableCell>
                          <p className="font-medium text-foreground">
                            {doc.author || "—"}
                          </p>
                          <p className="text-xs text-muted-foreground">
                            {doc.publishYear || "Chưa rõ năm"}
                          </p>
                        </TableCell>
                        <TableCell>
                          <div className="flex max-w-[200px] flex-wrap gap-1">
                            {doc.categories?.map((cat) => (
                              <Badge
                                key={cat.categoryId}
                                variant="accent"
                                className="font-normal"
                              >
                                {cat.categoryName}
                              </Badge>
                            ))}
                          </div>
                        </TableCell>
                        <TableCell className="text-center">
                          <span className="inline-flex items-center gap-1 text-sm text-muted-foreground">
                            <Heart className="h-3.5 w-3.5 text-rose-500" />
                            {doc.favoriteCount}
                          </span>
                        </TableCell>
                        <TableCell className="text-right">
                          <div className="inline-flex items-center gap-1">
                            <Button
                              variant="ghost"
                              size="icon"
                              asChild
                              title="Xem chi tiết"
                            >
                              <Link href={`/documents/${doc.documentId}`}>
                                <ExternalLink className="h-4 w-4" />
                              </Link>
                            </Button>
                            <Button
                              variant="ghost"
                              size="icon"
                              onClick={() => handleOpenEdit(doc)}
                              title="Chỉnh sửa"
                            >
                              <Pencil className="h-4 w-4" />
                            </Button>
                            <Button
                              variant="ghost"
                              size="icon"
                              onClick={() => setDeletingDoc(doc)}
                              title="Xóa tài liệu"
                              className="text-destructive hover:bg-red-50 hover:text-destructive"
                            >
                              <Trash2 className="h-4 w-4" />
                            </Button>
                          </div>
                        </TableCell>
                      </TableRow>
                    );
                  })}
                </TableBody>
              </Table>

              <div className="border-t border-border px-6 pb-4">
                <Pagination
                  page={docPage.number}
                  totalPages={docPage.totalPages}
                  totalElements={docPage.totalElements}
                  onPageChange={setPage}
                />
              </div>
            </>
          ) : (
            <EmptyState
              icon={<BookOpen className="h-6 w-6" />}
              title="Chưa có tài liệu nào"
              description="Bấm 'Thêm tài liệu mới' để tải lên tài liệu đầu tiên vào hệ thống."
              className="border-0"
              action={
                <Button onClick={handleOpenCreate}>
                  <Plus className="h-4 w-4" />
                  Thêm tài liệu mới
                </Button>
              }
            />
          )}
        </CardContent>
      </Card>

      {/* Create / Edit Modal */}
      <DocumentFormModal
        open={modalOpen}
        onOpenChange={setModalOpen}
        categories={categories}
        editingDocument={editingDoc}
        onSaved={loadDocuments}
      />

      {/* Delete Confirmation */}
      <AlertDialog
        open={Boolean(deletingDoc)}
        onOpenChange={(open) => {
          if (!open && !deleting) setDeletingDoc(null);
        }}
      >
        <AlertDialogContent>
          <AlertDialogHeader>
            <AlertDialogTitle>Xác nhận xóa tài liệu?</AlertDialogTitle>
            <AlertDialogDescription>
              Bạn sắp xóa tài liệu{" "}
              <strong className="text-foreground">
                &ldquo;{deletingDoc?.title}&rdquo;
              </strong>
              . Thao tác này sẽ xóa vĩnh viễn tệp đính kèm, ảnh bìa và toàn bộ
              lượt yêu thích liên quan, không thể hoàn tác.
            </AlertDialogDescription>
          </AlertDialogHeader>
          <AlertDialogFooter>
            <AlertDialogCancel disabled={deleting}>Hủy</AlertDialogCancel>
            <AlertDialogAction
              disabled={deleting}
              onClick={(e) => {
                e.preventDefault();
                void handleConfirmDelete();
              }}
            >
              {deleting ? "Đang xóa..." : "Xác nhận xóa"}
            </AlertDialogAction>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </div>
  );
}
