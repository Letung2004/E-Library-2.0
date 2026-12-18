"use client";

import React, { useCallback, useEffect, useState } from "react";
import {
  AlertTriangle,
  FolderKanban,
  Pencil,
  Plus,
  Trash2,
} from "lucide-react";
import { toast } from "sonner";
import type { CategoryDto } from "@/types";
import { categoryApi } from "@/services/category.api";
import { ApiError } from "@/lib/api-client";
import { CategoryFormModal } from "@/components/features/admin/category-form-modal";
import { EmptyState } from "@/components/common/empty-state";
import { ErrorState } from "@/components/common/error-state";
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
import { Button } from "@/components/ui/button";
import { Card, CardContent } from "@/components/ui/card";
import { Skeleton } from "@/components/ui/skeleton";
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from "@/components/ui/table";

export default function AdminCategoriesPage() {
  const [categories, setCategories] = useState<CategoryDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState<string | null>(null);

  const [modalOpen, setModalOpen] = useState(false);
  const [editingCategory, setEditingCategory] = useState<CategoryDto | null>(
    null
  );

  const [deletingCategory, setDeletingCategory] = useState<CategoryDto | null>(
    null
  );
  const [deleting, setDeleting] = useState(false);
  const [deleteConflictError, setDeleteConflictError] = useState<string | null>(
    null
  );

  const loadCategories = useCallback(async () => {
    setLoading(true);
    setLoadError(null);
    try {
      const { data } = await categoryApi.getCategories();
      setCategories(data);
    } catch (error) {
      const msg =
        error instanceof Error
          ? error.message
          : "Không thể tải danh sách danh mục";
      setLoadError(msg);
      toast.error(msg);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadCategories();
  }, [loadCategories]);

  const handleConfirmDelete = async () => {
    if (!deletingCategory) return;
    setDeleting(true);
    setDeleteConflictError(null);

    try {
      const res = await categoryApi.deleteCategory(deletingCategory.categoryId);
      toast.success(res.message || "Xóa danh mục thành công");
      setDeletingCategory(null);
      await loadCategories();
    } catch (error) {
      if (error instanceof ApiError && error.status === 409) {
        const msg =
          error.message ||
          "Không thể xóa danh mục vì vẫn còn tài liệu thuộc danh mục này.";
        setDeleteConflictError(msg);
        toast.error(msg);
      } else {
        toast.error(
          error instanceof Error ? error.message : "Không thể xóa danh mục"
        );
      }
    } finally {
      setDeleting(false);
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-center">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-foreground">
            Quản lý danh mục
          </h1>
          <p className="mt-1 text-sm text-muted-foreground">
            Tạo mới, chỉnh sửa và tổ chức danh mục tài liệu của thư viện.
          </p>
        </div>

        <Button
          onClick={() => {
            setEditingCategory(null);
            setModalOpen(true);
          }}
        >
          <Plus className="h-4 w-4" />
          Thêm danh mục
        </Button>
      </div>

      <Card>
        <CardContent className="p-0">
          {loading ? (
            <div className="space-y-3 p-6">
              {Array.from({ length: 4 }).map((_, i) => (
                <Skeleton key={i} className="h-12 w-full" />
              ))}
            </div>
          ) : loadError ? (
            <ErrorState
              title="Không thể tải danh sách danh mục"
              description={loadError}
              onRetry={loadCategories}
              retrying={loading}
              className="border-0 shadow-none"
            />
          ) : categories.length > 0 ? (
            <Table className="min-w-[540px]">
              <TableHeader>
                <TableRow>
                  <TableHead className="w-20 whitespace-nowrap">ID</TableHead>
                  <TableHead className="whitespace-nowrap">Tên danh mục</TableHead>
                  <TableHead>Mô tả</TableHead>
                  <TableHead className="w-32 whitespace-nowrap text-right">Thao tác</TableHead>
                </TableRow>
              </TableHeader>
              <TableBody>
                {categories.map((cat) => (
                  <TableRow key={cat.categoryId}>
                    <TableCell className="font-mono text-xs text-muted-foreground">
                      #{cat.categoryId}
                    </TableCell>
                    <TableCell className="font-medium text-foreground">
                      {cat.categoryName}
                    </TableCell>
                    <TableCell className="max-w-md text-muted-foreground">
                      {cat.description?.trim() || "—"}
                    </TableCell>
                    <TableCell className="text-right">
                      <div className="inline-flex items-center gap-1">
                        <Button
                          variant="ghost"
                          size="icon"
                          onClick={() => {
                            setEditingCategory(cat);
                            setModalOpen(true);
                          }}
                          title="Chỉnh sửa"
                        >
                          <Pencil className="h-4 w-4" />
                        </Button>
                        <Button
                          variant="ghost"
                          size="icon"
                          onClick={() => {
                            setDeleteConflictError(null);
                            setDeletingCategory(cat);
                          }}
                          title="Xóa danh mục"
                          className="text-destructive hover:bg-red-50 hover:text-destructive"
                        >
                          <Trash2 className="h-4 w-4" />
                        </Button>
                      </div>
                    </TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          ) : (
            <EmptyState
              icon={<FolderKanban className="h-6 w-6" />}
              title="Chưa có danh mục nào"
              description="Tạo danh mục đầu tiên để phân loại tài liệu trong thư viện."
              className="border-0"
              action={
                <Button
                  onClick={() => {
                    setEditingCategory(null);
                    setModalOpen(true);
                  }}
                >
                  <Plus className="h-4 w-4" />
                  Thêm danh mục
                </Button>
              }
            />
          )}
        </CardContent>
      </Card>

      <CategoryFormModal
        open={modalOpen}
        onOpenChange={setModalOpen}
        editingCategory={editingCategory}
        onSaved={loadCategories}
      />

      <AlertDialog
        open={Boolean(deletingCategory)}
        onOpenChange={(open) => {
          if (!open && !deleting) {
            setDeletingCategory(null);
            setDeleteConflictError(null);
          }
        }}
      >
        <AlertDialogContent>
          <AlertDialogHeader>
            <AlertDialogTitle>Xác nhận xóa danh mục?</AlertDialogTitle>
            <AlertDialogDescription>
              Bạn có chắc chắn muốn xóa danh mục{" "}
              <strong className="text-foreground">
                &ldquo;{deletingCategory?.categoryName}&rdquo;
              </strong>
              ? Nếu danh mục đang chứa tài liệu, hệ thống sẽ từ chối xóa để bảo
              vệ tính toàn vẹn dữ liệu.
            </AlertDialogDescription>
          </AlertDialogHeader>

          {deleteConflictError && (
            <div className="flex items-start gap-2.5 rounded-lg border border-amber-300 bg-amber-50 p-3 text-sm text-amber-900">
              <AlertTriangle className="mt-0.5 h-4 w-4 shrink-0 text-amber-600" />
              <div>
                <p className="font-semibold">
                  Không thể xóa danh mục (409 Conflict)
                </p>
                <p className="mt-0.5 text-xs">{deleteConflictError}</p>
              </div>
            </div>
          )}

          <AlertDialogFooter>
            <AlertDialogCancel disabled={deleting}>Đóng</AlertDialogCancel>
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
