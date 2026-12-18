"use client";

import React, { useEffect, useState } from "react";
import { AlertCircle, AlertTriangle, Loader2 } from "lucide-react";
import { toast } from "sonner";
import type { Role, UserDto, UserStatus } from "@/types";
import { adminApi } from "@/services/admin.api";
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
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from "@/components/ui/select";

interface UserEditModalProps {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  targetUser: UserDto | null;
  currentAdminId?: number;
  onSaved: () => void;
}

export function UserEditModal({
  open,
  onOpenChange,
  targetUser,
  currentAdminId,
  onSaved,
}: UserEditModalProps) {
  const [fullName, setFullName] = useState("");
  const [role, setRole] = useState<Role>("DOC_GIA");
  const [status, setStatus] = useState<UserStatus>("ACTIVE");
  const [submitting, setSubmitting] = useState(false);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);

  useEffect(() => {
    if (!open || !targetUser) return;
    setFullName(targetUser.fullName || "");
    setRole(targetUser.role);
    setStatus(targetUser.status);
    setErrorMessage(null);
  }, [open, targetUser]);

  if (!targetUser) return null;

  const isEditingSelf = currentAdminId === targetUser.userId;

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (submitting) return;
    setErrorMessage(null);

    if (fullName.trim().length > 100) {
      setErrorMessage("Họ tên không được vượt quá 100 ký tự");
      return;
    }

    setSubmitting(true);
    try {
      const res = await adminApi.updateUser(targetUser.userId, {
        role,
        status,
        fullName: fullName.trim() || undefined,
      });
      toast.success(
        res.message || "Cập nhật thông tin người dùng thành công"
      );
      onOpenChange(false);
      onSaved();
    } catch (error) {
      if (error instanceof ApiError) {
        setErrorMessage(error.message);
      } else {
        setErrorMessage("Không thể cập nhật thông tin người dùng.");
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
          <DialogTitle>Cập nhật tài khoản người dùng</DialogTitle>
          <DialogDescription>
            Tài khoản:{" "}
            <strong className="text-foreground">@{targetUser.username}</strong>{" "}
            ({targetUser.email})
          </DialogDescription>
        </DialogHeader>

        {isEditingSelf && (
          <div className="flex items-start gap-2.5 rounded-lg border border-amber-200 bg-amber-50 p-3 text-xs text-amber-800">
            <AlertTriangle className="mt-0.5 h-4 w-4 shrink-0 text-amber-600" />
            <span>
              Bạn đang chỉnh sửa chính tài khoản của mình. Hãy cẩn trọng khi
              thay đổi vai trò hoặc trạng thái để tránh tự mất quyền quản trị.
            </span>
          </div>
        )}

        {errorMessage && (
          <div className="flex items-start gap-2.5 rounded-lg border border-red-200 bg-red-50 p-3 text-sm text-red-700">
            <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
            <span>{errorMessage}</span>
          </div>
        )}

        <form onSubmit={handleSubmit} className="space-y-4">
          <div className="space-y-1.5">
            <Label htmlFor="admin-user-fullname">Họ và tên</Label>
            <Input
              id="admin-user-fullname"
              value={fullName}
              onChange={(e) => setFullName(e.target.value)}
              placeholder="Nguyễn Văn A"
              disabled={submitting}
            />
          </div>

          <div className="space-y-1.5">
            <Label>Vai trò</Label>
            <Select
              value={role}
              onValueChange={(v) => setRole(v as Role)}
              disabled={submitting}
            >
              <SelectTrigger>
                <SelectValue />
              </SelectTrigger>
              <SelectContent>
                <SelectItem value="DOC_GIA">Độc giả (DOC_GIA)</SelectItem>
                <SelectItem value="QUAN_TRI_VIEN">
                  Quản trị viên (QUAN_TRI_VIEN)
                </SelectItem>
              </SelectContent>
            </Select>
          </div>

          <div className="space-y-1.5">
            <Label>Trạng thái tài khoản</Label>
            <Select
              value={status}
              onValueChange={(v) => setStatus(v as UserStatus)}
              disabled={submitting}
            >
              <SelectTrigger>
                <SelectValue />
              </SelectTrigger>
              <SelectContent>
                <SelectItem value="ACTIVE">Đang hoạt động (ACTIVE)</SelectItem>
                <SelectItem value="INACTIVE">
                  Tạm ngưng (INACTIVE)
                </SelectItem>
                <SelectItem value="BLOCKED">Đã khóa (BLOCKED)</SelectItem>
              </SelectContent>
            </Select>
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
              ) : (
                "Lưu thay đổi"
              )}
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  );
}
