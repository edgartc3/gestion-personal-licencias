import { Component, ElementRef, computed, effect, inject, input, signal, viewChild } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { ApiService, aErrorApi } from '../../core/api';
import { MESES, desdeIso, iso, nombreMes } from '../../core/fechas';
import { CODIGO_VACACIONES, ErrorApi, Feriado, Registro, Resumen, ResumenTipo, TipoRegistro, Trabajador, totalPendientes } from '../../core/modelos';
import { Encabezado } from '../../compartido/encabezado';
import { Icono } from '../../compartido/iconos';
import { Pie } from '../../compartido/pie';
import { ModalEliminar } from './modales/modal-eliminar';
import { ModalFormulario } from './modales/modal-formulario';
import { ModalLista } from './modales/modal-lista';
import { ModalPendientes } from './modales/modal-pendientes';
import { ModalRegistro } from './modales/modal-registro';
import { ModalReporte } from './modales/modal-reporte';

interface Celda {
  fecha: string;
  dia: number;
  delMes: boolean;
  finDeSemana: boolean;
  hoy: boolean;
  /** Feriado de ese día (solo en los días del mes visible). */
  feriado: Feriado | null;
  eventos: Registro[];
}

/** Ventana abierta en este momento (solo una a la vez). */
type Ventana =
  | { tipo: 'lista'; panel: ResumenTipo }
  | { tipo: 'pendientes' }
  | { tipo: 'registro'; registro: Registro }
  | { tipo: 'formulario'; registro: Registro | null; fecha: string | null }
  | { tipo: 'eliminar'; registro: Registro }
  | { tipo: 'reporte' };

const DIAS_SEMANA = ['LUN', 'MAR', 'MIÉ', 'JUE', 'VIE', 'SÁB', 'DOM'];

@Component({
  selector: 'app-detalle',
  imports: [RouterLink, Encabezado, Pie, Icono, ModalLista, ModalPendientes, ModalRegistro, ModalFormulario, ModalEliminar, ModalReporte],
  templateUrl: './detalle.html',
  styleUrl: './detalle.scss',
  host: { '(document:click)': 'clicFuera($event)' },
})
export class Detalle {
  private readonly api = inject(ApiService);

  /** Parámetro de la ruta /trabajadores/:id */
  readonly id = input.required<string>();
  protected readonly q = inject(ActivatedRoute).snapshot.queryParamMap.get('q');

  protected readonly diasSemana = DIAS_SEMANA;
  protected readonly trabajador = signal<Trabajador | null>(null);
  protected readonly tipos = signal<TipoRegistro[]>([]);
  protected readonly resumen = signal<Resumen | null>(null);
  protected readonly registros = signal<Registro[]>([]);
  /** Feriados creados para el año visible. */
  protected readonly feriados = signal<Feriado[]>([]);
  protected readonly error = signal<ErrorApi | null>(null);
  protected readonly ventana = signal<Ventana | null>(null);

  private readonly hoy = new Date();
  protected readonly anio = signal(this.hoy.getFullYear());
  protected readonly mes = signal(this.hoy.getMonth()); // 0-11

  // Panel para ir a un mes de un año específico
  protected readonly meses = MESES.map((_, i) => nombreMes(i));
  protected readonly anioMin = 1990; // mismo rango de años que admite la base de datos
  protected readonly anioMax = 2100;
  protected readonly selectorAbierto = signal(false);
  protected readonly anioSelector = signal(this.anio());
  protected readonly anioValido = computed(() => this.anioSelector() >= this.anioMin && this.anioSelector() <= this.anioMax);
  private readonly irMes = viewChild<ElementRef<HTMLElement>>('irMes');
  private readonly botonMes = viewChild<ElementRef<HTMLButtonElement>>('botonMes');

  protected readonly tituloMes = computed(() => `${nombreMes(this.mes())} ${this.anio()}`);
  protected readonly mesMinuscula = computed(() => MESES[this.mes()]);

  /** Un panel por tipo de registro, en el orden del catálogo. */
  protected readonly paneles = computed(() => this.resumen()?.tipos ?? []);
  /** El panel de vacaciones va aparte (ocupa dos filas); el resto, en la cuadrícula. */
  protected readonly panelVacaciones = computed(() => this.paneles().find((p) => this.esVacaciones(p)));
  protected readonly panelesLicencias = computed(() => this.paneles().filter((p) => !this.esVacaciones(p)));
  protected readonly vacacionesPendientes = computed(() => this.resumen()?.vacaciones?.pendientes ?? []);
  /** Días pendientes = suma de lo que queda de cada año. */
  protected readonly totalPendientes = computed(() => totalPendientes(this.vacacionesPendientes()));

  /** Semanas (lunes a domingo) que cubren el mes visible. */
  protected readonly semanas = computed<Celda[][]>(() => {
    const anio = this.anio();
    const mes = this.mes();
    const primero = new Date(anio, mes, 1);
    const inicio = new Date(primero);
    inicio.setDate(1 - ((primero.getDay() + 6) % 7)); // retrocede al lunes
    const ultimo = new Date(anio, mes + 1, 0);
    const hoyIso = iso(this.hoy);
    const regs = this.registros();
    const feriados = new Map(this.feriados().map((f) => [f.fecha, f]));

    const semanas: Celda[][] = [];
    const d = new Date(inicio);
    do {
      const semana: Celda[] = [];
      for (let i = 0; i < 7; i++) {
        const f = iso(d);
        semana.push({
          fecha: f,
          dia: d.getDate(),
          delMes: d.getMonth() === mes,
          finDeSemana: d.getDay() === 0 || d.getDay() === 6,
          hoy: f === hoyIso,
          feriado: d.getMonth() === mes ? (feriados.get(f) ?? null) : null,
          // Salvo vacaciones, los registros no ocupan sábados ni domingos
          eventos: regs.filter((r) => r.fechaDesde <= f && r.fechaHasta >= f
            && (r.tipo.codigo === CODIGO_VACACIONES || !(d.getDay() === 0 || d.getDay() === 6))),
        });
        d.setDate(d.getDate() + 1);
      }
      semanas.push(semana);
    } while (d <= ultimo);
    return semanas;
  });

  /** Tipos que aparecen en el mes, para la leyenda del calendario. */
  protected readonly leyenda = computed(() => {
    const vistos = new Map<number, TipoRegistro>();
    for (const r of this.registros()) vistos.set(r.tipo.id, r.tipo);
    return [...vistos.values()].sort((a, b) => a.id - b.id);
  });

  /** Feriados del mes visible, para la leyenda: «8 Inmaculada Concepción, 25 Navidad». */
  protected readonly feriadosMes = computed(() => this.semanas().flat()
    .filter((c) => c.feriado).map((c) => `${c.dia} ${c.feriado!.nombre}`).join(', '));

  constructor() {
    // Carga inicial y cada vez que cambia el trabajador
    effect(() => {
      const id = Number(this.id());
      void this.cargarTrabajador(id);
    });
    // Recarga resumen y calendario al cambiar de mes
    effect(() => {
      const anio = this.anio();
      const mes = this.mes();
      const id = Number(this.id());
      void this.cargarMes(id, anio, mes);
    });
    // Los feriados son los mismos para todos los trabajadores: se cargan al cambiar de año
    effect(() => void this.cargarFeriados(this.anio()));
  }

  private async cargarTrabajador(id: number): Promise<void> {
    try {
      const [t, tipos] = await Promise.all([this.api.trabajador(id), this.api.tipos()]);
      this.trabajador.set(t);
      this.tipos.set(tipos);
    } catch (e) {
      this.error.set(aErrorApi(e));
    }
  }

  private async cargarMes(id: number, anio: number, mes: number): Promise<void> {
    try {
      const desde = iso(new Date(anio, mes, 1));
      const hasta = iso(new Date(anio, mes + 1, 0));
      const [res, regs] = await Promise.all([this.api.resumen(id, anio, mes + 1), this.api.registros(id, desde, hasta)]);
      // Ignora respuestas de un mes que ya no se está mostrando
      if (anio === this.anio() && mes === this.mes()) {
        this.resumen.set(res);
        this.registros.set(regs);
      }
    } catch (e) {
      this.error.set(aErrorApi(e));
    }
  }

  private async cargarFeriados(anio: number): Promise<void> {
    try {
      const feriados = await this.api.feriados(anio);
      if (anio === this.anio()) this.feriados.set(feriados);
    } catch (e) {
      this.error.set(aErrorApi(e));
    }
  }

  protected recargar(): void {
    void this.cargarMes(Number(this.id()), this.anio(), this.mes());
  }

  // ---------- Navegación del calendario ----------
  protected moverMes(delta: number): void {
    const d = new Date(this.anio(), this.mes() + delta, 1);
    this.anio.set(d.getFullYear());
    this.mes.set(d.getMonth());
  }

  protected irAHoy(): void {
    this.anio.set(this.hoy.getFullYear());
    this.mes.set(this.hoy.getMonth());
  }

  protected alternarSelector(): void {
    this.anioSelector.set(this.anio());
    this.selectorAbierto.update((v) => !v);
  }

  /** Cierra el panel y devuelve el foco al título. */
  protected cerrarSelector(): void {
    if (!this.selectorAbierto()) return;
    this.selectorAbierto.set(false);
    this.botonMes()?.nativeElement.focus();
  }

  protected clicFuera(ev: MouseEvent): void {
    if (this.selectorAbierto() && !this.irMes()?.nativeElement.contains(ev.target as Node)) this.selectorAbierto.set(false);
  }

  protected escribirAnio(ev: Event): void {
    this.anioSelector.set(Math.trunc(Number((ev.target as HTMLInputElement).value)));
  }

  protected irAMes(mes: number): void {
    this.anio.set(this.anioSelector());
    this.mes.set(mes);
    this.cerrarSelector();
  }

  // ---------- Paneles ----------
  protected esVacaciones(p: ResumenTipo): boolean {
    return p.tipo.codigo === CODIGO_VACACIONES;
  }

  protected abrirPanel(p: ResumenTipo): void {
    this.ventana.set({ tipo: 'lista', panel: p });
  }

  /** Franja de pendientes → saldo de vacaciones por periodo (no abre la lista del panel). */
  protected verPendientes(ev: MouseEvent): void {
    ev.stopPropagation();
    this.ventana.set({ tipo: 'pendientes' });
  }

  // ---------- Calendario ----------
  /** Clic en el espacio en blanco de un día libre → nuevo registro en esa fecha. */
  protected clicDia(c: Celda): void {
    // Un día que ya tiene un registro queda bloqueado: no se puede crear otro encima
    if (!c.delMes || c.eventos.length) return;
    this.ventana.set({ tipo: 'formulario', registro: null, fecha: c.fecha });
  }

  /** Clic en la barra de una licencia o vacación → detalle del registro. */
  protected clicEvento(ev: MouseEvent, r: Registro): void {
    ev.stopPropagation();
    this.ventana.set({ tipo: 'registro', registro: r });
  }

  // ---------- Ventanas ----------
  protected abrirReporte(): void {
    this.ventana.set({ tipo: 'reporte' });
  }

  protected cerrarVentana(): void {
    this.ventana.set(null);
  }

  protected verRegistro(r: Registro): void {
    this.ventana.set({ tipo: 'registro', registro: r });
  }

  protected editar(r: Registro): void {
    this.ventana.set({ tipo: 'formulario', registro: r, fecha: null });
  }

  protected pedirEliminar(r: Registro): void {
    this.ventana.set({ tipo: 'eliminar', registro: r });
  }

  /** Cancelar en editar/eliminar vuelve al detalle del registro; en nuevo registro cierra. */
  protected cancelarSobre(r: Registro | null): void {
    this.ventana.set(r ? { tipo: 'registro', registro: r } : null);
  }

  protected alGuardar(r: Registro): void {
    // Muestra el mes del registro guardado
    const d = desdeIso(r.fechaDesde);
    const mismoMes = d.getFullYear() === this.anio() && d.getMonth() === this.mes();
    this.ventana.set(null);
    if (mismoMes) this.recargar();
    else {
      this.anio.set(d.getFullYear());
      this.mes.set(d.getMonth());
    }
  }

  protected alEliminar(): void {
    this.ventana.set(null);
    this.recargar();
  }
}
