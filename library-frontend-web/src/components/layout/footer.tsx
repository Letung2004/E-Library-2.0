import React from "react";
import Link from "next/link";
import { BookOpen } from "lucide-react";

export function Footer() {
  return (
    <footer className="mt-auto border-t border-border bg-white">
      <div className="mx-auto flex max-w-7xl flex-col items-center justify-between gap-4 px-4 py-6 text-sm text-muted-foreground sm:flex-row sm:px-6 lg:px-8">
        <div className="flex items-center gap-2">
          <BookOpen className="h-4 w-4 text-primary" />
          <span className="font-semibold text-foreground">E-Library 2.0</span>
          <span>&mdash; Hệ thống Thư viện Tài liệu Số</span>
        </div>
        <div className="flex items-center gap-5">
          <Link href="/" className="hover:text-foreground transition-colors">
            Khám phá
          </Link>
          <Link
            href="/favorites"
            className="hover:text-foreground transition-colors"
          >
            Yêu thích
          </Link>
          <Link
            href="/profile"
            className="hover:text-foreground transition-colors"
          >
            Hồ sơ
          </Link>
        </div>
      </div>
    </footer>
  );
}
