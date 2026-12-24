import { Component, input, output } from '@angular/core';
import { dmy } from '../../../core/fechas';
import { Registro, Trabajador } from '../../../core/modelos';
import { Icono } from '../../../compartido/iconos';
import { ModalBase } from './modal-base';

/** 06 · Detalle de un registro, con los íconos de editar y eliminar. */
@Component({
  selector: 'app-modal-registro',
  imports: [ModalBase, Icono],
  template: `
    <app-modal [ancho]="560" [etiqueta]="registro().tipo.nombre" (cerrar)="cerrar.emit()">
      <div class="modal-cabecera">
        <span class="color" [style.background]="registro().tipo.color"></span>
        <div class="titulos">
          <h2>{{ registro().tipo.nombre }}</h2>
          <p class="sub">{{ trabajador().nombreCompleto }} · {{ trabajador().tipoDocumento }} {{ trabajador().dni }}</p>
        </div>
        <div class="acciones">
          <button type="button" class="btn-icono editar" (click)="editar.emit()" title="Editar" aria-label="Editar registro">
            <app-icono nombre="editar" />
          </button>
          <button type="button" class="btn-icono eliminar" (click)="eliminar.emit()" title="Eliminar" aria-label="Eliminar registro">
            <app-icono nombre="eliminar" />
          </button>
          <span class="separador"></span>
          <button type="button" class="btn-icono" (click)="cerrar.emit()" title="Cerrar" aria-label="Cerrar">
            <app-icono nombre="cerrar" />
          </button>
        </div>
      </div>
      <dl>
        <div><dt>Tipo de registro</dt><dd class="fuerte">{{ registro().tipo.nombre }}</dd></div>
        <div><dt>Desde</dt><dd>{{ dmy(registro().fechaDesde) }}</dd></div>
        <div><dt>Hasta</dt><dd>{{ dmy(registro().fechaHasta) }}</dd></div>
        <div><dt>Días</dt><dd>{{ registro().dias }} {{ registro().dias === 1 ? 'día' : 'días' }}</dd></div>
        @if (registro().anioVacaciones; as anio) {
          <div><dt>Año de las vacaciones</dt><dd>{{ anio }}</dd></div>
        }
        <div><dt>Documento de sustento</dt><dd>{{ registro().documento || '—' }}</dd></div>
      </dl>
    </app-modal>
  `,
  styles: `
    .editar { color: var(--primary-700); }
    .eliminar { color: #d64545; }
    dl { margin: 0; padding: 4px 24px 24px; }
    dl > div { display: flex; gap: 16px; padding: 12px 0; border-bottom: 1px solid var(--border-soft); }
    dl > div:last-child { border-bottom: 0; }
    dt { width: 180px; flex: none; font-size: 13px; font-weight: 500; color: var(--text-muted); }
    dd { margin: 0; }
    .fuerte { font-weight: 600; }
  `,
})
export class ModalRegistro {
  readonly trabajador = input.required<Trabajador>();
  readonly registro = input.required<Registro>();
  readonly cerrar = output<void>();
  readonly editar = output<void>();
  readonly eliminar = output<void>();
  protected readonly dmy = dmy;
}
