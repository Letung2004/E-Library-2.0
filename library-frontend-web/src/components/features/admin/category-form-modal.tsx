"use client";

import React, { useEffect, useState } from "react";
import { AlertCircle, Loader2 } from "lucide-react";
import { toast } from "sonner";
import type { CategoryDto } from "@/types";
import { categoryApi } from "@/services/category.api";
import { ApiError } from "@/lib/api-client";
import { Button } from "@/components/ui/button";
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Textarea } from "@/components/ui/textarea";

interface CategoryFormModalProps {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  editingCategory: CategoryDto | null;
  onSaved: () => void;
}

export function CategoryFormModal({
  open,
  onOpenChange,
  editingCategory,
  onSaved,
}: CategoryFormModalProps) {
  const isEdit = Boolean(editingCategory);

  const [categoryName, setCategoryName] = useState("");
  const [description, setDescription] = useState("");
  const [submitting, setSubmitting] = useState(false);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});

  useEffect(() => {
    if (!open) return;
    setErrorMessage(null);
    setFieldErrors({});
    if (editingCategory) {
      setCategoryName(editingCategory.categoryName);
      setDescription(editingCategory.description || "");
    } else {
      setCategoryName("");
      setDescription("");
    }
  }, [open, editingCategory]);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (submitting) return;
    setErrorMessage(null);
    setFieldErrors({});

    const nextErrors: Record<string, string> = {};
    if (!categoryName.trim()) {
      nextErrors.categoryName = "Tên danh mục không được để trống";
    } else if (categoryName.trim().length > 100) {
      nextErrors.categoryName = "Tên danh mục không được vượt quá 100 ký tự";
    }
    if (description.trim().length > 500) {
      nextErrors.description = "Mô tả không được vượt quá 500 ký tự";
    }
    if (Object.keys(nextErrors).length > 0) {
      setFieldErrors(nextErrors);
      return;
    }

    setSubmitting(true);
    try {
      const payload = {
        categoryName: categoryName.trim(),
        description: description.trim() || undefined,
      };
      if (isEdit && editingCategory) {
        const res = await categoryApi.updateCategory(
          editingCategory.categoryId,
          payload
        );
        toast.success(res.message || "Cập nhật danh mục thành công");
      } else {
        const res = await categoryApi.createCategory(payload);
        toast.success(res.message || "Tạo danh mục thành công");
      }
      onOpenChange(false);
      onSaved();
    } catch (error) {
      if (error instanceof ApiError) {
        setErrorMessage(error.message);
        if (error.fieldErrors) setFieldErrors(error.fieldErrors);
      } else {
        setErrorMessage("Không thể lưu danh mục. Vui lòng thử lại.");
      }
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <Dialog
      open={open}
      onOpenChange={(next) => {
        if (!submitting) onOpenChange(next);
      }}
    >
      <DialogContent>
        <DialogHeader>
          <DialogTitle>
            {isEdit ? "Chỉnh sửa danh mục" : "Thêm danh mục mới"}
          </DialogTitle>
          <DialogDescription>
            Danh mục giúp phân loại và hỗ trợ độc giả lọc tài liệu dễ dàng hơn.
          </DialogDescription>
        </DialogHeader>

        {errorMessage && (
          <div className="flex items-start gap-2.5 rounded-lg border border-red-200 bg-red-50 p-3 text-sm text-red-700">
            <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
            <span>{errorMessage}</span>
          </div>
        )}

        <form onSubmit={handleSubmit} className="space-y-4">
          <div className="space-y-1.5">
            <Label htmlFor="cat-name">
              Tên danh mục <span className="text-destructive">*</span>
            </Label>
            <Input
              id="cat-name"
              value={categoryName}
              onChange={(e) => setCategoryName(e.target.value)}
              placeholder="Ví dụ: Công nghệ thông tin"
              disabled={submitting}
            />
            {fieldErrors.categoryName && (
              <p className="text-xs text-destructive">
                {fieldErrors.categoryName}
              </p>
            )}
          </div>

          <div className="space-y-1.5">
            <Label htmlFor="cat-desc">Mô tả</Label>
            <Textarea
              id="cat-desc"
              rows={3}
              value={description}
              onChange={(e) => setDescription(e.target.value)}
              placeholder="Mô tả ngắn về nhóm tài liệu thuộc danh mục này..."
              disabled={submitting}
            />
            {fieldErrors.description && (
              <p className="text-xs text-destructive">
                {fieldErrors.description}
              </p>
            )}
          </div>

          <DialogFooter>
            <Button
              type="button"
              variant="outline"
              onClick={() => onOpenChange(false)}
              disabled={submitting}
            >
              Hủy
            </Button>
            <Button type="submit" disabled={submitting}>
              {submitting ? (
                <>
                  <Loader2 className="h-4 w-4 animate-spin" />
                  Đang lưu...
                </>
              ) : isEdit ? (
                "Cập nhật"
              ) : (
                "Tạo danh mục"
              )}
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  );
}
