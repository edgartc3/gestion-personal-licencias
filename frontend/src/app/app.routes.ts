import { Routes } from '@angular/router';
import { adminGuard, authGuard, invitadoGuard } from './core/auth';

export const routes: Routes = [
  { path: '', pathMatch: 'full', redirectTo: 'busqueda' },
  {
    path: 'login',
    canActivate: [invitadoGuard],
    title: 'Iniciar sesión – Gestión de Personal',
    loadComponent: () => import('./paginas/login/login').then((m) => m.Login),
  },
  {
    path: 'busqueda',
    canActivate: [authGuard],
    title: 'Búsqueda de personal – Gestión de Personal',
    loadComponent: () => import('./paginas/busqueda/busqueda').then((m) => m.Busqueda),
  },
  {
    path: 'trabajadores/:id',
    canActivate: [authGuard],
    title: 'Detalle del trabajador – Gestión de Personal',
    loadComponent: () => import('./paginas/detalle/detalle').then((m) => m.Detalle),
  },
  {
    path: 'feriados',
    canActivate: [authGuard, adminGuard],
    title: 'Feriados – Gestión de Personal',
    loadComponent: () => import('./paginas/feriados/feriados').then((m) => m.Feriados),
  },
  {
    path: 'usuarios',
    canActivate: [authGuard, adminGuard],
    title: 'Usuarios – Gestión de Personal',
    loadComponent: () => import('./paginas/usuarios/usuarios').then((m) => m.Usuarios),
  },
  { path: '**', redirectTo: 'busqueda' },
];
