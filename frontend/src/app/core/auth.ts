import { HttpClient, HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { catchError, firstValueFrom, throwError } from 'rxjs';
import { Sesion } from './modelos';

const CLAVE = 'gp.sesion';

function leerSesion(): Sesion | null {
  try {
    const s = sessionStorage.getItem(CLAVE);
    return s ? (JSON.parse(s) as Sesion) : null;
  } catch {
    return null;
  }
}

/** Sesión del usuario: se guarda en sessionStorage (se cierra al cerrar el navegador). */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);

  readonly sesion = signal<Sesion | null>(leerSesion());
  readonly autenticado = computed(() => this.sesion() !== null);
  readonly esAdmin = computed(() => this.sesion()?.rol === 'ADMIN');

  async login(username: string, password: string): Promise<void> {
    const s = await firstValueFrom(this.http.post<Sesion>('/api/auth/login', { username, password }));
    this.guardar(s);
  }

  async logout(): Promise<void> {
    try {
      await firstValueFrom(this.http.post('/api/auth/logout', {}));
    } catch {
      /* la sesión ya no existe en el servidor */
    }
    this.cerrarLocal();
  }

  cerrarLocal(): void {
    this.guardar(null);
    this.router.navigate(['/login']);
  }

  private guardar(s: Sesion | null): void {
    this.sesion.set(s);
    try {
      if (s) sessionStorage.setItem(CLAVE, JSON.stringify(s));
      else sessionStorage.removeItem(CLAVE);
    } catch {
      /* almacenamiento no disponible: la sesión vive solo en memoria */
    }
  }
}

/** Agrega el token a cada petición y vuelve al login si la sesión expiró. */
export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const auth = inject(AuthService);
  const token = auth.sesion()?.token;
  const conToken = token ? req.clone({ setHeaders: { Authorization: `Bearer ${token}` } }) : req;
  return next(conToken).pipe(
    catchError((e: HttpErrorResponse) => {
      if (e.status === 401 && !req.url.endsWith('/auth/login')) auth.cerrarLocal();
      return throwError(() => e);
    }),
  );
};

export const authGuard: CanActivateFn = () =>
  inject(AuthService).autenticado() ? true : inject(Router).createUrlTree(['/login']);

/** Va después de authGuard: los usuarios normales vuelven a la búsqueda. */
export const adminGuard: CanActivateFn = () =>
  inject(AuthService).esAdmin() ? true : inject(Router).createUrlTree(['/busqueda']);

export const invitadoGuard: CanActivateFn = () =>
  inject(AuthService).autenticado() ? inject(Router).createUrlTree(['/busqueda']) : true;
