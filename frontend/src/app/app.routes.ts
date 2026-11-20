import { Routes } from '@angular/router';
import { authGuard, invitadoGuard } from './core/auth';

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
  { path: '**', redirectTo: 'busqueda' },
];
