export type BusinessLineStatus = 'ACTIVE' | 'INACTIVE';

export interface BusinessLine {
  id: string;
  name: string;
  description?: string | null;
  status: BusinessLineStatus;
  hasDealSide: boolean;
  usesFaPipeline?: boolean; // its deals live in the FA Pipeline
  createdBy: string;
  createdDate: string; // YYYY-MM-DD or ISO
  updatedBy: string;
  updatedDate: string; // YYYY-MM-DD or ISO
}

export interface BusinessLineListItem extends BusinessLine {
  accountCount: number;
}

export interface BusinessLineOption {
  id: string;
  name: string;
  hasDealSide: boolean;
  usesFaPipeline?: boolean; // its deals live in the FA Pipeline
}

export interface CreateBusinessLineDTO {
  name: string;
  description?: string | null;
  status?: BusinessLineStatus;
  hasDealSide: boolean;
}

export interface UpdateBusinessLineDTO {
  name?: string;
  description?: string | null;
  status?: BusinessLineStatus;
  hasDealSide?: boolean;
  confirmClearDealSide?: boolean;
}

export interface BusinessLineFilters {
  q?: string;
  status?: string;
  hasDealSide?: string;
  sort?: string;
  page?: number;
  size?: number;
}

export interface PaginatedBusinessLinesResponse {
  content: BusinessLineListItem[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface BusinessLineConflictError {
  status: 409;
  error: string;
  message: string;
  affectedAccounts?: number;
  errors?: Array<{ field: string; message: string }>;
}
