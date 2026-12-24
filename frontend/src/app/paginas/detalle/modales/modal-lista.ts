import { Component, OnInit, inject, input, output, signal } from '@angular/core';
import { ApiService, aErrorApi } from '../../../core/api';
import { dmy } from '../../../core/fechas';
import { ErrorApi, Registro, ResumenTipo, Trabajador, CODIGO_VACACIONES } from '../../../core/modelos';
import { Icono } from '../../../compartido/iconos';
import { ModalBase } from './modal-base';

/** 04 · Detalle por tipo: todos los registros del año de un tipo (al hacer clic en un panel). */
@Component({
  selector: 'app-modal-lista',
  imports: [ModalBase, Icono],
  template: `
    <app-modal [ancho]="760" [etiqueta]="panel().tipo.nombre" (cerrar)="cerrar.emit()">
      <div class="modal-cabecera">
        <span class="color" [style.background]="panel().tipo.color"></span>
        <div class="titulos">
          <h2>{{ panel().tipo.nombre }}</h2>
          <p class="sub">{{ subtitulo() }}</p>
        </div>
        <button type="button" class="btn-icono" (click)="cerrar.emit()" aria-label="Cerrar"><app-icono nombre="cerrar" /></button>
      </div>

      @if (error(); as e) {
        <div class="cuerpo"><div class="alerta-error"><app-icono nombre="alerta" [tamano]="20" /><div><strong>{{ e.titulo }}</strong><p>{{ e.mensaje }}</p></div></div></div>
      } @else if (cargando()) {
        <p class="vacio">Cargando…</p>
      } @else if (registros().length === 0) {
        <div class="vacio">
          <strong>Sin registros en el periodo</strong>
          <p>Este trabajador no tiene días registrados para este tipo.</p>
        </div>
      } @else {
        <table>
          <thead><tr><th>N°</th><th>DESDE</th><th>HASTA</th><th>DÍAS</th>@if (esVacaciones()) {<th>AÑO</th>}<th>DOCUMENTO DE SUSTENTO</th></tr></thead>
          <tbody>
            @for (r of registros(); track r.id; let i = $index) {
              <tr (click)="verRegistro.emit(r)" title="Ver, editar o eliminar este registro">
                <td>{{ i + 1 }}</td><td>{{ dmy(r.fechaDesde) }}</td><td>{{ dmy(r.fechaHasta) }}</td>
                <td>{{ r.dias }}</td>
                @if (esVacaciones()) { <td>{{ r.anioVacaciones ?? '—' }}</td> }
                <td>{{ r.documento || '—' }}</td>
              </tr>
            }
          </tbody>
        </table>
      }

      <div class="pie">
        <strong>Total: {{ panel().diasAnio }} {{ panel().diasAnio === 1 ? 'día' : 'días' }}</strong>
        <button type="button" class="btn btn-secundario" (click)="cerrar.emit()">Cerrar</button>
      </div>
    </app-modal>
  `,
  styles: `
    table { width: 100%; border-collapse: collapse; }
    th { background: var(--primary-50); color: var(--primary-700); font-size: 12px; font-weight: 600; text-align: left; padding: 10px 24px; }
    td { padding: 13px 24px; border-top: 1px solid var(--border-soft); }
    tbody tr { cursor: pointer; } tbody tr:hover { background: #fafbfc; }
    th:first-child, td:first-child { width: 68px; }
    .vacio { padding: 24px; text-align: center; color: var(--text-muted); }
    .vacio strong { display: block; color: var(--text-primary); margin-bottom: 4px; }
    .cuerpo { padding: 0 24px 16px; }
    .pie { display: flex; align-items: center; justify-content: space-between; padding: 16px 24px; border-top: 1px solid var(--border); }
  `,
})
export class ModalLista implements OnInit {
  private readonly api = inject(ApiService);

  readonly trabajador = input.required<Trabajador>();
  readonly panel = input.required<ResumenTipo>();
  readonly anio = input.required<number>();
  readonly pendientes = input(0);
  readonly cerrar = output<void>();
  readonly verRegistro = output<Registro>();

  protected readonly registros = signal<Registro[]>([]);
  protected readonly cargando = signal(true);
  protected readonly error = signal<ErrorApi | null>(null);
  protected readonly dmy = dmy;

  async ngOnInit(): Promise<void> {
    try {
      const a = this.anio();
      this.registros.set(await this.api.registros(this.trabajador().id, `${a}-01-01`, `${a}-12-31`, this.panel().tipo.id));
    } catch (e) {
      this.error.set(aErrorApi(e));
    } finally {
      this.cargando.set(false);
    }
  }

  protected esVacaciones(): boolean {
    return this.panel().tipo.codigo === CODIGO_VACACIONES;
  }

  protected subtitulo(): string {
    const p = this.panel();
    const base = `${this.trabajador().nombreCompleto} · Periodo ${this.anio()}`;
    if (this.esVacaciones()) {
      return `${base} · ${p.diasAnio} días utilizados · ${this.pendientes()} días no utilizados`;
    }
    return `${base} · ${p.diasAnio} ${p.diasAnio === 1 ? 'día solicitado' : 'días solicitados'}`;
  }
}
