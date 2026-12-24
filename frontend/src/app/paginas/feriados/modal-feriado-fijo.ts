import { Component, OnInit, computed, inject, input, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ApiService, aErrorApi } from '../../core/api';
import { MESES, nombreMes } from '../../core/fechas';
import { ErrorApi, FeriadoFijo } from '../../core/modelos';
import { Icono } from '../../compartido/iconos';
import { ModalBase } from '../detalle/modales/modal-base';

/** Agregar o editar un feriado de la plantilla (día y mes, sin año). */
@Component({
  selector: 'app-modal-feriado-fijo',
  imports: [ModalBase, Icono, FormsModule],
  template: `
    <app-modal [ancho]="480" [etiqueta]="titulo()" (cerrar)="cerrar.emit()">
      <form class="cuerpo" (ngSubmit)="guardar()" novalidate>
        <div class="modal-cabecera">
          <div class="titulos">
            <h2>{{ titulo() }}</h2>
            <p class="sub">Se usará al generar los feriados de cada año.</p>
          </div>
          <button type="button" class="btn-icono" (click)="cerrar.emit()" aria-label="Cerrar"><app-icono nombre="cerrar" /></button>
        </div>
        <div class="campos">
          <div class="fecha">
            <div class="campo">
              <label for="ff-dia">Día</label>
              <input id="ff-dia" name="dia" type="number" min="1" max="31" class="control" [(ngModel)]="dia" />
            </div>
            <div class="campo">
              <label for="ff-mes">Mes</label>
              <select id="ff-mes" name="mes" class="control" [(ngModel)]="mes">
                <option [ngValue]="null" disabled>Seleccione…</option>
                @for (m of meses; track m.numero) { <option [ngValue]="m.numero">{{ m.nombre }}</option> }
              </select>
            </div>
          </div>
          <div class="campo">
            <label for="ff-nombre">Nombre del feriado</label>
            <input id="ff-nombre" name="nombre" class="control" maxlength="100" [(ngModel)]="nombre" />
          </div>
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
    .cuerpo { padding: 8px 4px 24px; }
    .campos { display: flex; flex-direction: column; gap: 16px; padding: 4px 24px 0; }
    .opcional { font-weight: 400; color: var(--text-muted); }
    .acciones { display: flex; justify-content: flex-end; gap: 12px; padding: 24px 24px 0; }
    .fecha { display: grid; grid-template-columns: 110px 1fr; gap: 16px; }
  `,
})
export class ModalFeriadoFijo implements OnInit {
  private readonly api = inject(ApiService);

  /** Si viene, se edita; si no, se agrega uno nuevo. */
  readonly feriado = input<FeriadoFijo | null>(null);
  readonly cerrar = output<void>();
  readonly guardado = output<FeriadoFijo>();

  protected readonly titulo = computed(() => (this.feriado() ? 'Editar feriado fijo' : 'Agregar feriado fijo'));
  protected readonly meses = MESES.map((_, i) => ({ numero: i + 1, nombre: nombreMes(i) }));
  protected dia: number | null = null;
  protected mes: number | null = null;
  protected nombre = '';
  protected readonly guardando = signal(false);
  protected readonly error = signal<ErrorApi | null>(null);

  ngOnInit(): void {
    const f = this.feriado();
    if (!f) return;
    this.dia = f.dia;
    this.mes = f.mes;
    this.nombre = f.nombre;
  }

  protected async guardar(): Promise<void> {
    this.error.set(null);
    if (this.dia == null || this.mes == null || !this.nombre.trim()) {
      return this.error.set({ titulo: 'Datos incompletos', mensaje: 'Ingrese el día, el mes y el nombre del feriado.' });
    }
    this.guardando.set(true);
    try {
      this.guardado.emit(await this.api.guardarFeriadoFijo(this.feriado()?.id ?? null,
        { dia: this.dia, mes: this.mes, nombre: this.nombre.trim() }));
    } catch (e) {
      this.error.set(aErrorApi(e));
    } finally {
      this.guardando.set(false);
    }
  }
}
