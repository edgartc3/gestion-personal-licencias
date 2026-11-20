import { Component, input } from '@angular/core';

/** Pie de página con el copyright. */
@Component({
  selector: 'app-pie',
  template: `<footer [class.con-borde]="borde()">© {{ anio }} edtucno. Todos los derechos reservados.</footer>`,
  styles: `
    footer { padding: 16px 40px; text-align: center; font-size: 12px; color: var(--text-muted); }
    footer.con-borde { border-top: 1px solid var(--border); }
  `,
})
export class Pie {
  readonly borde = input(true);
  protected readonly anio = new Date().getFullYear();
}
