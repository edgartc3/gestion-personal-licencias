import { Component, inject, input, output, signal } from '@angular/core';
import { ApiService, aErrorApi } from '../../../core/api';
import { dmy } from '../../../core/fechas';
import { ErrorApi, Registro, Trabajador } from '../../../core/modelos';
import { Icono } from '../../../compartido/iconos';
import { ModalBase } from './modal-base';

/** 08 · Confirmación para eliminar un registro. */
@Component({
  selector: 'app-modal-eliminar',
  imports: [ModalBase, Icono],
  template: `
    <app-modal [ancho]="440" etiqueta="Eliminar registro" (cerrar)="cerrar.emit()">
      <div class="cuerpo">
        <span class="icono"><app-icono nombre="eliminar" [tamano]="22" /></span>
        <h2>¿Eliminar este registro?</h2>
        <p>
          Se eliminará el registro de {{ registro().tipo.nombre }} del {{ dmy(registro().fechaDesde) }} al
          {{ dmy(registro().fechaHasta) }} ({{ registro().dias }} {{ registro().dias === 1 ? 'día' : 'días' }}) de
          {{ trabajador().nombreCompleto }}. Esta acción no se puede deshacer.
        </p>
        @if (error(); as e) {
          <div class="alerta-error" role="alert"><app-icono nombre="alerta" [tamano]="20" /><div><strong>{{ e.titulo }}</strong><p>{{ e.mensaje }}</p></div></div>
        }
        <div class="acciones">
          <button type="button" class="btn btn-secundario" (click)="cancelar.emit()">Cancelar</button>
          <button type="button" class="btn btn-peligro" [disabled]="eliminando()" (click)="confirmar()">
            {{ eliminando() ? 'Eliminando…' : 'Eliminar' }}
          </button>
        </div>
      </div>
    </app-modal>
  `,
  styles: `
    .cuerpo { padding: 24px; display: flex; flex-direction: column; gap: 16px; }
    .icono { width: 48px; height: 48px; border-radius: 50%; background: #fdecec; color: #d64545;
      display: flex; align-items: center; justify-content: center; }
    h2 { font-size: 18px; font-weight: 700; }
    p { color: var(--text-muted); line-height: 21px; }
    .acciones { display: flex; justify-content: flex-end; gap: 12px; padding-top: 8px; }
  `,
})
export class ModalEliminar {
  private readonly api = inject(ApiService);

  readonly trabajador = input.required<Trabajador>();
  readonly registro = input.required<Registro>();
  readonly cerrar = output<void>();
  readonly cancelar = output<void>();
  readonly eliminado = output<void>();

  protected readonly eliminando = signal(false);
  protected readonly error = signal<ErrorApi | null>(null);
  protected readonly dmy = dmy;

  protected async confirmar(): Promise<void> {
    this.eliminando.set(true);
    this.error.set(null);
    try {
      await this.api.eliminarRegistro(this.registro().id);
      this.eliminado.emit();
    } catch (e) {
      this.error.set(aErrorApi(e));
    } finally {
      this.eliminando.set(false);
    }
  }
}
