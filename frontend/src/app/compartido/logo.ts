import { Component, input } from '@angular/core';

/** Logo "RH" con la cruz roja (círculo blanco). */
@Component({
  selector: 'app-logo',
  template: `
    <div class="logo" [style.width.px]="tamano()" [style.height.px]="tamano()">
      <span [style.font-size.px]="tamano() * 0.35">RH</span>
      <svg class="cruz" viewBox="0 0 10 10" [style.width.px]="tamano() * 0.3" aria-hidden="true">
        <path d="M3.5 0h3v3.5H10v3H6.5V10h-3V6.5H0v-3h3.5z" fill="#e0262f" />
      </svg>
    </div>
  `,
  styles: `
    .logo { position: relative; flex: none; border-radius: 50%; background: #fff;
      display: flex; align-items: center; justify-content: center; box-shadow: inset 0 0 0 3px #f1dfe7; }
    span { font-weight: 700; color: var(--text-primary); letter-spacing: -0.02em; }
    .cruz { position: absolute; top: 4%; right: 4%; }
  `,
})
export class Logo {
  readonly tamano = input(40);
}
