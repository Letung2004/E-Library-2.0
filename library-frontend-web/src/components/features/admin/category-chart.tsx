"use client";

import React from "react";
import {
  Bar,
  BarChart,
  CartesianGrid,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from "recharts";
import type { CategoryDocumentCountDto } from "@/types";
import { EmptyState } from "@/components/common/empty-state";
import { BarChart3 } from "lucide-react";

interface CategoryChartProps {
  data: CategoryDocumentCountDto[];
}

function truncateAxisLabel(value: string, maxLength = 14): string {
  if (value.length <= maxLength) return value;
  return `${value.slice(0, maxLength - 1)}…`;
}

export function CategoryChart({ data }: CategoryChartProps) {
  if (!data || data.length === 0) {
    return (
      <EmptyState
        icon={<BarChart3 className="h-6 w-6" />}
        title="Chưa có dữ liệu thống kê"
        description="Không có tài liệu nào trong khoảng thời gian hoặc danh mục đã chọn."
        className="border-0 py-10"
      />
    );
  }

  return (
    <div className="h-[340px] w-full">
      <ResponsiveContainer width="100%" height="100%">
        <BarChart
          data={data}
          margin={{ top: 12, right: 16, left: -8, bottom: 20 }}
        >
          <CartesianGrid strokeDasharray="3 3" stroke="#e2e8f0" vertical={false} />
          <XAxis
            dataKey="categoryName"
            tick={{ fontSize: 12, fill: "#475569" }}
            tickFormatter={(value: string) => truncateAxisLabel(value)}
            interval={0}
            angle={data.length > 4 ? -20 : 0}
            textAnchor={data.length > 4 ? "end" : "middle"}
            height={data.length > 4 ? 64 : 36}
          />
          <YAxis
            allowDecimals={false}
            tick={{ fontSize: 12, fill: "#475569" }}
          />
          <Tooltip
            cursor={{ fill: "#eef2ff" }}
            contentStyle={{
              borderRadius: "10px",
              border: "1px solid #e2e8f0",
              boxShadow: "0 4px 12px rgba(15, 23, 42, 0.08)",
              fontSize: "13px",
            }}
            formatter={(value) => [`${value} tài liệu`, "Số lượng"]}
          />
          <Bar
            dataKey="documentCount"
            name="Số lượng tài liệu"
            fill="#4f46e5"
            radius={[6, 6, 0, 0]}
            maxBarSize={56}
          />
        </BarChart>
      </ResponsiveContainer>
    </div>
  );
}
