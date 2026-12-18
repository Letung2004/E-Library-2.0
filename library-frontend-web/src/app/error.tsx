"use client";

import React, { useEffect } from "react";
import Link from "next/link";
import { AlertTriangle, Home, RotateCw } from "lucide-react";
import { Button } from "@/components/ui/button";

export default function GlobalErrorPage({
  error,
  reset,
}: {
  error: Error & { digest?: string };
  reset: () => void;
}) {
  useEffect(() => {
    console.error("E-Library unexpected error:", error);
  }, [error]);

  return (
    <div className="mx-auto flex min-h-[calc(100vh-11rem)] max-w-2xl flex-col items-center justify-center px-4 py-16 text-center">
      <div className="mb-5 flex h-16 w-16 items-center justify-center rounded-2xl bg-red-50 text-red-600 shadow-xs">
        <AlertTriangle className="h-8 w-8" />
      </div>

      <p className="text-sm font-semibold uppercase tracking-widest text-red-600">
        Đã xảy ra lỗi
      </p>
      <h1 className="mt-2 text-2xl font-bold tracking-tight text-foreground sm:text-3xl">
        Rất tiếc, hệ thống gặp sự cố ngoài ý muốn
      </h1>
      <p className="mt-3 max-w-md text-sm leading-relaxed text-muted-foreground sm:text-base">
        Bạn có thể thử tải lại trang này hoặc quay về trang chủ để tiếp tục tra
        cứu tài liệu.
      </p>

      <div className="mt-7 flex flex-wrap items-center justify-center gap-3">
        <Button size="lg" onClick={() => reset()}>
          <RotateCw className="h-4 w-4" />
          Thử tải lại
        </Button>
        <Button size="lg" variant="outline" asChild>
          <Link href="/">
            <Home className="h-4 w-4" />
            Về trang chủ
          </Link>
        </Button>
      </div>
    </div>
  );
}
