import { Component, input } from '@angular/core';

export type NombreIcono = 'editar' | 'eliminar' | 'cerrar' | 'ver' | 'alerta' | 'calendario' | 'volver' | 'siguiente' | 'buscar' | 'descargar' | 'usuarios';

/** Íconos SVG en línea (trazo 2px, estilo de los íconos del Figma). */
@Component({
  selector: 'app-icono',
  template: `
    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"
         stroke-linejoin="round" aria-hidden="true" [style.width.px]="tamano()" [style.height.px]="tamano()">
      @switch (nombre()) {
        @case ('editar') { <path d="M17 3a2.85 2.83 0 1 1 4 4L7.5 20.5 2 22l1.5-5.5Z"/><path d="m15 5 4 4"/> }
        @case ('eliminar') { <path d="M3 6h18"/><path d="M19 6v14c0 1-1 2-2 2H7c-1 0-2-1-2-2V6"/><path d="M8 6V4c0-1 1-2 2-2h4c1 0 2 1 2 2v2"/><path d="M10 11v6"/><path d="M14 11v6"/> }
        @case ('cerrar') { <path d="M18 6 6 18"/><path d="m6 6 12 12"/> }
        @case ('ver') { <path d="M2.06 12.35a1 1 0 0 1 0-.7 10.75 10.75 0 0 1 19.88 0 1 1 0 0 1 0 .7 10.75 10.75 0 0 1-19.88 0"/><circle cx="12" cy="12" r="3"/> }
        @case ('alerta') { <circle cx="12" cy="12" r="10"/><path d="M12 8v4"/><path d="M12 16h.01"/> }
        @case ('calendario') { <rect x="3" y="4" width="18" height="18" rx="2"/><path d="M16 2v4"/><path d="M8 2v4"/><path d="M3 10h18"/> }
        @case ('volver') { <path d="m12 19-7-7 7-7"/><path d="M19 12H5"/> }
        @case ('siguiente') { <path d="m9 18 6-6-6-6"/> }
        @case ('descargar') { <path d="M12 15V3"/><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><path d="m7 10 5 5 5-5"/> }
        @case ('usuarios') { <path d="M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M22 21v-2a4 4 0 0 0-3-3.87"/><path d="M16 3.13a4 4 0 0 1 0 7.75"/> }
        @case ('buscar') { <circle cx="11" cy="11" r="8"/><path d="m21 21-4.3-4.3"/> }
      }
    </svg>
  `,
  styles: `:host { display: inline-flex; }`,
})
export class Icono {
  readonly nombre = input.required<NombreIcono>();
  readonly tamano = input(18);
}
