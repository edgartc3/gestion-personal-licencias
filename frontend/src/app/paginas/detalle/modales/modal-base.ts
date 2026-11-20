import { Component, input, output } from '@angular/core';

/**
 * Fondo oscuro + caja blanca de las ventanas emergentes.
 * Se cierra con la tecla Esc o al hacer clic fuera de la ventana.
 */
@Component({
  selector: 'app-modal',
  host: { '(document:keydown.escape)': 'cerrar.emit()' },
  template: `
    <div class="overlay" (click)="cerrar.emit()">
      <div class="modal" role="dialog" aria-modal="true" [attr.aria-label]="etiqueta()"
           [style.max-width.px]="ancho()" (click)="$event.stopPropagation()">
        <ng-content />
      </div>
    </div>
  `,
})
export class ModalBase {
  readonly ancho = input(560);
  readonly etiqueta = input('');
  readonly cerrar = output<void>();
}
