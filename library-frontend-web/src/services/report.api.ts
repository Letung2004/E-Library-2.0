import { apiClient, type ApiResult } from "@/lib/api-client";
import type {
  CategoryDocumentCountDto,
  DashboardStatsDto,
  ReportDateRangeParams,
} from "@/types";

export const reportApi = {
  getDashboardStats(): Promise<ApiResult<DashboardStatsDto>> {
    return apiClient.get<DashboardStatsDto>("/reports/dashboard");
  },

  getDocumentsByCategory(
    params: ReportDateRangeParams = {}
  ): Promise<ApiResult<CategoryDocumentCountDto[]>> {
    return apiClient.get<CategoryDocumentCountDto[]>(
      "/reports/documents-by-category",
      {
        startDate: params.startDate || undefined,
        endDate: params.endDate || undefined,
      }
    );
  },

  exportUsersCsv(): Promise<string> {
    return apiClient.downloadBlob("/reports/export/users", "users_report.csv");
  },

  exportDocumentsByCategoryCsv(
    params: ReportDateRangeParams = {}
  ): Promise<string> {
    return apiClient.downloadBlob(
      "/reports/export/documents-by-category",
      "report_docs_by_category.csv",
      {
        startDate: params.startDate || undefined,
        endDate: params.endDate || undefined,
      }
    );
  },
};
