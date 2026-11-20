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
  vacaciones: { asignados: number; usadosAnio: number; pendientes: number; usadosMes: number };
}

/** Error que el backend devuelve como {titulo, mensaje}. */
/** Saldo de vacaciones de un periodo (año calendario). */
export interface PeriodoVacaciones {
  anio: number;
  asignados: number;
  usados: number;
  pendientes: number;
}

export interface ErrorApi {
  titulo: string;
  mensaje: string;
}

export const CODIGO_VACACIONES = 'VACACIONES';
