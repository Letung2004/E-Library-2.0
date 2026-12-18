import React from "react";
import Link from "next/link";
import { BookOpen, Heart, Home } from "lucide-react";
import { Button } from "@/components/ui/button";

export default function NotFoundPage() {
  return (
    <div className="mx-auto flex min-h-[calc(100vh-11rem)] max-w-2xl flex-col items-center justify-center px-4 py-16 text-center">
      <div className="mb-5 flex h-16 w-16 items-center justify-center rounded-2xl bg-indigo-50 text-primary shadow-xs">
        <BookOpen className="h-8 w-8" />
      </div>

      <p className="text-sm font-semibold uppercase tracking-widest text-primary">
        Lỗi 404
      </p>
      <h1 className="mt-2 text-2xl font-bold tracking-tight text-foreground sm:text-3xl">
        Không tìm thấy trang yêu cầu
      </h1>
      <p className="mt-3 max-w-md text-sm leading-relaxed text-muted-foreground sm:text-base">
        Đường dẫn bạn truy cập không tồn tại, đã được di chuyển hoặc tài liệu đã
        bị gỡ khỏi thư viện.
      </p>

      <div className="mt-7 flex flex-wrap items-center justify-center gap-3">
        <Button size="lg" asChild>
          <Link href="/">
            <Home className="h-4 w-4" />
            Quay về trang chủ
          </Link>
        </Button>
        <Button size="lg" variant="outline" asChild>
          <Link href="/favorites">
            <Heart className="h-4 w-4" />
            Tài liệu yêu thích
          </Link>
        </Button>
      </div>
    </div>
  );
}
