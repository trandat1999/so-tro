import { Routes } from '@angular/router';
import { authGuard, guestGuard } from './core/auth/auth.guard';
import { adminGuard } from './features/admin/admin.guard';


// Mọi màn hình nạp lười (lazy) để lần mở đầu tiên trên điện thoại nhẹ và nhanh.
export const routes: Routes = [
  {
    path: 'dang-nhap',
    canActivate: [guestGuard],
    loadComponent: () => import('./features/auth/login.page').then((m) => m.LoginPage),
  },
  {
    path: 'dang-ky',
    canActivate: [guestGuard],
    loadComponent: () => import('./features/auth/register.page').then((m) => m.RegisterPage),
  },
  {
    path: 'quen-mat-khau',
    canActivate: [guestGuard],
    loadComponent: () =>
      import('./features/auth/forgot-password.page').then((m) => m.ForgotPasswordPage),
  },
  {
    path: 'quan-tri/dang-nhap',
    loadComponent: () => import('./features/admin/admin-login.page').then((m) => m.AdminLoginPage),
  },
  {
    path: 'quan-tri',
    loadComponent: () => import('./features/admin/admin-shell.component').then((m) => m.AdminShellComponent),
    canActivate: [adminGuard],
    children: [
      {
        path: '',
        pathMatch: 'full',
        loadComponent: () =>
          import('./features/admin/admin-dashboard.page').then((m) => m.AdminDashboardPage),
      },
      {
        path: 'chu-tro',
        loadComponent: () =>
          import('./features/admin/admin-owners.page').then((m) => m.AdminOwnersPage),
      },
      {
        path: 'chu-tro/:id',
        loadComponent: () =>
          import('./features/admin/admin-owner.page').then((m) => m.AdminOwnerPage),
      },
    ],
  },
  {
    path: 'dieu-khoan',
    loadComponent: () => import('./features/legal/terms.page').then((m) => m.TermsPage),
  },
  {
    path: 'chinh-sach',
    loadComponent: () => import('./features/legal/privacy.page').then((m) => m.PrivacyPage),
  },
  {
    // Trang công khai cho khách thuê: ngoài authGuard và ngoài khung chủ trọ (không menu, không đăng nhập).
    path: 'xem-hoa-don/:token',
    loadComponent: () =>
      import('./features/public-invoice/public-invoice.page').then((m) => m.PublicInvoicePage),
  },
  {
    path: '',
    canActivate: [authGuard],
    loadComponent: () => import('./layout/shell.component').then((m) => m.ShellComponent),
    children: [
      {
        path: '',
        pathMatch: 'full',
        loadComponent: () =>
          import('./features/dashboard/dashboard.page').then((m) => m.DashboardPage),
      },
      {
        path: 'phong',
        loadComponent: () => import('./features/rooms/rooms.page').then((m) => m.RoomsPage),
      },
      {
        path: 'co-so/:propertyId/phong/:roomId',
        loadComponent: () =>
          import('./features/rooms/room-detail.page').then((m) => m.RoomDetailPage),
      },
      {
        path: 'hop-dong/moi',
        loadComponent: () =>
          import('./features/contracts/contract-form.page').then((m) => m.ContractFormPage),
      },
      {
        path: 'hop-dong/:id/sua',
        loadComponent: () =>
          import('./features/contracts/contract-form.page').then((m) => m.ContractFormPage),
      },
      {
        path: 'chot-so',
        loadComponent: () => import('./features/meters/meters.page').then((m) => m.MetersPage),
      },
      {
        path: 'hoa-don',
        loadComponent: () =>
          import('./features/invoices/invoices.page').then((m) => m.InvoicesPage),
      },
      {
        path: 'cong-no',
        loadComponent: () => import('./features/invoices/debts.page').then((m) => m.DebtsPage),
      },
      {
        path: 'hoa-don/:id',
        loadComponent: () =>
          import('./features/invoices/invoice-detail.page').then((m) => m.InvoiceDetailPage),
      },
      {
        path: 'khach-thue',
        loadComponent: () => import('./features/tenants/tenants.page').then((m) => m.TenantsPage),
      },
      {
        path: 'cai-dat',
        loadComponent: () =>
          import('./features/settings/settings.page').then((m) => m.SettingsPage),
      },
    ],
  },
  { path: '**', redirectTo: '' },
];
