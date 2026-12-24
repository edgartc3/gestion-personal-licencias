import { Component, OnInit, computed, inject, input, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ApiService, aErrorApi, guardarArchivo } from '../../../core/api';
import { ErrorApi, TipoRegistro, Trabajador } from '../../../core/modelos';
import { Icono } from '../../../compartido/iconos';
import { ModalBase } from './modal-base';

type Periodo = 'anio' | 'rango' | 'historial';

/** 09 · Opciones del reporte PDF de vacaciones y licencias del trabajador. */
@Component({
  selector: 'app-modal-reporte',
  imports: [ModalBase, Icono, FormsModule],
  template: `
    <app-modal [ancho]="520" etiqueta="Descargar reporte" (cerrar)="cerrar.emit()">
      <form class="cuerpo" (ngSubmit)="descargar()" novalidate>
        <div class="modal-cabecera">
          <div class="titulos">
            <h2>Descargar reporte</h2>
            <p class="sub">{{ trabajador().nombreCompleto }} · {{ trabajador().tipoDocumento }} {{ trabajador().dni }}</p>
          </div>
          <button type="button" class="btn-icono" (click)="cerrar.emit()" aria-label="Cerrar"><app-icono nombre="cerrar" /></button>
        </div>

        <div class="campos">
          <fieldset>
            <legend>Periodo</legend>
            <label class="opcion">
              <input type="radio" name="periodo" value="anio" [(ngModel)]="periodo" />
              <span>Año</span>
              <select class="control corto" name="anioSel" [(ngModel)]="anioSel" [disabled]="periodo !== 'anio'">
                @for (a of anios(); track a) { <option [ngValue]="a">{{ a }}</option> }
              </select>
            </label>
            <label class="opcion">
              <input type="radio" name="periodo" value="rango" [(ngModel)]="periodo" />
              <span>Rango de fechas</span>
            </label>
            @if (periodo === 'rango') {
              <div class="fechas">
                <div class="campo">
                  <label for="r-desde">Desde</label>
                  <input id="r-desde" name="desde" type="date" class="control" [(ngModel)]="desde" />
                </div>
                <div class="campo">
                  <label for="r-hasta">Hasta</label>
                  <input id="r-hasta" name="hasta" type="date" class="control" [min]="desde" [(ngModel)]="hasta" />
                </div>
              </div>
            }
            <label class="opcion">
              <input type="radio" name="periodo" value="historial" [(ngModel)]="periodo" />
              <span>Todo el historial</span>
            </label>
          </fieldset>

          <fieldset>
            <legend>
              Contenido
              <button type="button" class="enlace" (click)="marcarTodos()">{{ todosMarcados() ? 'Quitar todos' : 'Marcar todos' }}</button>
            </legend>
            <div class="tipos">
              @for (t of tipos(); track t.id) {
                <label class="opcion">
                  <input type="checkbox" [checked]="marcados().has(t.id)" (change)="alternar(t.id)" />
                  <i [style.background]="t.color"></i>
                  <span>{{ t.nombre }}</span>
                </label>
              }
            </div>
            <p class="ayuda">Si incluye Vacaciones, el reporte también muestra el saldo de días pendientes.</p>
          </fieldset>

          @if (error(); as e) {
            <div class="alerta-error" role="alert">
              <app-icono nombre="alerta" [tamano]="20" />
              <div><strong>{{ e.titulo }}</strong><p>{{ e.mensaje }}</p></div>
            </div>
          }
        </div>

        <div class="acciones">
          <button type="button" class="btn btn-secundario" (click)="cerrar.emit()">Cancelar</button>
          <button type="submit" class="btn btn-primario" [disabled]="generando()">
            <app-icono nombre="descargar" [tamano]="16" />
            {{ generando() ? 'Generando…' : 'Descargar PDF' }}
          </button>
        </div>
      </form>
    </app-modal>
  `,
  styles: `
    .cuerpo { padding: 8px 4px 24px; }
    .modal-cabecera { padding: 20px 24px 8px; }
    .campos { display: flex; flex-direction: column; gap: 18px; padding: 12px 24px 0; }
    fieldset { border: none; padding: 0; margin: 0; display: flex; flex-direction: column; gap: 10px; }
    legend { font-size: 13px; font-weight: 600; margin-bottom: 8px; display: flex; gap: 12px; align-items: baseline; width: 100%; }
    .enlace { background: none; border: none; padding: 0; color: var(--primary-700); font-size: 12px; cursor: pointer;
      &:hover { text-decoration: underline; } }
    .opcion { display: flex; align-items: center; gap: 10px; font-size: 14px; cursor: pointer; }
    .opcion i { width: 10px; height: 10px; border-radius: 2px; flex: none; }
    .corto { width: auto; min-width: 96px; padding-top: 4px; padding-bottom: 4px; }
    .fechas { display: grid; grid-template-columns: 1fr 1fr; gap: 16px; padding-left: 26px; }
    .tipos { display: grid; grid-template-columns: 1fr 1fr; gap: 10px 16px; }
    .ayuda { font-size: 12px; color: var(--text-muted); }
    .acciones { display: flex; justify-content: flex-end; gap: 12px; padding: 24px 24px 0; }
    .btn-primario { display: inline-flex; align-items: center; gap: 8px; }
    @media (max-width: 520px) { .fechas, .tipos { grid-template-columns: 1fr; } }
  `,
})
export class ModalReporte implements OnInit {
  private readonly api = inject(ApiService);

  readonly trabajador = input.required<Trabajador>();
  readonly tipos = input.required<TipoRegistro[]>();
  /** Año que se muestra en el calendario: valor inicial del periodo. */
  readonly anio = input.required<number>();
  readonly cerrar = output<void>();

  protected periodo: Periodo = 'anio';
  protected anioSel = 0;
  protected desde = '';
  protected hasta = '';
  protected readonly marcados = signal(new Set<number>());
  protected readonly generando = signal(false);
  protected readonly error = signal<ErrorApi | null>(null);

  /** Años a elegir: del siguiente al actual hasta 10 años atrás. */
  protected readonly anios = computed(() => {
    const actual = new Date().getFullYear();
    return Array.from({ length: 12 }, (_, i) => actual + 1 - i);
  });
  protected readonly todosMarcados = computed(() => this.marcados().size === this.tipos().length);

  ngOnInit(): void {
    this.anioSel = this.anio();
    this.desde = `${this.anio()}-01-01`;
    this.hasta = `${this.anio()}-12-31`;
    this.marcados.set(new Set(this.tipos().map((t) => t.id)));
  }

  protected alternar(id: number): void {
    const s = new Set(this.marcados());
    if (s.has(id)) s.delete(id);
    else s.add(id);
    this.marcados.set(s);
  }

  protected marcarTodos(): void {
    this.marcados.set(this.todosMarcados() ? new Set() : new Set(this.tipos().map((t) => t.id)));
  }

  protected async descargar(): Promise<void> {
    this.error.set(null);
    if (!this.marcados().size) {
      return this.error.set({ titulo: 'Sin contenido', mensaje: 'Seleccione al menos un tipo de registro para el reporte.' });
    }
    let desde: string | undefined;
    let hasta: string | undefined;
    let sufijo = 'historial';
    if (this.periodo === 'anio') {
      desde = `${this.anioSel}-01-01`;
      hasta = `${this.anioSel}-12-31`;
      sufijo = String(this.anioSel);
    } else if (this.periodo === 'rango') {
      if (!this.desde || !this.hasta) return this.error.set({ titulo: 'Datos incompletos', mensaje: 'Ingrese las fechas desde y hasta.' });
      if (this.hasta < this.desde) return this.error.set({ titulo: 'Fechas no válidas', mensaje: 'La fecha hasta no puede ser anterior a la fecha desde.' });
      desde = this.desde;
      hasta = this.hasta;
      sufijo = `${desde}_${hasta}`;
    }
    // Todos marcados = no se envía el filtro (incluye también tipos que se agreguen después)
    const tipos = this.todosMarcados() ? undefined : [...this.marcados()];

    this.generando.set(true);
    try {
      const { archivo, nombre } = await this.api.reportePdf(this.trabajador().id, { desde, hasta, tipos });
      // El nombre lo define el backend (Content-Disposition); si no viene, se arma uno equivalente
      guardarArchivo(archivo, nombre ?? `reporte_${this.trabajador().dni}_${sufijo}.pdf`);
      this.cerrar.emit();
    } catch (e) {
      this.error.set(aErrorApi(e));
    } finally {
      this.generando.set(false);
    }
  }
}
