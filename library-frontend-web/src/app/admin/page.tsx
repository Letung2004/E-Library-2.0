"use client";

import React, { useCallback, useEffect, useState } from "react";
import {
  BarChart3,
  Download,
  FileSpreadsheet,
  FileText,
  Filter,
  FolderKanban,
  Loader2,
  RotateCcw,
  Users,
} from "lucide-react";
import { toast } from "sonner";
import type { CategoryDocumentCountDto, DashboardStatsDto } from "@/types";
import { reportApi } from "@/services/report.api";
import { CategoryChart } from "@/components/features/admin/category-chart";
import { ErrorState } from "@/components/common/error-state";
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
import { Skeleton } from "@/components/ui/skeleton";
import { formatNumber } from "@/lib/utils";

export default function AdminDashboardPage() {
  const [stats, setStats] = useState<DashboardStatsDto | null>(null);
  const [categoryStats, setCategoryStats] = useState<
    CategoryDocumentCountDto[]
  >([]);
  const [loadingStats, setLoadingStats] = useState(true);
  const [loadingChart, setLoadingChart] = useState(true);
  const [statsError, setStatsError] = useState<string | null>(null);
  const [chartError, setChartError] = useState<string | null>(null);

  const [startDate, setStartDate] = useState("");
  const [endDate, setEndDate] = useState("");

  const [exportingUsers, setExportingUsers] = useState(false);
  const [exportingDocs, setExportingDocs] = useState(false);

  const buildDateParams = useCallback(() => {
    return {
      startDate: startDate ? `${startDate}T00:00:00` : undefined,
      endDate: endDate ? `${endDate}T23:59:59` : undefined,
    };
  }, [startDate, endDate]);

  const loadStats = useCallback(async () => {
    setLoadingStats(true);
    setStatsError(null);
    try {
      const { data } = await reportApi.getDashboardStats();
      setStats(data);
    } catch (error) {
      const msg =
        error instanceof Error
          ? error.message
          : "Không thể tải số liệu tổng quan";
      setStatsError(msg);
      toast.error(msg);
    } finally {
      setLoadingStats(false);
    }
  }, []);

  useEffect(() => {
    void loadStats();
  }, [loadStats]);

  const loadCategoryStats = useCallback(
    async (params?: { startDate?: string; endDate?: string }) => {
      setLoadingChart(true);
      setChartError(null);
      try {
        const { data } = await reportApi.getDocumentsByCategory(params);
        setCategoryStats(data);
      } catch (error) {
        const msg =
          error instanceof Error
            ? error.message
            : "Không thể tải thống kê tài liệu theo danh mục";
        setChartError(msg);
        toast.error(msg);
      } finally {
        setLoadingChart(false);
      }
    },
    []
  );

  useEffect(() => {
    void loadCategoryStats();
  }, [loadCategoryStats]);

  const handleApplyDateFilter = (e: React.FormEvent) => {
    e.preventDefault();
    if (startDate && endDate && startDate > endDate) {
      toast.error("Ngày bắt đầu không được lớn hơn ngày kết thúc");
      return;
    }
    void loadCategoryStats(buildDateParams());
  };

  const handleResetDateFilter = () => {
    setStartDate("");
    setEndDate("");
    void loadCategoryStats();
  };

  const handleExportUsers = async () => {
    setExportingUsers(true);
    try {
      const fileName = await reportApi.exportUsersCsv();
      toast.success(`Đã xuất báo cáo người dùng: ${fileName}`);
    } catch (error) {
      toast.error(
        error instanceof Error
          ? error.message
          : "Không thể xuất CSV danh sách người dùng"
      );
    } finally {
      setExportingUsers(false);
    }
  };

  const handleExportDocsByCategory = async () => {
    setExportingDocs(true);
    try {
      const fileName = await reportApi.exportDocumentsByCategoryCsv(
        buildDateParams()
      );
      toast.success(`Đã xuất báo cáo tài liệu theo danh mục: ${fileName}`);
    } catch (error) {
      toast.error(
        error instanceof Error
          ? error.message
          : "Không thể xuất CSV tài liệu theo danh mục"
      );
    } finally {
      setExportingDocs(false);
    }
  };

  const statCards = [
    {
      label: "Tổng người dùng",
      value: stats?.totalUsers ?? 0,
      icon: Users,
      iconBg: "bg-indigo-50 text-indigo-600",
      accentBorder: "border-t-indigo-500",
    },
    {
      label: "Tổng tài liệu",
      value: stats?.totalDocuments ?? 0,
      icon: FileText,
      iconBg: "bg-emerald-50 text-emerald-600",
      accentBorder: "border-t-emerald-500",
    },
    {
      label: "Tổng danh mục",
      value: stats?.totalCategories ?? 0,
      icon: FolderKanban,
      iconBg: "bg-amber-50 text-amber-600",
      accentBorder: "border-t-amber-500",
    },
  ];

  return (
    <div className="space-y-6">
      {/* Header & CSV Export Toolbar */}
      <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-center">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-foreground">
            Tổng quan hệ thống
          </h1>
          <p className="mt-1 text-sm text-muted-foreground">
            Theo dõi số liệu người dùng, tài liệu theo danh mục và xuất báo cáo
            CSV.
          </p>
        </div>

        <div className="flex flex-wrap gap-2">
          <Button
            variant="outline"
            onClick={handleExportUsers}
            disabled={exportingUsers}
          >
            {exportingUsers ? (
              <Loader2 className="h-4 w-4 animate-spin" />
            ) : (
              <Download className="h-4 w-4" />
            )}
            Xuất CSV Người dùng
          </Button>

          <Button
            onClick={handleExportDocsByCategory}
            disabled={exportingDocs}
          >
            {exportingDocs ? (
              <Loader2 className="h-4 w-4 animate-spin" />
            ) : (
              <FileSpreadsheet className="h-4 w-4" />
            )}
            Xuất CSV Tài liệu theo danh mục
          </Button>
        </div>
      </div>

      {/* KPI Stat Cards */}
      {statsError ? (
        <ErrorState
          title="Không thể tải số liệu tổng quan"
          description={statsError}
          onRetry={loadStats}
          retrying={loadingStats}
          className="py-8"
        />
      ) : (
        <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
          {statCards.map((item) => {
            const Icon = item.icon;
            return (
              <Card
                key={item.label}
                className={`border-t-2 ${item.accentBorder} transition-shadow hover:shadow-sm`}
              >
                <CardContent className="flex items-center justify-between p-5 sm:p-6">
                  <div>
                    <p className="text-sm font-medium text-muted-foreground">
                      {item.label}
                    </p>
                    {loadingStats ? (
                      <Skeleton className="mt-2 h-8 w-20" />
                    ) : (
                      <p className="mt-1.5 text-3xl font-bold tracking-tight text-foreground">
                        {formatNumber(item.value)}
                      </p>
                    )}
                  </div>
                  <div
                    className={`flex h-12 w-12 shrink-0 items-center justify-center rounded-xl ${item.iconBg}`}
                  >
                    <Icon className="h-6 w-6" />
                  </div>
                </CardContent>
              </Card>
            );
          })}
        </div>
      )}

      {/* Documents by Category Chart */}
      <Card>
        <CardHeader className="flex flex-col gap-4 lg:flex-row lg:items-end lg:justify-between">
          <div>
            <CardTitle className="flex items-center gap-2">
              <BarChart3 className="h-5 w-5 text-primary" />
              Số lượng tài liệu theo danh mục
            </CardTitle>
            <CardDescription className="mt-1">
              Phân bổ kho tài liệu hiện có; có thể lọc theo ngày tạo tài liệu.
            </CardDescription>
          </div>

          <form
            onSubmit={handleApplyDateFilter}
            className="grid grid-cols-2 items-end gap-2 sm:flex sm:flex-wrap"
          >
            <div className="space-y-1">
              <Label htmlFor="start-date" className="text-xs">
                Từ ngày
              </Label>
              <Input
                id="start-date"
                type="date"
                value={startDate}
                onChange={(e) => setStartDate(e.target.value)}
                className="h-9 w-full text-xs sm:w-36"
              />
            </div>
            <div className="space-y-1">
              <Label htmlFor="end-date" className="text-xs">
                Đến ngày
              </Label>
              <Input
                id="end-date"
                type="date"
                value={endDate}
                onChange={(e) => setEndDate(e.target.value)}
                className="h-9 w-full text-xs sm:w-36"
              />
            </div>
            <div className="col-span-2 flex items-center gap-2 sm:col-span-1">
              <Button
                type="submit"
                size="sm"
                variant="secondary"
                className="h-9 flex-1 sm:flex-none"
              >
                <Filter className="h-3.5 w-3.5" />
                Lọc
              </Button>
              {(startDate || endDate) && (
                <Button
                  type="button"
                  size="sm"
                  variant="ghost"
                  className="h-9"
                  onClick={handleResetDateFilter}
                  aria-label="Đặt lại bộ lọc ngày"
                >
                  <RotateCcw className="h-3.5 w-3.5" />
                </Button>
              )}
            </div>
          </form>
        </CardHeader>

        <CardContent>
          {loadingChart ? (
            <Skeleton className="h-[340px] w-full rounded-lg" />
          ) : chartError ? (
            <ErrorState
              title="Không thể tải biểu đồ thống kê"
              description={chartError}
              onRetry={() => loadCategoryStats(buildDateParams())}
              retrying={loadingChart}
              className="border-0 py-10 shadow-none"
            />
          ) : (
            <CategoryChart data={categoryStats} />
          )}
        </CardContent>
      </Card>
    </div>
  );
}
