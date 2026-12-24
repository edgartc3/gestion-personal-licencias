import { Component, OnInit, computed, inject, input, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ApiService, aErrorApi } from '../../core/api';
import { dmy } from '../../core/fechas';
import { ErrorApi, Feriado } from '../../core/modelos';
import { Icono } from '../../compartido/iconos';
import { ModalBase } from '../detalle/modales/modal-base';

/** Agregar un feriado a un año, o editar / trasladar uno existente. */
@Component({
  selector: 'app-modal-feriado',
  imports: [ModalBase, Icono, FormsModule],
  template: `
    <app-modal [ancho]="480" [etiqueta]="titulo()" (cerrar)="cerrar.emit()">
      <form class="cuerpo" (ngSubmit)="guardar()" novalidate>
        <div class="modal-cabecera">
          <div class="titulos">
            <h2>{{ titulo() }}</h2>
            @if (feriado(); as f) { <p class="sub">El cambio vale solo para {{ f.anio }}.</p> }
          </div>
          <button type="button" class="btn-icono" (click)="cerrar.emit()" aria-label="Cerrar"><app-icono nombre="cerrar" /></button>
        </div>
        <div class="campos">
          <div class="campo">
            <label for="f-fecha">Fecha</label>
            <input id="f-fecha" name="fecha" type="date" class="control" [min]="minimo()" [max]="maximo()"
                   [ngModel]="fecha()" (ngModelChange)="fecha.set($event)" />
            @if (feriado()?.fechaOriginal; as o) {
              @if (o !== fecha()) {
                <p class="original">Fecha original: {{ dmy(o) }}.
                  <button type="button" (click)="fecha.set(o)">Volver a la fecha original</button></p>
              }
            }
          </div>
          <div class="campo">
            <label for="f-nombre">Nombre del feriado</label>
            <input id="f-nombre" name="nombre" class="control" maxlength="100" [(ngModel)]="nombre" />
          </div>
          <div class="campo">
            <label for="f-doc">Disposición del gobierno <span class="opcional">(opcional)</span></label>
            <input id="f-doc" name="doc" class="control" maxlength="150" placeholder="Ej.: número del decreto supremo" [(ngModel)]="documento" />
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
    .original { font-size: 12px; color: var(--text-muted); }
    .original button { border: 0; padding: 0; background: none; color: var(--primary-700); font-weight: 600; text-decoration: underline; }
  `,
})
export class ModalFeriado implements OnInit {
  private readonly api = inject(ApiService);

  /** Si viene, se edita; si no, se agrega uno nuevo. */
  readonly feriado = input<Feriado | null>(null);
  readonly anio = input.required<number>();
  readonly cerrar = output<void>();
  readonly guardado = output<Feriado>();

  protected readonly titulo = computed(() => (this.feriado() ? 'Editar o trasladar feriado' : `Agregar feriado a ${this.anio()}`));
  protected readonly minimo = computed(() => `${this.anio()}-01-01`);
  protected readonly maximo = computed(() => `${this.anio()}-12-31`);
  protected readonly fecha = signal('');
  protected nombre = '';
  protected documento = '';
  protected readonly guardando = signal(false);
  protected readonly error = signal<ErrorApi | null>(null);
  protected readonly dmy = dmy;

  ngOnInit(): void {
    const f = this.feriado();
    if (!f) return;
    this.fecha.set(f.fecha);
    this.nombre = f.nombre;
    this.documento = f.documento ?? '';
  }

  protected async guardar(): Promise<void> {
    this.error.set(null);
    if (!this.fecha()) return this.error.set({ titulo: 'Datos incompletos', mensaje: 'Ingrese la fecha del feriado.' });
    if (this.fecha() < this.minimo() || this.fecha() > this.maximo()) {
      return this.error.set({ titulo: 'Fecha no válida', mensaje: `Elija un día del año ${this.anio()}.` });
    }
    if (!this.nombre.trim()) return this.error.set({ titulo: 'Datos incompletos', mensaje: 'Ingrese el nombre del feriado.' });
    this.guardando.set(true);
    try {
      this.guardado.emit(await this.api.guardarFeriado(this.feriado()?.id ?? null,
        { fecha: this.fecha(), nombre: this.nombre.trim(), documento: this.documento.trim() || null }));
    } catch (e) {
      this.error.set(aErrorApi(e));
    } finally {
      this.guardando.set(false);
    }
  }
}
