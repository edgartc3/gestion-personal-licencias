import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { ErrorApi, PeriodoVacaciones, Registro, RegistroRequest, Resumen, TipoRegistro, Trabajador } from './modelos';

/** Acceso a la API REST del backend Spring Boot (vía el proxy /api de Angular). */
@Injectable({ providedIn: 'root' })
export class ApiService {
  private readonly http = inject(HttpClient);
  private tiposCache?: Promise<TipoRegistro[]>;

  tipos(): Promise<TipoRegistro[]> {
    this.tiposCache ??= firstValueFrom(this.http.get<TipoRegistro[]>('/api/tipos-registro'));
    return this.tiposCache;
  }

  buscarTrabajadores(q: string): Promise<Trabajador[]> {
    return firstValueFrom(this.http.get<Trabajador[]>('/api/trabajadores', { params: { q } }));
  }

  trabajador(id: number): Promise<Trabajador> {
    return firstValueFrom(this.http.get<Trabajador>(`/api/trabajadores/${id}`));
  }

  resumen(id: number, anio: number, mes: number): Promise<Resumen> {
    return firstValueFrom(this.http.get<Resumen>(`/api/trabajadores/${id}/resumen`, { params: { anio, mes } }));
  }

  vacacionesPorPeriodo(id: number, anio: number): Promise<PeriodoVacaciones[]> {
    return firstValueFrom(this.http.get<PeriodoVacaciones[]>(`/api/trabajadores/${id}/vacaciones`, { params: { anio } }));
  }

  registros(id: number, desde: string, hasta: string, tipoId?: number): Promise<Registro[]> {
    const params: Record<string, string | number> = { desde, hasta };
    if (tipoId != null) params['tipoId'] = tipoId;
    return firstValueFrom(this.http.get<Registro[]>(`/api/trabajadores/${id}/registros`, { params }));
  }

  crearRegistro(trabajadorId: number, req: RegistroRequest): Promise<Registro> {
    return firstValueFrom(this.http.post<Registro>(`/api/trabajadores/${trabajadorId}/registros`, req));
  }

  actualizarRegistro(id: number, req: RegistroRequest): Promise<Registro> {
    return firstValueFrom(this.http.put<Registro>(`/api/registros/${id}`, req));
  }

  eliminarRegistro(id: number): Promise<void> {
    return firstValueFrom(this.http.delete<void>(`/api/registros/${id}`));
  }
}

/** Convierte cualquier error HTTP en {titulo, mensaje} para mostrarlo al usuario. */
export function aErrorApi(e: unknown): ErrorApi {
  if (e instanceof HttpErrorResponse) {
    const body = e.error as Partial<ErrorApi> | null;
    if (body && typeof body === 'object' && body.mensaje) {
      return { titulo: body.titulo ?? 'Error', mensaje: body.mensaje };
    }
    if (e.status === 0 || e.status === 502 || e.status === 504) {
      return { titulo: 'Sin conexión', mensaje: 'No se pudo conectar con el servidor. Verifique que el backend esté en ejecución.' };
    }
  }
  return { titulo: 'Error del sistema', mensaje: 'Ocurrió un error inesperado. Intente nuevamente.' };
}
