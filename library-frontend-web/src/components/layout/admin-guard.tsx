"use client";

import React, { useEffect } from "react";
import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";
import { Loader2, ShieldAlert } from "lucide-react";
import { useAuth } from "@/contexts/auth-context";
import { Button } from "@/components/ui/button";

export function AdminGuard({ children }: { children: React.ReactNode }) {
  const { isAuthenticated, isAdmin, isLoading } = useAuth();
  const router = useRouter();
  const pathname = usePathname();

  useEffect(() => {
    if (!isLoading && !isAuthenticated) {
      const target = pathname ? `?redirect=${encodeURIComponent(pathname)}` : "";
      router.replace(`/login${target}`);
    }
  }, [isLoading, isAuthenticated, pathname, router]);

  if (isLoading || !isAuthenticated) {
    return (
      <div className="flex min-h-[60vh] flex-col items-center justify-center gap-3 text-muted-foreground">
        <Loader2 className="h-7 w-7 animate-spin text-primary" />
        <p className="text-sm">Đang xác thực quyền quản trị...</p>
      </div>
    );
  }

  if (!isAdmin) {
    return (
      <div className="mx-auto flex min-h-[65vh] max-w-lg flex-col items-center justify-center px-4 text-center">
        <div className="mb-4 flex h-14 w-14 items-center justify-center rounded-full bg-red-50 text-destructive">
          <ShieldAlert className="h-7 w-7" />
        </div>
        <h1 className="text-2xl font-bold text-foreground">
          Không có quyền truy cập (403)
        </h1>
        <p className="mt-2 text-sm text-muted-foreground">
          Khu vực này chỉ dành cho Quản trị viên (<code>QUAN_TRI_VIEN</code>).
          Tài khoản hiện tại của bạn không có quyền xem hoặc thao tác dữ liệu
          quản trị.
        </p>
        <div className="mt-6 flex gap-3">
          <Button asChild>
            <Link href="/">Quay về trang chủ</Link>
          </Button>
          <Button variant="outline" asChild>
            <Link href="/profile">Xem hồ sơ</Link>
          </Button>
        </div>
      </div>
    );
  }

  return <>{children}</>;
}
