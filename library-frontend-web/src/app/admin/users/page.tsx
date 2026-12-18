"use client";

import React, { useCallback, useEffect, useMemo, useState } from "react";
import { Pencil, Search, Shield, Users, X } from "lucide-react";
import { toast } from "sonner";
import type { Role, UserDto, UserStatus } from "@/types";
import { adminApi } from "@/services/admin.api";
import { useAuth } from "@/contexts/auth-context";
import { UserEditModal } from "@/components/features/admin/user-edit-modal";
import { EmptyState } from "@/components/common/empty-state";
import { ErrorState } from "@/components/common/error-state";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from "@/components/ui/select";
import { Skeleton } from "@/components/ui/skeleton";
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from "@/components/ui/table";

function renderStatusBadge(status: UserStatus) {
  switch (status) {
    case "ACTIVE":
      return <Badge variant="success">Hoạt động</Badge>;
    case "INACTIVE":
      return <Badge variant="warning">Tạm ngưng</Badge>;
    case "BLOCKED":
      return <Badge variant="destructive">Đã khóa</Badge>;
  }
}

function renderRoleBadge(role: Role) {
  if (role === "QUAN_TRI_VIEN") {
    return (
      <Badge variant="accent">
        <Shield className="mr-1 h-3 w-3" />
        Quản trị viên
      </Badge>
    );
  }
  return <Badge variant="secondary">Độc giả</Badge>;
}

export default function AdminUsersPage() {
  const { user: currentAdmin } = useAuth();
  const [users, setUsers] = useState<UserDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState<string | null>(null);

  const [search, setSearch] = useState("");
  const [roleFilter, setRoleFilter] = useState<"ALL" | Role>("ALL");
  const [statusFilter, setStatusFilter] = useState<"ALL" | UserStatus>("ALL");

  const [editingUser, setEditingUser] = useState<UserDto | null>(null);
  const [modalOpen, setModalOpen] = useState(false);

  const loadUsers = useCallback(async () => {
    setLoading(true);
    setLoadError(null);
    try {
      const { data } = await adminApi.getAllUsers();
      setUsers(data);
    } catch (error) {
      const msg =
        error instanceof Error
          ? error.message
          : "Không thể tải danh sách người dùng";
      setLoadError(msg);
      toast.error(msg);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadUsers();
  }, [loadUsers]);

  const filteredUsers = useMemo(() => {
    const q = search.trim().toLowerCase();
    return users.filter((u) => {
      if (roleFilter !== "ALL" && u.role !== roleFilter) return false;
      if (statusFilter !== "ALL" && u.status !== statusFilter) return false;
      if (!q) return true;
      return (
        u.username.toLowerCase().includes(q) ||
        u.email.toLowerCase().includes(q) ||
        (u.fullName || "").toLowerCase().includes(q)
      );
    });
  }, [users, search, roleFilter, statusFilter]);

  const hasActiveFilters =
    Boolean(search.trim()) || roleFilter !== "ALL" || statusFilter !== "ALL";

  const handleResetFilters = () => {
    setSearch("");
    setRoleFilter("ALL");
    setStatusFilter("ALL");
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col justify-between gap-2 sm:flex-row sm:items-end">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-foreground">
            Quản lý người dùng
          </h1>
          <p className="mt-1 text-sm text-muted-foreground">
            Xem danh sách tài khoản, phân quyền vai trò (Độc giả / Quản trị viên)
            và kiểm soát trạng thái hoạt động.
          </p>
        </div>

        {hasActiveFilters && (
          <Button
            variant="ghost"
            size="sm"
            onClick={handleResetFilters}
            className="self-start text-muted-foreground hover:text-foreground sm:self-auto"
          >
            <X className="h-3.5 w-3.5" />
            Xóa bộ lọc
          </Button>
        )}
      </div>

      {/* Filters */}
      <div className="flex flex-col gap-3 sm:flex-row">
        <div className="relative flex-1">
          <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-muted-foreground" />
          <Input
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            placeholder="Tìm theo tên đăng nhập, họ tên hoặc email..."
            className="pl-9 pr-9"
          />
          {search && (
            <button
              type="button"
              onClick={() => setSearch("")}
              className="absolute right-2.5 top-1/2 -translate-y-1/2 rounded-full p-1 text-muted-foreground hover:bg-secondary hover:text-foreground cursor-pointer"
              aria-label="Xóa từ khóa tìm kiếm"
            >
              <X className="h-3.5 w-3.5" />
            </button>
          )}
        </div>

        <div className="w-full sm:w-44">
          <Select
            value={roleFilter}
            onValueChange={(v) => setRoleFilter(v as "ALL" | Role)}
          >
            <SelectTrigger>
              <SelectValue placeholder="Vai trò" />
            </SelectTrigger>
            <SelectContent>
              <SelectItem value="ALL">Tất cả vai trò</SelectItem>
              <SelectItem value="QUAN_TRI_VIEN">Quản trị viên</SelectItem>
              <SelectItem value="DOC_GIA">Độc giả</SelectItem>
            </SelectContent>
          </Select>
        </div>

        <div className="w-full sm:w-44">
          <Select
            value={statusFilter}
            onValueChange={(v) => setStatusFilter(v as "ALL" | UserStatus)}
          >
            <SelectTrigger>
              <SelectValue placeholder="Trạng thái" />
            </SelectTrigger>
            <SelectContent>
              <SelectItem value="ALL">Tất cả trạng thái</SelectItem>
              <SelectItem value="ACTIVE">Hoạt động</SelectItem>
              <SelectItem value="INACTIVE">Tạm ngưng</SelectItem>
              <SelectItem value="BLOCKED">Đã khóa</SelectItem>
            </SelectContent>
          </Select>
        </div>
      </div>

      <Card>
        <CardContent className="p-0">
          {loading ? (
            <div className="space-y-3 p-6">
              {Array.from({ length: 5 }).map((_, i) => (
                <Skeleton key={i} className="h-12 w-full" />
              ))}
            </div>
          ) : loadError ? (
            <ErrorState
              title="Không thể tải danh sách người dùng"
              description={loadError}
              onRetry={loadUsers}
              retrying={loading}
              className="border-0 shadow-none"
            />
          ) : filteredUsers.length > 0 ? (
            <Table className="min-w-[680px]">
              <TableHeader>
                <TableRow>
                  <TableHead className="w-16 whitespace-nowrap">ID</TableHead>
                  <TableHead>Người dùng</TableHead>
                  <TableHead>Email</TableHead>
                  <TableHead className="whitespace-nowrap">Vai trò</TableHead>
                  <TableHead className="whitespace-nowrap">Trạng thái</TableHead>
                  <TableHead className="w-24 whitespace-nowrap text-right">Thao tác</TableHead>
                </TableRow>
              </TableHeader>
              <TableBody>
                {filteredUsers.map((u) => (
                  <TableRow key={u.userId}>
                    <TableCell className="font-mono text-xs text-muted-foreground">
                      #{u.userId}
                    </TableCell>
                    <TableCell>
                      <p className="font-medium text-foreground">
                        {u.fullName || u.username}
                        {currentAdmin?.userId === u.userId && (
                          <span className="ml-2 text-xs font-normal text-primary">
                            (Bạn)
                          </span>
                        )}
                      </p>
                      <p className="text-xs text-muted-foreground">
                        @{u.username}
                      </p>
                    </TableCell>
                    <TableCell className="text-muted-foreground">
                      {u.email}
                    </TableCell>
                    <TableCell>{renderRoleBadge(u.role)}</TableCell>
                    <TableCell>{renderStatusBadge(u.status)}</TableCell>
                    <TableCell className="text-right">
                      <Button
                        variant="ghost"
                        size="icon"
                        onClick={() => {
                          setEditingUser(u);
                          setModalOpen(true);
                        }}
                        title="Cập nhật vai trò / trạng thái"
                      >
                        <Pencil className="h-4 w-4" />
                      </Button>
                    </TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          ) : (
            <EmptyState
              icon={<Users className="h-6 w-6" />}
              title="Không tìm thấy người dùng phù hợp"
              description="Thử thay đổi bộ lọc vai trò, trạng thái hoặc từ khóa tìm kiếm."
              className="border-0"
            />
          )}
        </CardContent>
      </Card>

      <UserEditModal
        open={modalOpen}
        onOpenChange={setModalOpen}
        targetUser={editingUser}
        currentAdminId={currentAdmin?.userId}
        onSaved={loadUsers}
      />
    </div>
  );
}
