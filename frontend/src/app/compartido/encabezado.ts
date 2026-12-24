import { Component, inject } from '@angular/core';
import { RouterLink, RouterLinkActive } from '@angular/router';
import { AuthService } from '../core/auth';
import { Icono } from './iconos';
import { Logo } from './logo';

@Component({
  selector: 'app-encabezado',
  imports: [Logo, Icono, RouterLink, RouterLinkActive],
  template: `
    <header>
      <a class="marca" routerLink="/busqueda">
        <app-logo [tamano]="40" />
        <div>
          <strong>RED DE SALUD HUAMANGA</strong>
          <span>Gestión de Personal · Registro de licencias y vacaciones</span>
        </div>
      </a>
      @if (auth.sesion(); as s) {
        <div class="usuario">
          @if (auth.esAdmin()) {
            <a class="enlace" routerLink="/feriados" routerLinkActive="activo" ariaCurrentWhenActive="page" title="Gestionar feriados">
              <app-icono nombre="calendario" [tamano]="16" /> <span>Feriados</span>
            </a>
            <a class="enlace" routerLink="/usuarios" routerLinkActive="activo" ariaCurrentWhenActive="page" title="Gestionar usuarios">
              <app-icono nombre="usuarios" [tamano]="16" /> <span>Usuarios</span>
            </a>
          }
          <span class="avatar">{{ s.iniciales }}</span>
          <span class="nombre" [title]="s.establecimiento ?? ''">{{ s.username }}{{ s.establecimiento ? ' · ' + s.establecimiento : '' }}</span>
          <button type="button" class="salir" (click)="auth.logout()" title="Cerrar sesión" aria-label="Cerrar sesión">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4"/><path d="m16 17 5-5-5-5"/><path d="M21 12H9"/></svg>
          </button>
        </div>
      }
    </header>
  `,
  styles: `
    header { height: 64px; background: var(--primary-900); color: #fff; display: flex; align-items: center;
      justify-content: space-between; padding: 0 32px; }
    .marca { display: flex; align-items: center; gap: 12px; color: inherit; text-decoration: none; }
    .marca strong { display: block; font-size: 15px; font-weight: 700; }
    .marca span { display: block; font-size: 12px; color: #d4e6f8; }
    .usuario { display: flex; align-items: center; gap: 10px; }
    .enlace { display: inline-flex; align-items: center; gap: 6px; padding: 7px 12px; border-radius: 8px;
      color: #fff; font-size: 13px; font-weight: 600; text-decoration: none; }
    .enlace:hover, .enlace.activo { background: rgba(255,255,255,.15); }
    .avatar { width: 32px; height: 32px; border-radius: 50%; background: var(--accent-600); display: flex;
      align-items: center; justify-content: center; font-size: 12px; font-weight: 700; }
    .nombre { font-size: 13px; font-weight: 500; max-width: 340px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
    .salir { margin-left: 6px; width: 32px; height: 32px; border-radius: 8px; border: 0; background: rgba(255,255,255,.1);
      color: #fff; display: flex; align-items: center; justify-content: center; }
    .salir:hover { background: rgba(255,255,255,.2); }
    .salir svg { width: 16px; height: 16px; }
    @media (max-width: 700px) { .marca span, .nombre, .enlace span { display: none; } header { padding: 0 16px; } }
  `,
})
export class Encabezado {
  protected readonly auth = inject(AuthService);
}
