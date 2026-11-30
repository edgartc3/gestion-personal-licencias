import { Component, computed, input, output } from '@angular/core';
import { dmy } from '../../../core/fechas';
import { TipoRegistro, Trabajador, VacacionPendiente, prorratearUso, totalPendientes } from '../../../core/modelos';
import { Icono } from '../../../compartido/iconos';
import { ModalBase } from './modal-base';

/**
 * 04b · Vacaciones pendientes por año (al pulsar la franja de pendientes).
 * Los días utilizados en el año se prorratean entre los años pendientes, empezando por el más antiguo.
 */
@Component({
  selector: 'app-modal-pendientes',
  imports: [ModalBase, Icono],
  template: `
    <app-modal [ancho]="820" etiqueta="Vacaciones pendientes" (cerrar)="cerrar.emit()">
      <div class="modal-cabecera">
        <span class="color" [style.background]="tipo()?.color ?? 'var(--primary-600)'"></span>
        <div class="titulos">
          <h2>Vacaciones pendientes</h2>
          <p class="sub">{{ trabajador().nombreCompleto }} · {{ usados() }} {{ usados() === 1 ? 'día utilizado' : 'días utilizados' }} en {{ anio() }}</p>
        </div>
        <button type="button" class="btn-icono" (click)="cerrar.emit()" aria-label="Cerrar"><app-icono nombre="cerrar" /></button>
      </div>

      @if (pendientes().length === 0) {
        <p class="vacio">El trabajador no tiene vacaciones pendientes.</p>
      } @else {
        <table>
          <thead><tr><th>N°</th><th>AÑO</th><th>DÍAS GANADOS</th><th>USO EN {{ anio() }}</th><th>DÍAS PENDIENTES</th><th>FECHA DE REGISTRO</th></tr></thead>
          <tbody>
            @for (p of pendientes(); track p.anio; let i = $index) {
              <tr>
                <td>{{ i + 1 }}</td><td>{{ p.anio }}</td>
                <td>{{ p.dias }}</td>
                <td [class.usado]="uso()[i] > 0">{{ uso()[i] }}</td>
                <td><strong class="pend">{{ p.dias - uso()[i] }}</strong></td>
                <td>{{ dmy(p.fechaRegistro) }}</td>
              </tr>
            }
          </tbody>
        </table>
      }

      <div class="pie">
        <strong>Saldo pendiente: {{ total() }} {{ total() === 1 ? 'día' : 'días' }}</strong>
        <button type="button" class="btn btn-secundario" (click)="cerrar.emit()">Cerrar</button>
      </div>
    </app-modal>
  `,
  styles: `
    table { width: 100%; border-collapse: collapse; }
    th { background: var(--primary-50); color: var(--primary-700); font-size: 12px; font-weight: 600; text-align: left; padding: 10px 24px; }
    td { padding: 13px 24px; border-top: 1px solid var(--border-soft); }
    th:first-child, td:first-child { width: 68px; }
    .pend { color: var(--success-600); }
    .usado { font-weight: 600; }
    .vacio { padding: 24px; text-align: center; color: var(--text-muted); }
    .pie { display: flex; align-items: center; justify-content: space-between; padding: 16px 24px; border-top: 1px solid var(--border); background: var(--surface-page); }
  `,
})
export class ModalPendientes {
  readonly trabajador = input.required<Trabajador>();
  readonly tipo = input<TipoRegistro | undefined>();
  readonly anio = input.required<number>();
  /** Días de vacaciones utilizados en el año. */
  readonly usados = input(0);
  readonly pendientes = input<VacacionPendiente[]>([]);
  readonly cerrar = output<void>();

  protected readonly uso = computed(() => prorratearUso(this.pendientes(), this.usados()));
  protected readonly total = computed(() => totalPendientes(this.pendientes(), this.usados()));
  protected readonly dmy = dmy;
}
