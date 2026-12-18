"use client";

import React, { useEffect, useState } from "react";
import {
  AlertCircle,
  CheckCircle2,
  KeyRound,
  Loader2,
  Save,
  Shield,
  User as UserIcon,
} from "lucide-react";
import { toast } from "sonner";
import { useAuth } from "@/contexts/auth-context";
import { userApi } from "@/services/user.api";
import { ApiError } from "@/lib/api-client";
import { AuthGuard } from "@/components/layout/auth-guard";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import {
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  CardTitle,
} from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Tabs, TabsContent, TabsList, TabsTrigger } from "@/components/ui/tabs";
import { getInitials } from "@/lib/utils";

function ProfileContent() {
  const { user, refreshUser } = useAuth();

  // Profile form state
  const [fullName, setFullName] = useState("");
  const [email, setEmail] = useState("");
  const [profileSaving, setProfileSaving] = useState(false);
  const [profileError, setProfileError] = useState<string | null>(null);
  const [profileFieldErrors, setProfileFieldErrors] = useState<
    Record<string, string>
  >({});

  // Password form state
  const [oldPassword, setOldPassword] = useState("");
  const [newPassword, setNewPassword] = useState("");
  const [confirmNewPassword, setConfirmNewPassword] = useState("");
  const [passwordSaving, setPasswordSaving] = useState(false);
  const [passwordError, setPasswordError] = useState<string | null>(null);
  const [passwordFieldErrors, setPasswordFieldErrors] = useState<
    Record<string, string>
  >({});

  useEffect(() => {
    if (user) {
      setFullName(user.fullName || "");
      setEmail(user.email || "");
    }
  }, [user]);

  const handleUpdateProfile = async (e: React.FormEvent) => {
    e.preventDefault();
    if (profileSaving) return;
    setProfileError(null);
    setProfileFieldErrors({});

    const nextErrors: Record<string, string> = {};
    if (!email.trim() || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email.trim())) {
      nextErrors.email = "Email không hợp lệ";
    }
    if (fullName.trim().length > 100) {
      nextErrors.fullName = "Họ tên không được vượt quá 100 ký tự";
    }
    if (Object.keys(nextErrors).length > 0) {
      setProfileFieldErrors(nextErrors);
      return;
    }

    setProfileSaving(true);
    try {
      const res = await userApi.updateProfile({
        email: email.trim(),
        fullName: fullName.trim(),
      });
      await refreshUser();
      toast.success(res.message || "Cập nhật hồ sơ thành công");
    } catch (error) {
      if (error instanceof ApiError) {
        setProfileError(error.message);
        if (error.fieldErrors) setProfileFieldErrors(error.fieldErrors);
      } else {
        setProfileError("Không thể cập nhật hồ sơ. Vui lòng thử lại.");
      }
    } finally {
      setProfileSaving(false);
    }
  };

  const handleChangePassword = async (e: React.FormEvent) => {
    e.preventDefault();
    if (passwordSaving) return;
    setPasswordError(null);
    setPasswordFieldErrors({});

    const nextErrors: Record<string, string> = {};
    if (!oldPassword) {
      nextErrors.oldPassword = "Vui lòng nhập mật khẩu hiện tại";
    }
    if (newPassword.length < 6) {
      nextErrors.newPassword = "Mật khẩu mới phải có ít nhất 6 ký tự";
    }
    if (newPassword !== confirmNewPassword) {
      nextErrors.confirmNewPassword = "Mật khẩu xác nhận không khớp";
    }
    if (Object.keys(nextErrors).length > 0) {
      setPasswordFieldErrors(nextErrors);
      return;
    }

    setPasswordSaving(true);
    try {
      const res = await userApi.changePassword({
        oldPassword,
        newPassword,
      });
      setOldPassword("");
      setNewPassword("");
      setConfirmNewPassword("");
      toast.success(res.message || "Đổi mật khẩu thành công");
    } catch (error) {
      if (error instanceof ApiError) {
        setPasswordError(error.message);
        if (error.fieldErrors) setPasswordFieldErrors(error.fieldErrors);
      } else {
        setPasswordError("Không thể đổi mật khẩu. Vui lòng thử lại.");
      }
    } finally {
      setPasswordSaving(false);
    }
  };

  if (!user) return null;

  return (
    <div className="mx-auto max-w-4xl px-4 py-8 sm:px-6 lg:px-8">
      <div className="mb-6">
        <h1 className="text-2xl font-bold tracking-tight text-foreground">
          Hồ sơ cá nhân
        </h1>
        <p className="mt-1 text-sm text-muted-foreground">
          Quản lý thông tin tài khoản và bảo mật đăng nhập của bạn.
        </p>
      </div>

      {/* Summary Banner */}
      <Card className="mb-6">
        <CardContent className="flex flex-col items-start gap-4 p-6 sm:flex-row sm:items-center sm:justify-between">
          <div className="flex min-w-0 items-center gap-4">
            <div className="flex h-14 w-14 shrink-0 items-center justify-center rounded-2xl bg-indigo-100 text-lg font-bold text-indigo-700">
              {getInitials(user.fullName || user.username)}
            </div>
            <div className="min-w-0">
              <h2 className="truncate text-lg font-semibold text-foreground">
                {user.fullName || user.username}
              </h2>
              <p className="truncate text-sm text-muted-foreground">
                @{user.username} &middot; {user.email}
              </p>
            </div>
          </div>

          <div className="flex flex-wrap items-center gap-2">
            <Badge
              variant={user.role === "QUAN_TRI_VIEN" ? "accent" : "secondary"}
            >
              <Shield className="mr-1 h-3 w-3" />
              {user.role === "QUAN_TRI_VIEN" ? "Quản trị viên" : "Độc giả"}
            </Badge>
            <Badge variant={user.status === "ACTIVE" ? "success" : "warning"}>
              <CheckCircle2 className="mr-1 h-3 w-3" />
              {user.status === "ACTIVE" ? "Đang hoạt động" : user.status}
            </Badge>
          </div>
        </CardContent>
      </Card>

      {/* Tabs */}
      <Tabs defaultValue="info" className="w-full">
        <TabsList className="grid w-full max-w-md grid-cols-2">
          <TabsTrigger value="info" className="gap-2">
            <UserIcon className="h-4 w-4" />
            Thông tin cá nhân
          </TabsTrigger>
          <TabsTrigger value="password" className="gap-2">
            <KeyRound className="h-4 w-4" />
            Đổi mật khẩu
          </TabsTrigger>
        </TabsList>

        <TabsContent value="info">
          <Card>
            <CardHeader>
              <CardTitle>Cập nhật thông tin</CardTitle>
              <CardDescription>
                Chỉnh sửa họ tên hiển thị và địa chỉ email liên kết với tài
                khoản.
              </CardDescription>
            </CardHeader>
            <CardContent>
              {profileError && (
                <div className="mb-4 flex items-start gap-2.5 rounded-lg border border-red-200 bg-red-50 p-3 text-sm text-red-700">
                  <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
                  <span>{profileError}</span>
                </div>
              )}

              <form onSubmit={handleUpdateProfile} className="space-y-4">
                <div className="space-y-1.5">
                  <Label htmlFor="profile-username">Tên đăng nhập</Label>
                  <Input
                    id="profile-username"
                    value={user.username}
                    disabled
                    className="bg-slate-50"
                  />
                  <p className="text-xs text-muted-foreground">
                    Tên đăng nhập là định danh cố định và không thể thay đổi.
                  </p>
                </div>

                <div className="space-y-1.5">
                  <Label htmlFor="profile-fullname">Họ và tên</Label>
                  <Input
                    id="profile-fullname"
                    value={fullName}
                    onChange={(e) => setFullName(e.target.value)}
                    placeholder="Nhập họ và tên của bạn"
                    disabled={profileSaving}
                  />
                  {profileFieldErrors.fullName && (
                    <p className="text-xs text-destructive">
                      {profileFieldErrors.fullName}
                    </p>
                  )}
                </div>

                <div className="space-y-1.5">
                  <Label htmlFor="profile-email">
                    Email <span className="text-destructive">*</span>
                  </Label>
                  <Input
                    id="profile-email"
                    type="email"
                    value={email}
                    onChange={(e) => setEmail(e.target.value)}
                    placeholder="you@example.com"
                    disabled={profileSaving}
                  />
                  {profileFieldErrors.email && (
                    <p className="text-xs text-destructive">
                      {profileFieldErrors.email}
                    </p>
                  )}
                </div>

                <div className="pt-2">
                  <Button type="submit" disabled={profileSaving}>
                    {profileSaving ? (
                      <>
                        <Loader2 className="h-4 w-4 animate-spin" />
                        Đang lưu...
                      </>
                    ) : (
                      <>
                        <Save className="h-4 w-4" />
                        Lưu thay đổi
                      </>
                    )}
                  </Button>
                </div>
              </form>
            </CardContent>
          </Card>
        </TabsContent>

        <TabsContent value="password">
          <Card>
            <CardHeader>
              <CardTitle>Đổi mật khẩu</CardTitle>
              <CardDescription>
                Sử dụng mật khẩu mạnh ít nhất 6 ký tự để bảo vệ tài khoản của
                bạn.
              </CardDescription>
            </CardHeader>
            <CardContent>
              {passwordError && (
                <div className="mb-4 flex items-start gap-2.5 rounded-lg border border-red-200 bg-red-50 p-3 text-sm text-red-700">
                  <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
                  <span>{passwordError}</span>
                </div>
              )}

              <form onSubmit={handleChangePassword} className="space-y-4">
                <div className="space-y-1.5">
                  <Label htmlFor="old-password">
                    Mật khẩu hiện tại{" "}
                    <span className="text-destructive">*</span>
                  </Label>
                  <Input
                    id="old-password"
                    type="password"
                    autoComplete="current-password"
                    value={oldPassword}
                    onChange={(e) => setOldPassword(e.target.value)}
                    disabled={passwordSaving}
                  />
                  {passwordFieldErrors.oldPassword && (
                    <p className="text-xs text-destructive">
                      {passwordFieldErrors.oldPassword}
                    </p>
                  )}
                </div>

                <div className="space-y-1.5">
                  <Label htmlFor="new-password">
                    Mật khẩu mới <span className="text-destructive">*</span>
                  </Label>
                  <Input
                    id="new-password"
                    type="password"
                    autoComplete="new-password"
                    placeholder="Ít nhất 6 ký tự"
                    value={newPassword}
                    onChange={(e) => setNewPassword(e.target.value)}
                    disabled={passwordSaving}
                  />
                  {passwordFieldErrors.newPassword && (
                    <p className="text-xs text-destructive">
                      {passwordFieldErrors.newPassword}
                    </p>
                  )}
                </div>

                <div className="space-y-1.5">
                  <Label htmlFor="confirm-new-password">
                    Xác nhận mật khẩu mới{" "}
                    <span className="text-destructive">*</span>
                  </Label>
                  <Input
                    id="confirm-new-password"
                    type="password"
                    autoComplete="new-password"
                    value={confirmNewPassword}
                    onChange={(e) => setConfirmNewPassword(e.target.value)}
                    disabled={passwordSaving}
                  />
                  {passwordFieldErrors.confirmNewPassword && (
                    <p className="text-xs text-destructive">
                      {passwordFieldErrors.confirmNewPassword}
                    </p>
                  )}
                </div>

                <div className="pt-2">
                  <Button type="submit" disabled={passwordSaving}>
                    {passwordSaving ? (
                      <>
                        <Loader2 className="h-4 w-4 animate-spin" />
                        Đang cập nhật...
                      </>
                    ) : (
                      <>
                        <KeyRound className="h-4 w-4" />
                        Đổi mật khẩu
                      </>
                    )}
                  </Button>
                </div>
              </form>
            </CardContent>
          </Card>
        </TabsContent>
      </Tabs>
    </div>
  );
}

export default function ProfilePage() {
  return (
    <AuthGuard>
      <ProfileContent />
    </AuthGuard>
  );
}
