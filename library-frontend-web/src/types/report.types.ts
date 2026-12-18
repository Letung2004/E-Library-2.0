export interface DashboardStatsDto {
  totalUsers: number;
  totalDocuments: number;
  totalCategories: number;
}

export interface CategoryDocumentCountDto {
  categoryName: string;
  documentCount: number;
}

export interface ReportDateRangeParams {
  startDate?: string;
  endDate?: string;
}
