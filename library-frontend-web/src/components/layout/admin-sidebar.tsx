"use client";

import React from "react";
import Link from "next/link";
import { usePathname } from "next/navigation";
import {
  ArrowLeft,
  FileText,
  FolderKanban,
  LayoutDashboard,
  Users,
} from "lucide-react";
import { cn } from "@/lib/utils";

const adminLinks = [
  { href: "/admin", label: "Tổng quan", icon: LayoutDashboard, exact: true },
  { href: "/admin/documents", label: "Quản lý tài liệu", icon: FileText },
  { href: "/admin/categories", label: "Quản lý danh mục", icon: FolderKanban },
  { href: "/admin/users", label: "Quản lý người dùng", icon: Users },
];

export function AdminSidebar() {
  const pathname = usePathname();

  const isActive = (href: string, exact?: boolean) =>
    exact ? pathname === href : pathname.startsWith(href);

  return (
    <aside className="w-full shrink-0 lg:w-64">
      <div className="rounded-xl border border-border bg-white p-3 shadow-xs lg:sticky lg:top-20">
        <div className="mb-2 flex items-center justify-between px-3 pt-1">
          <p className="text-xs font-semibold uppercase tracking-wider text-muted-foreground">
            Quản trị hệ thống
          </p>
          <Link
            href="/"
            className="inline-flex items-center gap-1 text-xs font-medium text-primary hover:underline lg:hidden"
          >
            <ArrowLeft className="h-3.5 w-3.5" />
            Thư viện
          </Link>
        </div>

        <nav className="no-scrollbar flex gap-1.5 overflow-x-auto pb-1 lg:flex-col lg:gap-1 lg:overflow-visible lg:pb-0">
          {adminLinks.map((item) => {
            const Icon = item.icon;
            const active = isActive(item.href, item.exact);
            return (
              <Link
                key={item.href}
                href={item.href}
                className={cn(
                  "flex shrink-0 items-center gap-2.5 rounded-lg px-3 py-2.5 text-sm font-medium transition-colors",
                  active
                    ? "bg-primary text-primary-foreground shadow-xs"
                    : "text-muted-foreground hover:bg-secondary hover:text-foreground"
                )}
              >
                <Icon className="h-4 w-4" />
                <span>{item.label}</span>
              </Link>
            );
          })}
        </nav>

        <div className="mt-3 hidden border-t border-border pt-3 lg:block">
          <Link
            href="/"
            className="flex items-center gap-2 rounded-lg px-3 py-2 text-sm text-muted-foreground transition-colors hover:bg-secondary hover:text-foreground"
          >
            <ArrowLeft className="h-4 w-4" />
            Về trang thư viện
          </Link>
        </div>
      </div>
    </aside>
  );
}
