import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Adelanto, Catalogos, ErrorApi, Establecimiento, EstimadoAnual, Feriado, FeriadoFijo, FeriadoFijoRequest, FeriadoRequest, GeneracionFeriados, Registro, RegistroRequest, ReingresoRequest,
  Resumen, SugerenciaUsuario, TipoRegistro, Trabajador, TrabajadorDatos, Usuario, UsuarioRequest, VacacionGanadaRequest } from './modelos';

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

  // ---------- Alta y edición de trabajadores (solo administradores) ----------
  catalogos(): Promise<Catalogos> {
    return firstValueFrom(this.http.get<Catalogos>('/api/trabajadores/catalogos'));
  }

  datosTrabajador(id: number): Promise<TrabajadorDatos> {
    return firstValueFrom(this.http.get<TrabajadorDatos>(`/api/trabajadores/${id}/datos`));
  }

  /** Crea el trabajador o, si viene id, lo actualiza. */
  guardarTrabajador(id: number | null, req: TrabajadorDatos): Promise<Trabajador> {
    return firstValueFrom(id == null
      ? this.http.post<Trabajador>('/api/trabajadores', req)
      : this.http.put<Trabajador>(`/api/trabajadores/${id}`, req));
  }

  /** Empieza un periodo de labores nuevo y conserva el anterior. */
  reingresar(id: number, req: ReingresoRequest): Promise<Trabajador> {
    return firstValueFrom(this.http.post<Trabajador>(`/api/trabajadores/${id}/reingreso`, req));
  }

  resumen(id: number, anio: number, mes: number): Promise<Resumen> {
    return firstValueFrom(this.http.get<Resumen>(`/api/trabajadores/${id}/resumen`, { params: { anio, mes } }));
  }

  registros(id: number, desde: string, hasta: string, tipoId?: number): Promise<Registro[]> {
    const params: Record<string, string | number> = { desde, hasta };
    if (tipoId != null) params['tipoId'] = tipoId;
    return firstValueFrom(this.http.get<Registro[]>(`/api/trabajadores/${id}/registros`, { params }));
  }

  /** Años, desde el de ingreso (mínimo 2024) hasta el anterior al actual, sin vacaciones ganadas registradas. */
  aniosSinVacaciones(id: number): Promise<number[]> {
    return firstValueFrom(this.http.get<number[]>(`/api/trabajadores/${id}/vacaciones/faltantes`));
  }

  /** Solo administradores. Días ganados estimados de un año o, si no se indica, de cada uno que falta registrar. */
  estimadosVacaciones(id: number, anio?: number): Promise<EstimadoAnual[]> {
    return firstValueFrom(this.http.get<EstimadoAnual[]>(`/api/trabajadores/${id}/vacaciones/estimados`, { params: anio == null ? {} : { anio } }));
  }

  /** Solo administradores. Corrige unas vacaciones ganadas ya registradas. */
  corregirVacaciones(id: number, vacacion: VacacionGanadaRequest): Promise<void> {
    return firstValueFrom(this.http.put<void>(`/api/trabajadores/${id}/vacaciones`, vacacion));
  }

  /** Días que se pueden adelantar del año de la fecha desde. registroId: registro que se está editando. */
  adelanto(id: number, desde: string, registroId?: number): Promise<Adelanto> {
    const params: Record<string, string | number> = { desde };
    if (registroId != null) params['registroId'] = registroId;
    return firstValueFrom(this.http.get<Adelanto>(`/api/trabajadores/${id}/vacaciones/adelanto`, { params }));
  }

  /** Solo administradores. Devuelve los años que siguen faltando. */
  registrarVacaciones(id: number, vacaciones: VacacionGanadaRequest[]): Promise<number[]> {
    return firstValueFrom(this.http.post<number[]>(`/api/trabajadores/${id}/vacaciones`, { vacaciones }));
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

  // ---------- Usuarios (solo administradores) ----------
  usuarios(): Promise<Usuario[]> {
    return firstValueFrom(this.http.get<Usuario[]>('/api/usuarios'));
  }

  /** Trabajadores por documento, apellidos y nombres o establecimiento, para crear su usuario. */
  buscarTrabajadoresParaUsuario(q: string): Promise<Trabajador[]> {
    return firstValueFrom(this.http.get<Trabajador[]>('/api/usuarios/trabajadores', { params: { q } }));
  }

  sugerirUsuario(trabajadorId: number): Promise<SugerenciaUsuario> {
    return firstValueFrom(this.http.get<SugerenciaUsuario>('/api/usuarios/sugerencia', { params: { trabajadorId } }));
  }

  establecimientos(): Promise<Establecimiento[]> {
    return firstValueFrom(this.http.get<Establecimiento[]>('/api/establecimientos'));
  }

  /** Crea el usuario o, si viene id, lo actualiza. */
  guardarUsuario(id: number | null, req: UsuarioRequest): Promise<Usuario> {
    return firstValueFrom(id == null
      ? this.http.post<Usuario>('/api/usuarios', req)
      : this.http.put<Usuario>(`/api/usuarios/${id}`, req));
  }

  eliminarUsuario(id: number): Promise<void> {
    return firstValueFrom(this.http.delete<void>(`/api/usuarios/${id}`));
  }

  // ---------- Feriados ----------
  feriadosFijos(): Promise<FeriadoFijo[]> {
    return firstValueFrom(this.http.get<FeriadoFijo[]>('/api/feriados-fijos'));
  }

  /** Crea el feriado de la plantilla o, si viene id, lo actualiza. */
  guardarFeriadoFijo(id: number | null, req: FeriadoFijoRequest): Promise<FeriadoFijo> {
    return firstValueFrom(id == null
      ? this.http.post<FeriadoFijo>('/api/feriados-fijos', req)
      : this.http.put<FeriadoFijo>(`/api/feriados-fijos/${id}`, req));
  }

  eliminarFeriadoFijo(id: number): Promise<void> {
    return firstValueFrom(this.http.delete<void>(`/api/feriados-fijos/${id}`));
  }

  feriados(anio: number): Promise<Feriado[]> {
    return firstValueFrom(this.http.get<Feriado[]>('/api/feriados', { params: { anio } }));
  }

  /** Copia al año los feriados de la plantilla que todavía no tiene. */
  generarFeriados(anio: number): Promise<GeneracionFeriados> {
    return firstValueFrom(this.http.post<GeneracionFeriados>('/api/feriados/generar', null, { params: { anio } }));
  }

  /** Crea el feriado o, si viene id, lo actualiza (también para trasladarlo). */
  guardarFeriado(id: number | null, req: FeriadoRequest): Promise<Feriado> {
    return firstValueFrom(id == null
      ? this.http.post<Feriado>('/api/feriados', req)
      : this.http.put<Feriado>(`/api/feriados/${id}`, req));
  }

  eliminarFeriado(id: number): Promise<void> {
    return firstValueFrom(this.http.delete<void>(`/api/feriados/${id}`));
  }

  /**
   * Reporte PDF de vacaciones y licencias. Sin desde/hasta = todo el historial; sin tipos = todos.
   * Devuelve el archivo y el nombre que indica el encabezado Content-Disposition (null si no viene).
   */
  reportePdf(id: number, opciones: { desde?: string; hasta?: string; tipos?: number[] }): Promise<Descarga> {
    const params: Record<string, string> = {};
    if (opciones.desde) params['desde'] = opciones.desde;
    if (opciones.hasta) params['hasta'] = opciones.hasta;
    if (opciones.tipos?.length) params['tipos'] = opciones.tipos.join(',');
    return this.descargar(`/api/trabajadores/${id}/reporte`, params);
  }

  /** Kardex de asistencia de todo el personal en Excel: una hoja por cada mes (1-12) elegido del año. */
  kardexExcel(anio: number, meses: number[]): Promise<Descarga> {
    return this.descargar('/api/reportes/kardex', { anio: String(anio), meses: meses.join(',') });
  }

  /** Descarga un archivo y toma su nombre del encabezado Content-Disposition (null si no viene). */
  private async descargar(url: string, params: Record<string, string>): Promise<Descarga> {
    try {
      const res = await firstValueFrom(this.http.get(url, { params, responseType: 'blob', observe: 'response' }));
      return { archivo: res.body ?? new Blob([]),
               nombre: nombreDeContentDisposition(res.headers.get('Content-Disposition')) };
    } catch (e) {
      // Con responseType 'blob' el error {titulo, mensaje} también llega como Blob: se convierte a JSON
      if (e instanceof HttpErrorResponse && e.error instanceof Blob) {
        let cuerpo: unknown = null;
        try {
          cuerpo = JSON.parse(await e.error.text());
        } catch {
          /* no era JSON */
        }
        throw new HttpErrorResponse({ error: cuerpo, status: e.status, statusText: e.statusText, url: e.url ?? undefined });
      }
      throw e;
    }
  }
}

/** Archivo descargado del backend y el nombre que propone (Content-Disposition). */
export interface Descarga {
  archivo: Blob;
  nombre: string | null;
}

/** Guarda un archivo en el equipo del usuario (descarga del navegador) con el nombre indicado. */
export function guardarArchivo(blob: Blob, nombre: string): void {
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = nombre;
  document.body.appendChild(a);
  a.click();
  a.remove();
  setTimeout(() => URL.revokeObjectURL(url), 1000);
}

/**
 * Nombre de archivo de un encabezado Content-Disposition.
 * Prefiere filename* (RFC 5987, admite tildes y ñ) y si no hay, usa filename.
 */
export function nombreDeContentDisposition(cabecera: string | null): string | null {
  if (!cabecera) return null;
  const extendido = /filename\*\s*=\s*([^']*)'[^']*'([^;]+)/i.exec(cabecera);
  if (extendido) {
    try {
      return decodeURIComponent(extendido[2].trim().replace(/^"|"$/g, ''));
    } catch {
      /* codificación no válida: se intenta con filename */
    }
  }
  const simple = /filename\s*=\s*("((?:\\.|[^"\\])*)"|[^;]+)/i.exec(cabecera);
  if (!simple) return null;
  const nombre = (simple[2] ?? simple[1]).replace(/\\(.)/g, '$1').trim();
  return nombre || null;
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
