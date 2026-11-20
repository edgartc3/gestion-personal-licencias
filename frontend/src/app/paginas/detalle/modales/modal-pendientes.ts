import { Component, OnInit, inject, input, output, signal } from '@angular/core';
import { ApiService, aErrorApi } from '../../../core/api';
import { ErrorApi, PeriodoVacaciones, TipoRegistro, Trabajador } from '../../../core/modelos';
import { Icono } from '../../../compartido/iconos';
import { ModalBase } from './modal-base';

/** 04b · Vacaciones pendientes: saldo de los últimos 3 periodos (al pulsar la franja de pendientes). */
@Component({
  selector: 'app-modal-pendientes',
  imports: [ModalBase, Icono],
  template: `
    <app-modal [ancho]="760" etiqueta="Vacaciones pendientes" (cerrar)="cerrar.emit()">
      <div class="modal-cabecera">
        <span class="color" [style.background]="tipo()?.color ?? 'var(--primary-600)'"></span>
        <div class="titulos">
          <h2>Vacaciones pendientes</h2>
          <p class="sub">{{ trabajador().nombreCompleto }} · Saldo de los últimos 3 periodos ({{ anio() - 2 }}–{{ anio() }})</p>
        </div>
        <button type="button" class="btn-icono" (click)="cerrar.emit()" aria-label="Cerrar"><app-icono nombre="cerrar" /></button>
      </div>

      @if (error(); as e) {
        <div class="cuerpo"><div class="alerta-error"><app-icono nombre="alerta" [tamano]="20" /><div><strong>{{ e.titulo }}</strong><p>{{ e.mensaje }}</p></div></div></div>
      } @else if (cargando()) {
        <p class="vacio">Cargando…</p>
      } @else {
        <table>
          <thead><tr><th>N°</th><th>PERIODO</th><th>ASIGNADOS</th><th>USADOS</th><th>DÍAS PENDIENTES</th></tr></thead>
          <tbody>
            @for (p of periodos(); track p.anio; let i = $index) {
              <tr [class.actual]="p.anio === anio()">
                <td>{{ i + 1 }}</td><td>{{ p.anio }}</td><td>{{ p.asignados }}</td><td>{{ p.usados }}</td>
                <td><strong class="pend">{{ p.pendientes }}</strong></td>
              </tr>
            }
          </tbody>
        </table>
      }

      <div class="pie">
        <strong>Pendientes del periodo {{ anio() }}: {{ pendientes() }} {{ pendientes() === 1 ? 'día' : 'días' }}</strong>
        <button type="button" class="btn btn-secundario" (click)="cerrar.emit()">Cerrar</button>
      </div>
    </app-modal>
  `,
  styles: `
    table { width: 100%; border-collapse: collapse; }
    th { background: var(--primary-50); color: var(--primary-700); font-size: 12px; font-weight: 600; text-align: left; padding: 10px 24px; }
    td { padding: 13px 24px; border-top: 1px solid var(--border-soft); }
    th:first-child, td:first-child { width: 68px; }
    tr.actual { background: var(--success-50); }
    .pend { color: var(--success-600); }
    .vacio { padding: 24px; text-align: center; color: var(--text-muted); }
    .cuerpo { padding: 0 24px 16px; }
    .pie { display: flex; align-items: center; justify-content: space-between; padding: 16px 24px; border-top: 1px solid var(--border); background: var(--surface-page); }
  `,
})
export class ModalPendientes implements OnInit {
  private readonly api = inject(ApiService);

  readonly trabajador = input.required<Trabajador>();
  readonly tipo = input<TipoRegistro | undefined>();
  readonly anio = input.required<number>();
  readonly pendientes = input(0);
  readonly cerrar = output<void>();

  protected readonly periodos = signal<PeriodoVacaciones[]>([]);
  protected readonly cargando = signal(true);
  protected readonly error = signal<ErrorApi | null>(null);

  async ngOnInit(): Promise<void> {
    try {
      this.periodos.set(await this.api.vacacionesPorPeriodo(this.trabajador().id, this.anio()));
    } catch (e) {
      this.error.set(aErrorApi(e));
    } finally {
      this.cargando.set(false);
    }
  }
}
