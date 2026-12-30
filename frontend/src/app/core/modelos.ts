/** Tipos de datos que devuelve el backend (ver backend/.../web/dto/Dtos.java). */

export interface Sesion {
  token: string;
  username: string;
  nombre: string;
  /** Al que pertenece el usuario (null: administrador sin establecimiento). */
  establecimiento: string | null;
  iniciales: string;
  rol: Rol;
  /** Único establecimiento cuyos trabajadores puede ver (null = todos). */
  soloEstablecimiento: string | null;
}

/** ADMIN gestiona usuarios y ve todo; NORMAL ve su establecimiento (o todos si es la sede HUAMANGA). */
export type Rol = 'ADMIN' | 'NORMAL';

export interface Establecimiento {
  id: number;
  nombre: string;
}

export interface Usuario {
  id: number;
  username: string;
  nombre: string;
  area: string | null;
  rol: Rol;
  establecimiento: Establecimiento | null;
  activo: boolean;
}

/** Datos propuestos para crear el usuario de un trabajador. */
export interface SugerenciaUsuario {
  nombre: string;
  username: string;
  establecimientoId: number;
}

export interface UsuarioRequest {
  username: string;
  nombre: string;
  rol: Rol;
  establecimientoId: number | null;
  activo: boolean;
  /** Obligatoria al crear; al editar, null = no cambia. */
  password: string | null;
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
  /** Número de documento (ver tipoDocumento). */
  dni: string;
  tipoDocumento: string;
  apellidoPaterno: string;
  apellidoMaterno: string | null;
  nombres: string;
  nombreCompleto: string;
  cargo: string;
  establecimiento: string;
  regimenLaboral: string;
  iniciales: string;
  /** Inicio de labores, yyyy-MM-dd (null = no se conoce). */
  fechaInicio: string | null;
  /** Fin de labores, yyyy-MM-dd (null = sigue laborando). */
  fechaFin: string | null;
  /** Un inactivo solo aparece en la búsqueda del administrador y no se puede ver su detalle. */
  activo: boolean;
  /** Periodos terminados antes de un reingreso, del más reciente al más antiguo (vacío en las listas). */
  periodosAnteriores: PeriodoLaboral[];
}

export interface PeriodoLaboral {
  establecimiento: string;
  cargo: string;
  regimenLaboral: string;
  fechaInicio: string | null;
  fechaFin: string;
}

/** Si el trabajador laboraba en esa fecha: desde el inicio del periodo actual o dentro de uno anterior. */
export function laboraba(t: Trabajador, fecha: string): boolean {
  return !t.fechaInicio || fecha >= t.fechaInicio
    || t.periodosAnteriores.some((p) => (!p.fechaInicio || fecha >= p.fechaInicio) && fecha <= p.fechaFin);
}

/** Fin del periodo que se cierra y datos laborales del nuevo. */
export interface ReingresoRequest {
  finAnterior: string;
  fechaInicio: string;
  establecimientoId: number;
  cargoId: number;
  condicionLaboralId: number;
  regimenLaboral: string;
}

export interface Opcion {
  id: number;
  nombre: string;
}

/** Opciones de las listas para crear o editar un trabajador. */
export interface Catalogos {
  tiposDocumento: Opcion[];
  generos: Opcion[];
  profesiones: Opcion[];
  cargos: Opcion[];
  condiciones: Opcion[];
  establecimientos: Opcion[];
  regimenes: string[];
}

/** Datos personales y laborales de un trabajador (solo administradores). */
export interface TrabajadorDatos {
  tipoDocumentoId: number | null;
  dni: string;
  apellidoPaterno: string;
  apellidoMaterno: string | null;
  nombres: string;
  generoId: number | null;
  profesionId: number | null;
  cargoId: number | null;
  condicionLaboralId: number | null;
  establecimientoId: number | null;
  regimenLaboral: string | null;
  fechaInicio: string | null;
  fechaFin: string | null;
  activo: boolean;
}

export interface Registro {
  id: number;
  trabajadorId: number;
  tipo: TipoRegistro;
  fechaDesde: string; // yyyy-MM-dd
  fechaHasta: string; // yyyy-MM-dd
  dias: number;
  documento: string | null;
  /** Año del que se descuentan los días (null si no es de vacaciones). */
  anioVacaciones: number | null;
}

export interface RegistroRequest {
  tipoId: number | null;
  fechaDesde: string;
  fechaHasta: string;
  documento: string | null;
  /** Obligatorio en vacaciones; null en los demás tipos. */
  anioVacaciones: number | null;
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

/** Vacaciones ganadas activas de un año y los días ya usados de ellas. */
export interface VacacionPendiente {
  anio: number;
  dias: number;
  usados: number;
  /** yyyy-MM-dd */
  fechaRegistro: string;
  documento: string | null;
}

/** Adelanto de vacaciones del año en curso. */
export interface Adelanto {
  anio: number;
  /** Días generados hasta el día anterior al inicio de las vacaciones. */
  estimado: number;
  /** Días que se habrán generado al 31 de diciembre. */
  proyeccion: number;
  /** Días ya adelantados. */
  usados: number;
  disponibles: number;
  /** Quedan días de años anteriores: no se puede adelantar. */
  tienePendientes: boolean;
}

/** Referencia para registrar las vacaciones ganadas de un año que falta. */
export interface EstimadoAnual {
  anio: number;
  estimado: number;
  /** Días de ese año que ya se tomaron por adelantado. */
  adelantados: number;
}

/** Vacaciones ganadas de un año que registra el administrador. */
export interface VacacionGanadaRequest {
  anio: number;
  dias: number;
  documento: string | null;
}

/** Días que quedan de las vacaciones de un año. */
export function saldoVacacion(v: VacacionPendiente): number {
  return Math.max(0, v.dias - v.usados);
}

/** Saldo de vacaciones: suma de lo que queda de cada año. */
export function totalPendientes(p: VacacionPendiente[]): number {
  return p.reduce((s, v) => s + saldoVacacion(v), 0);
}

/** Feriado de la plantilla: se repite cada año el mismo día y mes (1-12). */
export interface FeriadoFijo {
  id: number;
  mes: number;
  dia: number;
  nombre: string;
}

export type FeriadoFijoRequest = Omit<FeriadoFijo, 'id'>;

/** Feriado de un año concreto. */
export interface Feriado {
  id: number;
  anio: number;
  fecha: string; // yyyy-MM-dd
  /** Fecha según la plantilla (null si se agregó a mano). */
  fechaOriginal: string | null;
  trasladado: boolean;
  feriadoFijoId: number | null;
  nombre: string;
  /** Disposición que lo declara o lo traslada. */
  documento: string | null;
}

export interface FeriadoRequest {
  fecha: string;
  nombre: string;
  documento: string | null;
}

/** omitidos: feriados de la plantilla cuyo día ya estaba ocupado por otro feriado. */
export interface GeneracionFeriados {
  creados: number;
  omitidos: string[];
}

/** Error que el backend devuelve como {titulo, mensaje}. */

export interface ErrorApi {
  titulo: string;
  mensaje: string;
}

export const CODIGO_VACACIONES = 'VACACIONES';
