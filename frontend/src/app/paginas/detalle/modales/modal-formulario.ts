import { Component, OnInit, computed, inject, input, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ApiService, aErrorApi } from '../../../core/api';
import { desdeIso, diasEntre, dmy } from '../../../core/fechas';
import { Adelanto, CODIGO_VACACIONES, ErrorApi, Registro, RegistroRequest, TipoRegistro, Trabajador, laboraba, saldoVacacion } from '../../../core/modelos';
import { Icono } from '../../../compartido/iconos';
import { ModalBase } from './modal-base';

/** 05 · Nuevo registro  /  07 · Editar registro (tipo y días). */
@Component({
  selector: 'app-modal-formulario',
  imports: [ModalBase, Icono, FormsModule],
  template: `
    <app-modal [ancho]="560" [etiqueta]="titulo()" (cerrar)="cerrar.emit()">
      <form class="cuerpo" (ngSubmit)="guardar()" novalidate>
        <div class="modal-cabecera">
          <div class="titulos">
            <h2>{{ titulo() }}</h2>
            <p class="sub">{{ trabajador().nombreCompleto }} · {{ trabajador().tipoDocumento }} {{ trabajador().dni }}</p>
          </div>
          <button type="button" class="btn-icono" (click)="cerrar.emit()" aria-label="Cerrar"><app-icono nombre="cerrar" /></button>
        </div>

        <div class="campos">
          <div class="campo">
            <label for="tipo">Tipo de registro</label>
            <select id="tipo" name="tipo" class="control" [ngModel]="tipoId" (ngModelChange)="cambiarTipo($event)" required>
              <option [ngValue]="null" disabled>Seleccione…</option>
              @for (t of tipos(); track t.id; let i = $index) {
                <option [ngValue]="t.id">{{ i + 1 }}. {{ t.nombre }}</option>
              }
            </select>
          </div>

          @if (esVacaciones()) {
            <div class="campo">
              <label for="anioVacaciones">Año de las vacaciones</label>
              <select id="anioVacaciones" name="anioVacaciones" class="control" [ngModel]="anioVacaciones()"
                      (ngModelChange)="anioVacaciones.set($event)" [disabled]="saldos().length === 0">
                @if (saldos().length === 0) {
                  <option [ngValue]="null">{{ cargandoSaldos() ? 'Cargando…' : 'Sin vacaciones pendientes' }}</option>
                }
                @for (v of saldos(); track v.anio) {
                  <option [ngValue]="v.anio">{{ v.anio }}{{ v.adelanto ? ' (adelanto)' : '' }} – {{ v.dias }}
                    {{ v.dias === 1 ? 'día' : 'días' }} {{ v.adelanto ? 'para adelantar' : v.dias === 1 ? 'pendiente' : 'pendientes' }}</option>
                }
              </select>
              @if (adelanto(); as a) {
                <div class="estimado">
                  <strong>Estimado de vacaciones {{ a.anio }} · {{ trabajador().regimenLaboral }}</strong>
                  <p>Generados antes del {{ dmy(desde()) }}: <b>{{ a.estimado }}</b> · Ya adelantados: <b>{{ a.usados }}</b> ·
                    Puede adelantar: <b>{{ a.disponibles }}</b></p>
                  <p>Al 31/12/{{ a.anio }} serían {{ a.proyeccion }} días. Se generan 30 días por año (2.5 por mes) según el
                    D. Leg. 1405; no cuentan faltas, licencias sin goce ni enfermedad que pase de 60 días.</p>
                </div>
              }
            </div>
          }

          <div class="fechas">
            <div class="campo">
              <label for="desde">Desde</label>
              <input id="desde" name="desde" type="date" class="control" [min]="trabajador().periodosAnteriores.length ? null : trabajador().fechaInicio" [ngModel]="desde()" (ngModelChange)="cambiarDesde($event)" required />
            </div>
            <div class="campo">
              <label for="hasta">Hasta</label>
              <input id="hasta" name="hasta" type="date" class="control" [min]="desde()" [ngModel]="hasta()" (ngModelChange)="hasta.set($event)" required />
            </div>
          </div>
          <p class="total">Total: {{ dias() }} {{ dias() === 1 ? 'día' : 'días' }} calendario</p>

          <div class="campo">
            <label for="doc">Documento de sustento <span class="opcional">(opcional)</span></label>
            <input id="doc" name="doc" class="control" maxlength="150" placeholder="Ej.: Res. Dir. N° 245-2026" [(ngModel)]="documento" />
          </div>

          @if (error(); as e) {
            <div class="alerta-error" role="alert">
              <app-icono nombre="alerta" [tamano]="20" />
              <div><strong>{{ e.titulo }}</strong><p>{{ e.mensaje }}</p></div>
            </div>
          }
        </div>

        <div class="acciones">
          <button type="button" class="btn btn-secundario" (click)="cancelar.emit()">Cancelar</button>
          <button type="submit" class="btn btn-primario" [disabled]="guardando()">
            {{ guardando() ? 'Guardando…' : registro() ? 'Guardar cambios' : 'Registrar' }}
          </button>
        </div>
      </form>
    </app-modal>
  `,
  styles: `
    .cuerpo { padding: 8px 4px 24px; }
    .modal-cabecera { padding: 20px 24px 8px; }
    .campos { display: flex; flex-direction: column; gap: 16px; padding: 12px 24px 0; }
    .fechas { display: grid; grid-template-columns: 1fr 1fr; gap: 16px; }
    .total { font-size: 12px; color: var(--text-muted); margin-top: -6px; }
    .estimado { padding: 10px 14px; border-radius: var(--radius-control); background: var(--primary-50); font-size: 12px; line-height: 18px; }
    .estimado p { color: var(--text-muted); }
    .estimado b { color: var(--text-primary); }
    .opcional { font-weight: 400; color: var(--text-muted); }
    .acciones { display: flex; justify-content: flex-end; gap: 12px; padding: 24px 24px 0; }
    @media (max-width: 520px) { .fechas { grid-template-columns: 1fr; } }
  `,
})
export class ModalFormulario implements OnInit {
  private readonly api = inject(ApiService);

  readonly trabajador = input.required<Trabajador>();
  readonly tipos = input.required<TipoRegistro[]>();
  /** Si viene, se edita este registro; si no, se crea uno nuevo. */
  readonly registro = input<Registro | null>(null);
  /** Día del calendario en que se hizo clic (nuevo registro). */
  readonly fechaInicial = input<string | null>(null);

  readonly cerrar = output<void>();
  readonly cancelar = output<void>();
  readonly guardado = output<Registro>();

  protected tipoId: number | null = null;
  protected documento = '';
  protected readonly desde = signal('');
  protected readonly hasta = signal('');
  protected esVacaciones(): boolean {
    return this.tipos().find((t) => t.id === this.tipoId)?.codigo === CODIGO_VACACIONES;
  }

  protected dias(): number {
    return diasEntre(this.desde(), this.hasta());
  }

  /** Años con días de vacaciones pendientes, del más antiguo al más reciente; si no hay, el adelanto del año en curso. */
  protected readonly saldos = signal<{ anio: number; dias: number; adelanto?: boolean }[]>([]);
  /** Estimado del año en curso; null si aún quedan vacaciones de años anteriores. */
  protected readonly adelanto = signal<Adelanto | null>(null);
  protected readonly dmy = dmy;
  protected readonly cargandoSaldos = signal(false);
  protected readonly anioVacaciones = signal<number | null>(null);
  /** Fecha desde a la que corresponden los saldos cargados o en carga. */
  private fechaSaldos: string | null = null;

  protected readonly guardando = signal(false);
  protected readonly error = signal<ErrorApi | null>(null);
  protected readonly titulo = computed(() => (this.registro() ? 'Editar registro' : 'Crear nuevo registro'));

  ngOnInit(): void {
    const r = this.registro();
    if (r) {
      this.tipoId = r.tipo.id;
      this.desde.set(r.fechaDesde);
      this.hasta.set(r.fechaHasta);
      this.documento = r.documento ?? '';
      void this.cargarSaldos();
    } else {
      const f = this.fechaInicial() ?? '';
      this.desde.set(f);
      this.hasta.set(f);
    }
  }

  protected cambiarTipo(id: number | null): void {
    this.tipoId = id;
    void this.cargarSaldos();
  }

  /** Los años que se pueden usar y lo que se puede adelantar dependen de la fecha desde. */
  private async cargarSaldos(): Promise<void> {
    if (!this.esVacaciones() || !this.desde()) return;
    const fecha = this.desde();
    const anio = desdeIso(fecha).getFullYear();
    // Mientras se teclea la fecha, el año pasa por valores incompletos (p. ej. 0002)
    if (anio < 1990 || fecha === this.fechaSaldos) return;
    this.fechaSaldos = fecha;
    const elegido = this.anioVacaciones() ?? this.registro()?.anioVacaciones ?? null;
    this.saldos.set([]);
    this.adelanto.set(null);
    this.anioVacaciones.set(null);
    this.cargandoSaldos.set(true);
    try {
      const id = this.trabajador().id;
      const [{ vacaciones }, adelanto] = await Promise.all([this.api.resumen(id, anio, 1), this.api.adelanto(id, fecha, this.registro()?.id)]);
      if (this.fechaSaldos !== fecha) return; // la fecha cambió mientras se cargaba
      // Al editar, los días del propio registro vuelven a estar disponibles en su año
      const r = this.registro();
      const propio = r?.anioVacaciones ?? null;
      const porAnio = new Map(vacaciones.pendientes.map((v) => [v.anio, saldoVacacion(v)]));
      if (r && propio != null && propio < anio) porAnio.set(propio, (porAnio.get(propio) ?? 0) + r.dias);
      const saldos: { anio: number; dias: number; adelanto?: boolean }[] = [...porAnio]
        .map(([a, dias]) => ({ anio: a, dias }))
        .filter((v) => v.dias > 0)
        .sort((a, b) => a.anio - b.anio);
      // Sin vacaciones pendientes se pueden adelantar las del año en curso
      if (!adelanto.tienePendientes || propio === anio) {
        this.adelanto.set(adelanto);
        if (adelanto.disponibles > 0) saldos.push({ anio, dias: adelanto.disponibles, adelanto: true });
      }
      this.saldos.set(saldos);
      this.anioVacaciones.set((saldos.find((v) => v.anio === elegido) ?? saldos[0])?.anio ?? null);
    } catch (e) {
      if (this.fechaSaldos !== fecha) return;
      this.fechaSaldos = null; // permite reintentar
      this.error.set(aErrorApi(e));
    } finally {
      if (this.fechaSaldos === fecha || this.fechaSaldos === null) this.cargandoSaldos.set(false);
    }
  }

  protected cambiarDesde(v: string): void {
    this.desde.set(v);
    if (!this.hasta() || this.hasta() < v) this.hasta.set(v);
    void this.cargarSaldos();
  }

  protected async guardar(): Promise<void> {
    this.error.set(null);
    if (this.tipoId == null) return this.error.set({ titulo: 'Datos incompletos', mensaje: 'Seleccione el tipo de registro.' });
    if (!this.desde() || !this.hasta()) return this.error.set({ titulo: 'Datos incompletos', mensaje: 'Ingrese las fechas desde y hasta.' });
    if (this.hasta() < this.desde()) return this.error.set({ titulo: 'Fechas no válidas', mensaje: 'La fecha hasta no puede ser anterior a la fecha desde.' });

    const inicio = this.trabajador().fechaInicio;
    if (inicio && !laboraba(this.trabajador(), this.desde())) {
      return this.error.set({ titulo: 'Fecha no permitida', mensaje: `El trabajador ${this.trabajador().periodosAnteriores.length ? 'reingresó' : 'inició sus labores'} el ${dmy(inicio)} y no laboraba en la fecha desde.` });
    }

    if (this.esVacaciones()) {
      if (this.cargandoSaldos()) return this.error.set({ titulo: 'Espere un momento', mensaje: 'Se están cargando los años con vacaciones pendientes.' });
      const saldo = this.saldos().find((v) => v.anio === this.anioVacaciones());
      if (!saldo) return this.error.set({ titulo: 'Vacaciones no disponibles', mensaje: 'El trabajador no tiene vacaciones pendientes ni días para adelantar en esas fechas.' });
      if (this.dias() > saldo.dias) {
        return this.error.set({
          titulo: 'Vacaciones no disponibles',
          mensaje: saldo.adelanto
            ? `Puede adelantar hasta ${saldo.dias} ${saldo.dias === 1 ? 'día' : 'días'} de las vacaciones de ${saldo.anio} y está solicitando ${this.dias()}.`
            : `Al trabajador le ${saldo.dias === 1 ? 'queda 1 día' : `quedan ${saldo.dias} días`} de las vacaciones de ${saldo.anio} `
            + `y está solicitando ${this.dias()}. Ajuste las fechas o registre los demás días con otro año.`,
        });
      }
    }

    const req: RegistroRequest = {
      tipoId: this.tipoId,
      fechaDesde: this.desde(),
      fechaHasta: this.hasta(),
      documento: this.documento.trim() || null,
      anioVacaciones: this.esVacaciones() ? this.anioVacaciones() : null,
    };
    this.guardando.set(true);
    try {
      const r = this.registro();
      const res = r ? await this.api.actualizarRegistro(r.id, req) : await this.api.crearRegistro(this.trabajador().id, req);
      this.guardado.emit(res);
    } catch (e) {
      this.error.set(aErrorApi(e));
    } finally {
      this.guardando.set(false);
    }
  }
}
