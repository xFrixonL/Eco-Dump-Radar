import type {
  ApiResponse,
  AuthUser,
  CreateReportPayload,
  Role,
  WasteReport,
} from '../types/api';

const API_BASE_URL =
  import.meta.env.VITE_API_BASE_URL || 'http://localhost:9000/api/v1';

async function request<T>(
  endpoint: string,
  options: RequestInit = {}
): Promise<T> {
  const response = await fetch(`${API_BASE_URL}${endpoint}`, {
    ...options,
    headers: {
      'Content-Type': 'application/json',
      ...(options.headers || {}),
    },
  });

  const body: ApiResponse<T> = await response.json();
  if (!response.ok || !body.success) {
    throw new Error(body.message || 'Unexpected API error');
  }
  return body.data;
}

export const authApi = {
  login: (email: string, password: string) =>
    request<AuthUser>('/auth/login', {
      method: 'POST',
      body: JSON.stringify({ email, password }),
    }),

  register: (
    fullName: string,
    email: string,
    password: string,
    role: Role
  ) =>
    request<AuthUser>('/auth/register', {
      method: 'POST',
      body: JSON.stringify({ fullName, email, password, role }),
    }),
};

export const reportsApi = {
  getAll: (token: string) =>
    request<WasteReport[]>('/reports', {
      method: 'GET',
      headers: { Authorization: `Bearer ${token}` },
    }),

  create: (token: string, payload: CreateReportPayload) =>
    request<WasteReport>('/reports', {
      method: 'POST',
      headers: { Authorization: `Bearer ${token}` },
      body: JSON.stringify(payload),
    }),
};