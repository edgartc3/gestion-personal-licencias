import { Component, computed, effect, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ApiService, aErrorApi } from '../../core/api';
import { MESES, desdeIso, dmy, plural } from '../../core/fechas';
import { ErrorApi, Feriado, FeriadoFijo } from '../../core/modelos';
import { Encabezado } from '../../compartido/encabezado';
import { Icono } from '../../compartido/iconos';
import { Pie } from '../../compartido/pie';
import { ModalBase } from '../detalle/modales/modal-base';
import { ModalFeriado } from './modal-feriado';
import { ModalFeriadoFijo } from './modal-feriado-fijo';

const ANIO_MIN = 1990;
const ANIO_MAX = 2100;
const DIAS = ['domingo', 'lunes', 'martes', 'miércoles', 'jueves', 'viernes', 'sábado'];

type Modal =
  | { tipo: 'anual'; feriado: Feriado | null }
  | { tipo: 'fijo'; feriado: FeriadoFijo | null }
  | { tipo: 'eliminar-anual'; feriado: Feriado }
  | { tipo: 'eliminar-fijo'; feriado: FeriadoFijo };

/** Gestión de feriados: los de cada año y la plantilla de feriados fijos. */
@Component({
  selector: 'app-feriados',
  imports: [RouterLink, Encabezado, Pie, Icono, ModalBase, ModalFeriado, ModalFeriadoFijo],
  templateUrl: './feriados.html',
  styleUrl: './feriados.scss',
})
export class Feriados {
  private readonly api = inject(ApiService);

  protected readonly anioMin = ANIO_MIN;
  protected readonly anioMax = ANIO_MAX;
  protected readonly dmy = dmy;
  protected readonly plural = plural;

  protected readonly anio = signal(new Date().getFullYear());
  protected readonly feriados = signal<Feriado[]>([]);
  protected readonly fijos = signal<FeriadoFijo[]>([]);
  protected readonly cargando = signal(true);
  protected readonly ocupado = signal(false);
  protected readonly error = signal<ErrorApi | null>(null);
  protected readonly aviso = signal<string | null>(null);
  protected readonly modal = signal<Modal | null>(null);
  protected readonly errorEliminar = signal<ErrorApi | null>(null);

  /** Feriados de la plantilla que el año todavía no tiene. */
  protected readonly faltantes = computed(() => {
    const copiados = new Set(this.feriados().map((f) => f.feriadoFijoId));
    return this.fijos().filter((f) => !copiados.has(f.id)).length;
  });

  /** Número de la consulta más reciente, para descartar respuestas que llegan tarde. */
  private consulta = 0;

  constructor() {
    effect(() => {
      this.anio();
      void this.cargar();
    });
  }

  protected irA(anio: number): void {
    if (!Number.isInteger(anio) || anio < ANIO_MIN || anio > ANIO_MAX || anio === this.anio()) return;
    this.aviso.set(null);
    this.feriados.set([]);
    this.cargando.set(true);
    this.anio.set(anio);
  }

  /** Año escrito a mano: si no es válido, el campo vuelve al año visible. */
  protected escribirAnio(ev: Event): void {
    const campo = ev.target as HTMLInputElement;
    this.irA(Number(campo.value));
    campo.value = String(this.anio());
  }

  protected async cargar(): Promise<void> {
    const n = ++this.consulta;
    try {
      const [feriados, fijos] = await Promise.all([this.api.feriados(this.anio()), this.api.feriadosFijos()]);
      if (n !== this.consulta) return;
      this.feriados.set(feriados);
      this.fijos.set(fijos);
      this.error.set(null);
    } catch (e) {
      if (n === this.consulta) this.error.set(aErrorApi(e));
    } finally {
      if (n === this.consulta) this.cargando.set(false);
    }
  }

  protected async generar(): Promise<void> {
    const anio = this.anio();
    this.ocupado.set(true);
    this.aviso.set(null);
    try {
      const r = await this.api.generarFeriados(anio);
      if (anio !== this.anio()) return;
      let texto = r.creados ? `Se ${r.creados === 1 ? 'agregó' : 'agregaron'} ${plural(r.creados, 'feriado', 'feriados')} a ${anio}.` : '';
      if (r.omitidos.length) texto += ` No se agregó, porque ese día ya es feriado: ${r.omitidos.join(', ')}.`;
      this.aviso.set(texto.trim() || null);
      await this.cargar();
    } catch (e) {
      this.error.set(aErrorApi(e));
    } finally {
      this.ocupado.set(false);
    }
  }

  protected abrir(m: Modal): void {
    this.errorEliminar.set(null);
    this.aviso.set(null);
    this.modal.set(m);
  }

  protected cerrar(): void {
    this.modal.set(null);
  }

  protected guardado(): void {
    this.cerrar();
    void this.cargar();
  }

  /** Un feriado agregado en otro año lleva la pantalla a ese año. */
  protected guardadoAnual(f: Feriado): void {
    this.cerrar();
    if (f.anio === this.anio()) void this.cargar();
    else this.irA(f.anio);
  }

  protected async eliminar(): Promise<void> {
    const m = this.modal();
    if (m?.tipo !== 'eliminar-anual' && m?.tipo !== 'eliminar-fijo') return;
    this.ocupado.set(true);
    this.errorEliminar.set(null);
    try {
      await (m.tipo === 'eliminar-anual' ? this.api.eliminarFeriado(m.feriado.id) : this.api.eliminarFeriadoFijo(m.feriado.id));
      this.guardado();
    } catch (e) {
      this.errorEliminar.set(aErrorApi(e));
    } finally {
      this.ocupado.set(false);
    }
  }

  protected diaSemana(fecha: string): string {
    return DIAS[desdeIso(fecha).getDay()];
  }

  protected diaMes(f: FeriadoFijo): string {
    return `${f.dia} de ${MESES[f.mes - 1]}`;
  }
}
