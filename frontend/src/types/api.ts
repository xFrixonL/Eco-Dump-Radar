export type Role = 'CITIZEN' | 'MUNICIPAL_ADMIN' | 'FIELD_OPERATOR' | 'SUPER_ADMIN';
export type ReportSeverity = 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL';

export interface ApiResponse<T> {
  success: boolean;
  message: string;
  data: T;
  timestamp: string;
}

export interface AuthUser {
  userId: string;
  fullName: string;
  email: string;
  role: Role;
  accessToken: string;
}

export interface WasteReport {
  id: string;
  reporterId: string;
  reporterEmail: string;
  latitude: number;
  longitude: number;
  addressReference: string;
  description: string;
  imageUrl?: string;
  severity: ReportSeverity;
  status: string;
  createdAt: string;
}

export interface CreateReportPayload {
  latitude: number;
  longitude: number;
  addressReference: string;
  description: string;
  imageUrl?: string;
  severity: ReportSeverity;
}