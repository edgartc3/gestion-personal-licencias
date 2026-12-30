import { Component, OnInit, computed, inject, input, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ApiService, aErrorApi } from '../../../core/api';
import { ErrorApi, EstimadoAnual, Trabajador, VacacionPendiente } from '../../../core/modelos';
import { Icono } from '../../../compartido/iconos';
import { ModalBase } from './modal-base';

interface Fila {
  anio: number;
  dias: number | null;
  documento: string;
}

/** Registrar los días de vacaciones ganados en los años que faltan, o corregir los de un año (solo administradores). */
@Component({
  selector: 'app-modal-ganadas',
  imports: [ModalBase, Icono, FormsModule],
  template: `
    <app-modal [ancho]="600" [etiqueta]="titulo()" (cerrar)="cerrar.emit()">
      <form (ngSubmit)="guardar()" novalidate>
        <div class="modal-cabecera">
          <div class="titulos">
            <h2>{{ titulo() }}</h2>
            <p class="sub">{{ trabajador().nombreCompleto }}</p>
          </div>
          <button type="button" class="btn-icono" (click)="cerrar.emit()" aria-label="Cerrar"><app-icono nombre="cerrar" /></button>
        </div>
        <div class="campos">
          <p class="nota">{{ editar() ? 'Corrija los días ganados.' : 'Ingrese los días ganados en cada año. Los años que deje en blanco no se registran.' }}
            El estimado es solo una referencia, según el tiempo de servicio y las licencias registradas.</p>
          @for (f of filas; track f.anio) {
            <div class="fila">
              <strong>{{ f.anio }}</strong>
              <div class="campo">
                <label [for]="'g-dias-' + f.anio">Días ganados</label>
                <input [id]="'g-dias-' + f.anio" [name]="'dias' + f.anio" type="number" class="control" min="1" max="60" step="1"
                       [attr.aria-describedby]="'g-est-' + f.anio" [(ngModel)]="f.dias" />
              </div>
              <div class="campo">
                <label [for]="'g-doc-' + f.anio">Documento <span class="opcional">(opcional)</span></label>
                <input [id]="'g-doc-' + f.anio" [name]="'doc' + f.anio" class="control" maxlength="150" [(ngModel)]="f.documento" />
              </div>
              <p class="estimado" [id]="'g-est-' + f.anio">
                @if (estimados()?.get(f.anio); as e) {
                  Estimado: <b>{{ e.estimado }} {{ e.estimado === 1 ? 'día' : 'días' }}</b>
                  @if (e.adelantados) { · {{ editar() ? 'Ya usados' : 'Ya adelantados' }}: <b>{{ e.adelantados }}</b> }
                } @else if (sinEstimado()) { No se pudo calcular el estimado. } @else { Calculando el estimado… }
              </p>
            </div>
          }
          @if (error(); as e) {
            <div class="alerta-error" role="alert"><app-icono nombre="alerta" [tamano]="20" /><div><strong>{{ e.titulo }}</strong><p>{{ e.mensaje }}</p></div></div>
          }
        </div>
        <div class="acciones">
          <button type="button" class="btn btn-secundario" (click)="cerrar.emit()">Cancelar</button>
          <button type="submit" class="btn btn-primario" [disabled]="guardando()">{{ guardando() ? 'Guardando…' : 'Guardar' }}</button>
        </div>
      </form>
    </app-modal>
  `,
  styles: `
    form { padding: 8px 4px 24px; }
    .campos { display: flex; flex-direction: column; gap: 16px; padding: 4px 24px 0; }
    .nota { font-size: 13px; color: var(--text-muted); }
    .fila { display: grid; grid-template-columns: 48px 120px 1fr; gap: 6px 16px; align-items: end; }
    .estimado { grid-column: 2 / -1; font-size: 13px; color: var(--text-muted); }
    .estimado b { color: var(--text-primary); }
    .fila > strong { line-height: 44px; }
    .opcional { font-weight: 400; color: var(--text-muted); }
    .acciones { display: flex; justify-content: flex-end; gap: 12px; padding: 24px 24px 0; }
    @media (max-width: 520px) { .fila { grid-template-columns: 1fr; gap: 6px; } .fila > strong { line-height: 1.4; } .estimado { grid-column: 1; } }
  `,
})
export class ModalGanadas implements OnInit {
  private readonly api = inject(ApiService);

  readonly trabajador = input.required<Trabajador>();
  /** Años sin vacaciones ganadas registradas. */
  readonly anios = input<number[]>([]);
  /** Si viene, se corrigen estas vacaciones ya registradas. */
  readonly editar = input<VacacionPendiente | null>(null);
  readonly cerrar = output<void>();
  /** Años que siguen faltando después de guardar. */
  readonly guardado = output<number[]>();
  readonly corregido = output<void>();

  protected readonly titulo = computed(() => (this.editar() ? 'Editar vacaciones ganadas' : 'Registrar vacaciones ganadas'));

  protected filas: Fila[] = [];
  /** Estimado por año; null mientras se calcula. */
  protected readonly estimados = signal<Map<number, EstimadoAnual> | null>(null);
  protected readonly sinEstimado = signal(false);
  protected readonly guardando = signal(false);
  protected readonly error = signal<ErrorApi | null>(null);

  async ngOnInit(): Promise<void> {
    const v = this.editar();
    this.filas = v ? [{ anio: v.anio, dias: v.dias, documento: v.documento ?? '' }]
      : this.anios().map((anio) => ({ anio, dias: null, documento: '' }));
    try {
      const lista = await this.api.estimadosVacaciones(this.trabajador().id, v?.anio);
      this.estimados.set(new Map(lista.map((e) => [e.anio, e])));
    } catch {
      this.sinEstimado.set(true); // es solo una referencia: se puede registrar sin ella
    }
  }

  protected async guardar(): Promise<void> {
    if (this.guardando()) return;
    this.error.set(null);
    const sinDias = this.filas.find((f) => f.dias == null && f.documento.trim());
    if (sinDias) return this.error.set({ titulo: 'Datos incompletos', mensaje: `Ingrese los días ganados en ${sinDias.anio}.` });
    const llenas = this.filas.filter((f) => f.dias != null);
    if (!llenas.length) return this.error.set({ titulo: 'Datos incompletos', mensaje: this.editar() ? 'Ingrese los días ganados.' : 'Ingrese los días de al menos un año.' });
    const mala = llenas.find((f) => !Number.isInteger(f.dias) || f.dias! < 1 || f.dias! > 60);
    if (mala) return this.error.set({ titulo: 'Días no válidos', mensaje: `Los días de ${mala.anio} deben ser un número entero de 1 a 60.` });
    this.guardando.set(true);
    try {
      const vacaciones = llenas.map((f) => ({ anio: f.anio, dias: f.dias!, documento: f.documento.trim() || null }));
      const id = this.trabajador().id;
      if (this.editar()) {
        await this.api.corregirVacaciones(id, vacaciones[0]);
        this.corregido.emit();
      } else {
        this.guardado.emit(await this.api.registrarVacaciones(id, vacaciones));
      }
    } catch (e) {
      this.error.set(aErrorApi(e));
    } finally {
      this.guardando.set(false);
    }
  }
}
