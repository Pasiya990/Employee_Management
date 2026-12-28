export type EmploymentStatus =
  | 'ACTIVE'
  | 'INACTIVE'
  | 'ON_LEAVE'
  | 'RESIGNED'
  | 'TERMINATED';

export const EMPLOYMENT_STATUSES: EmploymentStatus[] = [
  'ACTIVE',
  'INACTIVE',
  'ON_LEAVE',
  'RESIGNED',
  'TERMINATED',
];

/** Matches EmployeeController.View */
export interface EmployeeView {
  id: number;
  employeeNumber: string;
  firstName: string;
  lastName: string;
  email: string;
  phone: string | null;
  jobTitle: string | null;
  employmentStatus: EmploymentStatus;
  dateJoined: string;
  dateLeft: string | null;
}

/** Matches EmployeeController.Body (create) */
export interface CreateEmployeeRequest {
  employeeNumber: string;
  firstName: string;
  lastName: string;
  email: string;
  phone?: string;
  jobTitle?: string;
  employmentStatus: EmploymentStatus;
  dateJoined: string;
  dateLeft?: string | null;
  departmentId: number;
}

/** Matches EmployeeController.UpdateBody (update) */
export interface UpdateEmployeeRequest {
  employeeNumber: string;
  firstName: string;
  lastName: string;
  email: string;
  phone?: string;
  jobTitle?: string;
  employmentStatus: EmploymentStatus;
  dateJoined: string;
  dateLeft?: string | null;
}

/** Matches MembershipService.Transfer (note snake_case JSON properties) */
export interface DepartmentTransferRequest {
  new_department_id: number;
  transfer_date: string;
  reason?: string;
}

/** Matches MembershipService.History */
export interface MembershipHistoryView {
  departmentName: string;
  departmentCode: string;
  startDate: string;
  endDate: string | null;
  current: boolean;
}

/** Matches DepartmentController.View */
export interface DepartmentView {
  id: number;
  organizationId: number;
  name: string;
  code: string;
  description: string | null;
  active: boolean;
}

/** Matches DepartmentController.Body */
export interface DepartmentRequest {
  organizationId: number;
  name: string;
  code: string;
  description?: string;
}

/** Matches OrganizationController.View */
export interface OrganizationView {
  id: number;
  name: string;
  code: string;
  address: string | null;
  contactEmail: string | null;
  contactPhone: string | null;
  active: boolean;
}

/** Matches RoleAssignmentService.View */
export interface RoleAssignmentView {
  id: number;
  roleCode: string;
  roleName: string;
  departmentId: number | null;
  departmentName: string | null;
  startDate: string;
  endDate: string | null;
  active: boolean;
}

/** Matches RoleAssignmentService.Request */
export interface AssignRoleRequest {
  roleId: number;
  departmentId: number | null;
  startDate: string;
}

/** Matches RoleManagementService.RoleView */
export interface RoleView {
  id: number;
  name: string;
  code: string;
  description: string | null;
  active: boolean;
}
