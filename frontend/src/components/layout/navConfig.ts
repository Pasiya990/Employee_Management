import {
  Bell,
  Building2,
  CheckSquare,
  FileText,
  FolderKanban,
  LayoutDashboard,
  ShieldCheck,
  TrendingUp,
  Users,
  type LucideIcon,
} from 'lucide-react';

export interface NavItem {
  label: string;
  path: string;
  icon: LucideIcon;
  /** Optional backend permission code required to display this item. */
  requiredPermission?: string;
}

export const navItems: NavItem[] = [
  { label: 'Dashboard', path: '/', icon: LayoutDashboard },
  { label: 'Employees', path: '/employees', icon: Users, requiredPermission: 'EMPLOYEE_VIEW' },
  {
    label: 'Departments',
    path: '/departments',
    icon: Building2,
    requiredPermission: 'DEPARTMENT_VIEW',
  },
  {
    label: 'Projects',
    path: '/projects',
    icon: FolderKanban,
    requiredPermission: 'PROJECT_VIEW',
  },
  { label: 'Tasks', path: '/tasks', icon: CheckSquare, requiredPermission: 'TASK_VIEW' },
  { label: 'Documents', path: '/documents', icon: FileText },
  {
    label: 'Performance',
    path: '/performance',
    icon: TrendingUp,
    requiredPermission: 'PERFORMANCE_VIEW',
  },
  { label: 'Notifications', path: '/notifications', icon: Bell },
  {
    label: 'Audit Logs',
    path: '/audit-logs',
    icon: ShieldCheck,
    requiredPermission: 'AUDIT_VIEW',
  },
];
