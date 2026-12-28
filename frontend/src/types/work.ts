export type ProjectStatus =
  | 'PLANNED'
  | 'ACTIVE'
  | 'ON_HOLD'
  | 'COMPLETED'
  | 'CANCELLED';

export const PROJECT_STATUSES: ProjectStatus[] = [
  'PLANNED',
  'ACTIVE',
  'ON_HOLD',
  'COMPLETED',
  'CANCELLED',
];

export interface ProjectDepartmentView {
  id: number;
  code: string;
  name: string;
}

/** Matches ProjectService.View */
export interface ProjectView {
  id: number;
  name: string;
  code: string;
  description: string | null;
  objectives: string | null;
  ownerDepartmentId: number;
  ownerDepartmentName: string;
  participatingDepartments: ProjectDepartmentView[];
  startDate: string;
  expectedEndDate: string;
  actualCompletionDate: string | null;
  status: ProjectStatus;
  active: boolean;
}

/** Matches ProjectService.CreateRequest */
export interface CreateProjectRequest {
  name: string;
  code: string;
  description?: string;
  objectives?: string;
  ownerDepartmentId: number;
  participatingDepartmentIds: number[];
  startDate: string;
  expectedEndDate: string;
  actualCompletionDate?: string | null;
  status: ProjectStatus;
}

/** Matches ProjectService.UpdateRequest */
export interface UpdateProjectRequest {
  name: string;
  code: string;
  description?: string;
  objectives?: string;
  ownerDepartmentId: number;
  startDate: string;
  expectedEndDate: string;
  actualCompletionDate?: string | null;
}

/** Matches ProjectService.DepartmentRequest */
export interface ProjectDepartmentsRequest {
  departmentIds: number[];
}

export type TaskStatus =
  | 'TODO'
  | 'IN_PROGRESS'
  | 'BLOCKED'
  | 'IN_REVIEW'
  | 'REJECTED'
  | 'COMPLETED'
  | 'CANCELLED';

export const TASK_STATUSES: TaskStatus[] = [
  'TODO',
  'IN_PROGRESS',
  'BLOCKED',
  'IN_REVIEW',
  'REJECTED',
  'COMPLETED',
  'CANCELLED',
];

export type TaskPriority = 'LOW' | 'MEDIUM' | 'HIGH' | 'URGENT';

export const TASK_PRIORITIES: TaskPriority[] = ['LOW', 'MEDIUM', 'HIGH', 'URGENT'];

/** Matches TaskService.View */
export interface TaskView {
  id: number;
  code: string;
  name: string;
  description: string | null;
  projectId: number | null;
  ownerDepartmentId: number;
  collaboratingDepartmentIds: number[];
  assigneeEmployeeIds: number[];
  taskLeadEmployeeId: number | null;
  dueDate: string | null;
  status: TaskStatus;
  priority: TaskPriority;
  active: boolean;
  approvedByEmployeeId: number | null;
  approvedAt: string | null;
}

/** Matches TaskService.CreateRequest */
export interface CreateTaskRequest {
  code: string;
  name: string;
  description?: string;
  projectId?: number | null;
  ownerDepartmentId: number;
  collaboratingDepartmentIds: number[];
  assigneeEmployeeIds: number[];
  taskLeadEmployeeId?: number | null;
  dueDate?: string | null;
  priority: TaskPriority;
}

/** Matches TaskService.UpdateRequest */
export interface UpdateTaskRequest {
  name: string;
  description?: string;
  dueDate?: string | null;
  priority: TaskPriority;
}

/** Matches TaskService.CollaborationRequest */
export interface TaskCollaborationRequest {
  departmentIds: number[];
  assigneeEmployeeIds: number[];
  taskLeadEmployeeId?: number | null;
}

/** Matches TaskService.HistoryView */
export interface TaskHistoryView {
  fromStatus: TaskStatus | null;
  toStatus: TaskStatus;
  actorEmployeeId: number | null;
  comment: string | null;
  changedAt: string;
}

/** Allowed direct status transitions via PATCH /api/v1/tasks/{id}/status */
export const TASK_DIRECT_TRANSITIONS: Record<TaskStatus, TaskStatus[]> = {
  TODO: ['IN_PROGRESS', 'CANCELLED'],
  IN_PROGRESS: ['BLOCKED', 'CANCELLED'],
  BLOCKED: ['IN_PROGRESS', 'CANCELLED'],
  REJECTED: ['IN_PROGRESS', 'CANCELLED'],
  IN_REVIEW: [],
  COMPLETED: [],
  CANCELLED: [],
};

/** Allowed project status transitions via PATCH /api/v1/projects/{id}/status */
export const PROJECT_TRANSITIONS: Record<ProjectStatus, ProjectStatus[]> = {
  PLANNED: ['ACTIVE', 'CANCELLED'],
  ACTIVE: ['ON_HOLD', 'COMPLETED', 'CANCELLED'],
  ON_HOLD: ['ACTIVE', 'CANCELLED'],
  COMPLETED: [],
  CANCELLED: [],
};
