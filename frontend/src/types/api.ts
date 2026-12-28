export interface ApiErrorBody {
  error: string;
  details?: string[];
}

export interface CsrfResponse {
  token: string;
}

export interface HealthResponse {
  status: string;
  application: string;
}

export interface DepartmentScope {
  id: number;
  name: string;
  code: string;
}

/** Matches backend MeService.CurrentProfile */
export interface CurrentProfile {
  employeeId: number;
  email: string;
  firstName: string;
  lastName: string;
  employeeNumber: string;
  jobTitle: string | null;
  employmentStatus: string;
  department: DepartmentScope | null;
  roles: string[];
  permissions: string[];
}

export interface LoginRequest {
  email: string;
  password: string;
}

/** Matches Spring Data Page<T> JSON serialization */
export interface PageResponse<T> {
  content: T[];
  totalElements: number;
  totalPages: number;
  number: number;
  size: number;
  first: boolean;
  last: boolean;
  empty: boolean;
  numberOfElements: number;
}
