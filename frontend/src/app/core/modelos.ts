/** Tipos de datos que devuelve el backend (ver backend/.../web/dto/Dtos.java). */

export interface Sesion {
  token: string;
  username: string;
  nombre: string;
  area: string;
  iniciales: string;
}

export interface TipoRegistro {
  id: number;
  codigo: string;
  nombre: string;
  nombreCorto: string;
  color: string;
}

export interface Trabajador {
  id: number;
  dni: string;
  apellidos: string;
  nombres: string;
  nombreCompleto: string;
  cargo: string;
  establecimiento: string;
  regimenLaboral: string;
  iniciales: string;
}

export interface Registro {
  id: number;
  trabajadorId: number;
  tipo: TipoRegistro;
  fechaDesde: string; // yyyy-MM-dd
  fechaHasta: string; // yyyy-MM-dd
  dias: number;
  documento: string | null;
}

export interface RegistroRequest {
  tipoId: number | null;
  fechaDesde: string;
  fechaHasta: string;
  documento: string | null;
}

export interface ResumenTipo {
  tipo: TipoRegistro;
  diasMes: number;
  diasAnio: number;
}

export interface Resumen {
  anio: number;
  mes: number;
  tipos: ResumenTipo[];
  vacaciones: { usadosAnio: number; pendientes: VacacionPendiente[]; usadosMes: number };
}

/** Días de vacaciones pendientes de un año (vacaciones ganadas activas). */
export interface VacacionPendiente {
  anio: number;
  dias: number;
  /** yyyy-MM-dd */
  fechaRegistro: string;
}

/** Saldo de vacaciones: suma de los días pendientes menos los días utilizados en el año. */
export function totalPendientes(p: VacacionPendiente[] | null | undefined, usados = 0): number {
  const suma = (p ?? []).reduce((s, v) => s + v.dias, 0);
  return Math.max(0, suma - usados);
}

/**
 * Reparte los días utilizados entre los años pendientes, empezando por el más antiguo.
 * Devuelve el uso prorrateado de cada año, en el mismo orden de la lista recibida.
 */
export function prorratearUso(p: VacacionPendiente[], usados: number): number[] {
  const uso = new Array<number>(p.length).fill(0);
  let resto = usados;
  const antiguoPrimero = p.map((v, i) => ({ v, i })).sort((a, b) => a.v.anio - b.v.anio);
  for (const { v, i } of antiguoPrimero) {
    uso[i] = Math.min(v.dias, resto);
    resto -= uso[i];
  }
  return uso;
}

/** Error que el backend devuelve como {titulo, mensaje}. */

export interface ErrorApi {
  titulo: string;
  mensaje: string;
}

export const CODIGO_VACACIONES = 'VACACIONES';
