"use client";

import React, { useEffect, useState } from "react";
import { AlertCircle, ImageIcon, Loader2, Upload } from "lucide-react";
import { toast } from "sonner";
import type { CategoryDto, DocumentDto } from "@/types";
import { documentApi } from "@/services/document.api";
import { ApiError } from "@/lib/api-client";
import { Button } from "@/components/ui/button";
import { Checkbox } from "@/components/ui/checkbox";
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

const MAX_FILE_BYTES = 100 * 1024 * 1024; // 100MB

interface DocumentFormModalProps {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  categories: CategoryDto[];
  editingDocument: DocumentDto | null;
  onSaved: () => void;
}

export function DocumentFormModal({
  open,
  onOpenChange,
  categories,
  editingDocument,
  onSaved,
}: DocumentFormModalProps) {
  const isEdit = Boolean(editingDocument);

  const [title, setTitle] = useState("");
  const [author, setAuthor] = useState("");
  const [publishYear, setPublishYear] = useState("");
  const [description, setDescription] = useState("");
  const [selectedCategoryIds, setSelectedCategoryIds] = useState<number[]>([]);
  const [file, setFile] = useState<File | null>(null);
  const [coverImage, setCoverImage] = useState<File | null>(null);
  const [coverPreview, setCoverPreview] = useState<string | null>(null);

  const [submitting, setSubmitting] = useState(false);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});

  useEffect(() => {
    if (!open) return;
    setErrorMessage(null);
    setFieldErrors({});
    setFile(null);
    setCoverImage(null);
    setCoverPreview(null);

    if (editingDocument) {
      setTitle(editingDocument.title || "");
      setAuthor(editingDocument.author || "");
      setPublishYear(
        editingDocument.publishYear ? String(editingDocument.publishYear) : ""
      );
      setDescription(editingDocument.description || "");
      setSelectedCategoryIds(
        editingDocument.categories?.map((c) => c.categoryId) ?? []
      );
    } else {
      setTitle("");
      setAuthor("");
      setPublishYear(String(new Date().getFullYear()));
      setDescription("");
      setSelectedCategoryIds([]);
    }
  }, [open, editingDocument]);

  useEffect(() => {
    if (!coverImage) {
      setCoverPreview(null);
      return;
    }
    const url = URL.createObjectURL(coverImage);
    setCoverPreview(url);
    return () => URL.revokeObjectURL(url);
  }, [coverImage]);

  const toggleCategory = (catId: number) => {
    setSelectedCategoryIds((prev) =>
      prev.includes(catId)
        ? prev.filter((id) => id !== catId)
        : [...prev, catId]
    );
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (submitting) return;
    setErrorMessage(null);
    setFieldErrors({});

    const nextErrors: Record<string, string> = {};
    if (!title.trim()) nextErrors.title = "Tiêu đề không được để trống";
    if (!author.trim()) nextErrors.author = "Tác giả không được để trống";

    let parsedYear: number | undefined;
    if (publishYear.trim()) {
      const y = Number(publishYear.trim());
      if (Number.isNaN(y) || y < 1900 || y > 2030) {
        nextErrors.publishYear = "Năm xuất bản phải nằm trong khoảng 1900–2030";
      } else {
        parsedYear = y;
      }
    }

    if (!isEdit && selectedCategoryIds.length === 0) {
      nextErrors.categoryIds = "Phải chọn ít nhất một danh mục";
    }

    if (!isEdit) {
      if (!file) {
        nextErrors.file = "Vui lòng chọn tệp tài liệu để tải lên";
      } else if (file.size > MAX_FILE_BYTES) {
        nextErrors.file = "Tệp tài liệu không được vượt quá 100MB";
      }
      if (coverImage && !coverImage.type.startsWith("image/")) {
        nextErrors.coverImage = "Ảnh bìa phải là tệp hình ảnh hợp lệ";
      }
    }

    if (Object.keys(nextErrors).length > 0) {
      setFieldErrors(nextErrors);
      return;
    }

    setSubmitting(true);
    try {
      if (isEdit && editingDocument) {
        const res = await documentApi.updateDocument(
          editingDocument.documentId,
          {
            title: title.trim(),
            author: author.trim(),
            publishYear: parsedYear ?? null,
            description: description.trim() || undefined,
            categoryIds: selectedCategoryIds,
          }
        );
        toast.success(res.message || "Tài liệu đã được cập nhật thành công");
      } else if (file) {
        const res = await documentApi.createDocument(
          {
            title: title.trim(),
            author: author.trim(),
            publishYear: parsedYear ?? null,
            description: description.trim() || undefined,
            categoryIds: selectedCategoryIds,
            fileName: file.name,
          },
          file,
          coverImage
        );
        toast.success(res.message || "Tài liệu đã được tạo thành công");
      }

      onOpenChange(false);
      onSaved();
    } catch (error) {
      if (error instanceof ApiError) {
        setErrorMessage(error.message);
        if (error.fieldErrors) setFieldErrors(error.fieldErrors);
      } else {
        setErrorMessage("Không thể lưu tài liệu. Vui lòng thử lại.");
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
      <DialogContent className="max-w-2xl">
        <DialogHeader>
          <DialogTitle>
            {isEdit ? "Chỉnh sửa thông tin tài liệu" : "Thêm tài liệu mới"}
          </DialogTitle>
          <DialogDescription>
            {isEdit
              ? "Cập nhật tiêu đề, tác giả, năm xuất bản, mô tả và danh mục của tài liệu."
              : "Tải lên tệp tài liệu (PDF, hình ảnh, Office, tối đa 100MB) kèm thông tin metadata."}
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
            <Label htmlFor="doc-title">
              Tiêu đề <span className="text-destructive">*</span>
            </Label>
            <Input
              id="doc-title"
              value={title}
              onChange={(e) => setTitle(e.target.value)}
              placeholder="Ví dụ: Lập trình Spring Boot 3 nâng cao"
              disabled={submitting}
            />
            {fieldErrors.title && (
              <p className="text-xs text-destructive">{fieldErrors.title}</p>
            )}
          </div>

          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <div className="space-y-1.5">
              <Label htmlFor="doc-author">
                Tác giả <span className="text-destructive">*</span>
              </Label>
              <Input
                id="doc-author"
                value={author}
                onChange={(e) => setAuthor(e.target.value)}
                placeholder="Nguyễn Văn A"
                disabled={submitting}
              />
              {fieldErrors.author && (
                <p className="text-xs text-destructive">{fieldErrors.author}</p>
              )}
            </div>

            <div className="space-y-1.5">
              <Label htmlFor="doc-year">Năm xuất bản</Label>
              <Input
                id="doc-year"
                type="number"
                min={1900}
                max={2030}
                value={publishYear}
                onChange={(e) => setPublishYear(e.target.value)}
                placeholder="2026"
                disabled={submitting}
              />
              {fieldErrors.publishYear && (
                <p className="text-xs text-destructive">
                  {fieldErrors.publishYear}
                </p>
              )}
            </div>
          </div>

          <div className="space-y-1.5">
            <Label htmlFor="doc-description">Mô tả</Label>
            <Textarea
              id="doc-description"
              rows={3}
              value={description}
              onChange={(e) => setDescription(e.target.value)}
              placeholder="Tóm tắt nội dung chính của tài liệu..."
              disabled={submitting}
            />
            {fieldErrors.description && (
              <p className="text-xs text-destructive">
                {fieldErrors.description}
              </p>
            )}
          </div>

          {/* Categories Multi-Select */}
          <div className="space-y-2">
            <Label>
              Danh mục {!isEdit && <span className="text-destructive">*</span>}
            </Label>
            {categories.length === 0 ? (
              <p className="text-xs text-muted-foreground">
                Chưa có danh mục nào. Vui lòng tạo danh mục trước.
              </p>
            ) : (
              <div className="grid max-h-36 grid-cols-1 gap-2 overflow-y-auto rounded-lg border border-input bg-slate-50/60 p-3 sm:grid-cols-2 md:grid-cols-3">
                {categories.map((cat) => {
                  const checked = selectedCategoryIds.includes(cat.categoryId);
                  return (
                    <label
                      key={cat.categoryId}
                      className="flex cursor-pointer items-center gap-2 text-sm text-foreground"
                    >
                      <Checkbox
                        checked={checked}
                        onCheckedChange={() => toggleCategory(cat.categoryId)}
                        disabled={submitting}
                      />
                      <span className="truncate">{cat.categoryName}</span>
                    </label>
                  );
                })}
              </div>
            )}
            {fieldErrors.categoryIds && (
              <p className="text-xs text-destructive">
                {fieldErrors.categoryIds}
              </p>
            )}
          </div>

          {/* File Uploads (Create Mode Only) */}
          {!isEdit && (
            <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
              <div className="space-y-1.5">
                <Label htmlFor="doc-file">
                  Tệp tài liệu <span className="text-destructive">*</span>
                </Label>
                <div className="rounded-lg border border-dashed border-input bg-slate-50/70 p-3">
                  <Input
                    id="doc-file"
                    type="file"
                    accept=".pdf,.doc,.docx,.xls,.xlsx,.ppt,.pptx,.txt,.png,.jpg,.jpeg,.webp"
                    onChange={(e) => setFile(e.target.files?.[0] ?? null)}
                    disabled={submitting}
                    className="h-auto border-0 bg-transparent p-0 text-xs shadow-none"
                  />
                  <p className="mt-1.5 flex items-center gap-1 text-xs text-muted-foreground">
                    <Upload className="h-3.5 w-3.5" />
                    {file
                      ? `${file.name} (${(file.size / 1024 / 1024).toFixed(2)} MB)`
                      : "Hỗ trợ PDF, Office, ảnh, TXT (<= 100MB)"}
                  </p>
                </div>
                {fieldErrors.file && (
                  <p className="text-xs text-destructive">{fieldErrors.file}</p>
                )}
              </div>

              <div className="space-y-1.5">
                <Label htmlFor="doc-cover">Ảnh bìa (tùy chọn)</Label>
                <div className="rounded-lg border border-dashed border-input bg-slate-50/70 p-3">
                  <Input
                    id="doc-cover"
                    type="file"
                    accept="image/*"
                    onChange={(e) => setCoverImage(e.target.files?.[0] ?? null)}
                    disabled={submitting}
                    className="h-auto border-0 bg-transparent p-0 text-xs shadow-none"
                  />
                  {coverPreview ? (
                    <div className="mt-2 flex items-center gap-2">
                      <img
                        src={coverPreview}
                        alt="Xem trước ảnh bìa"
                        className="h-12 w-12 rounded-md border object-cover"
                      />
                      <span className="truncate text-xs text-muted-foreground">
                        {coverImage?.name}
                      </span>
                    </div>
                  ) : (
                    <p className="mt-1.5 flex items-center gap-1 text-xs text-muted-foreground">
                      <ImageIcon className="h-3.5 w-3.5" />
                      JPG, PNG, WEBP
                    </p>
                  )}
                </div>
                {fieldErrors.coverImage && (
                  <p className="text-xs text-destructive">
                    {fieldErrors.coverImage}
                  </p>
                )}
              </div>
            </div>
          )}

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
                "Cập nhật tài liệu"
              ) : (
                "Tải lên & Tạo mới"
              )}
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  );
}
