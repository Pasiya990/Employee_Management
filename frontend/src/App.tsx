import { BrowserRouter, Route, Routes } from 'react-router-dom';
import { QueryClientProvider } from '@tanstack/react-query';
import { queryClient } from '@/lib/queryClient';
import { ErrorBoundary } from '@/components/ErrorBoundary';
import { ToastProvider } from '@/context/ToastContext';
import { AuthProvider } from '@/context/AuthContext';
import {
  RedirectIfAuthenticated,
  RequireAuth,
  RequirePermission,
} from '@/components/auth/RouteGuards';
import { AppLayout } from '@/components/layout/AppLayout';
import { LoginPage } from '@/pages/LoginPage';
import { DashboardPage } from '@/pages/DashboardPage';
import { EmployeesPage } from '@/pages/EmployeesPage';
import { EmployeeDetailPage } from '@/pages/EmployeeDetailPage';
import { DepartmentsPage } from '@/pages/DepartmentsPage';
import { DepartmentDetailPage } from '@/pages/DepartmentDetailPage';
import { ProjectsPage } from '@/pages/ProjectsPage';
import { ProjectDetailPage } from '@/pages/ProjectDetailPage';
import { TasksPage } from '@/pages/TasksPage';
import { TaskDetailPage } from '@/pages/TaskDetailPage';
import { DocumentsPage } from '@/pages/DocumentsPage';
import { DocumentDetailPage } from '@/pages/DocumentDetailPage';
import { PerformancePage } from '@/pages/PerformancePage';
import { PerformanceReviewDetailPage } from '@/pages/PerformanceReviewDetailPage';
import { NotificationsPage } from '@/pages/NotificationsPage';
import { AuditLogsPage } from '@/pages/AuditLogsPage';
import { NotFoundPage } from '@/pages/NotFoundPage';

function AppRoutes() {
  return (
    <Routes>
      <Route
        path="/login"
        element={
          <RedirectIfAuthenticated>
            <LoginPage />
          </RedirectIfAuthenticated>
        }
      />
      <Route
        element={
          <RequireAuth>
            <AppLayout />
          </RequireAuth>
        }
      >
        <Route path="/" element={<DashboardPage />} />
        <Route
          path="/employees"
          element={
            <RequirePermission permission="EMPLOYEE_VIEW">
              <EmployeesPage />
            </RequirePermission>
          }
        />
        <Route
          path="/employees/:id"
          element={
            <RequirePermission permission="EMPLOYEE_VIEW">
              <EmployeeDetailPage />
            </RequirePermission>
          }
        />
        <Route
          path="/departments"
          element={
            <RequirePermission permission="DEPARTMENT_VIEW">
              <DepartmentsPage />
            </RequirePermission>
          }
        />
        <Route
          path="/departments/:id"
          element={
            <RequirePermission permission="DEPARTMENT_VIEW">
              <DepartmentDetailPage />
            </RequirePermission>
          }
        />
        <Route
          path="/projects"
          element={
            <RequirePermission permission="PROJECT_VIEW">
              <ProjectsPage />
            </RequirePermission>
          }
        />
        <Route
          path="/projects/:id"
          element={
            <RequirePermission permission="PROJECT_VIEW">
              <ProjectDetailPage />
            </RequirePermission>
          }
        />
        <Route
          path="/tasks"
          element={
            <RequirePermission permission="TASK_VIEW">
              <TasksPage />
            </RequirePermission>
          }
        />
        <Route
          path="/tasks/:id"
          element={
            <RequirePermission permission="TASK_VIEW">
              <TaskDetailPage />
            </RequirePermission>
          }
        />
        <Route path="/documents" element={<DocumentsPage />} />
        <Route path="/documents/:id" element={<DocumentDetailPage />} />
        <Route
          path="/performance"
          element={
            <RequirePermission permission="PERFORMANCE_VIEW">
              <PerformancePage />
            </RequirePermission>
          }
        />
        <Route
          path="/performance/reviews/:reviewId"
          element={
            <RequirePermission permission="PERFORMANCE_VIEW">
              <PerformanceReviewDetailPage />
            </RequirePermission>
          }
        />
        <Route path="/notifications" element={<NotificationsPage />} />
        <Route
          path="/audit-logs"
          element={
            <RequirePermission permission="AUDIT_VIEW">
              <AuditLogsPage />
            </RequirePermission>
          }
        />
        <Route path="*" element={<NotFoundPage />} />
      </Route>
    </Routes>
  );
}

export default function App() {
  return (
    <ErrorBoundary>
      <QueryClientProvider client={queryClient}>
        <ToastProvider>
          <AuthProvider>
            <BrowserRouter>
              <AppRoutes />
            </BrowserRouter>
          </AuthProvider>
        </ToastProvider>
      </QueryClientProvider>
    </ErrorBoundary>
  );
}
