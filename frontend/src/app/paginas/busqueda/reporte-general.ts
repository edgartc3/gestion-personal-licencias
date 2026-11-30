import { Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ApiService, aErrorApi, guardarArchivo } from '../../core/api';
import { MESES, nombreMes } from '../../core/fechas';
import { ErrorApi } from '../../core/modelos';
import { Icono } from '../../compartido/iconos';

/** Descarga del Kardex de asistencia de todo el personal en Excel (una hoja por mes). */
@Component({
  selector: 'app-reporte-general',
  imports: [FormsModule, Icono],
  template: `
    <section class="tarjeta reporte" aria-labelledby="rg-titulo">
      <div class="cabecera">
        <span class="icono"><app-icono nombre="descargar" [tamano]="20" /></span>
        <div>
          <h2 id="rg-titulo">Reporte general del personal</h2>
          <p>Kardex de asistencia de todos los trabajadores en Excel: una hoja por cada mes seleccionado.</p>
        </div>
      </div>

      <div class="opciones">
        <div class="campo anio">
          <label for="rg-anio">Año</label>
          <select id="rg-anio" class="control" [ngModel]="anio()" (ngModelChange)="anio.set($event)">
            @for (a of anios; track a) { <option [ngValue]="a">{{ a }}</option> }
          </select>
        </div>

        <fieldset class="meses">
          <legend>
            Meses
            <label class="todos">
              <input type="checkbox" [checked]="todos()" [indeterminate]="!todos() && marcados().size > 0" (change)="alternarTodos()" />
              Todos los meses
            </label>
          </legend>
          <div class="grilla" role="group" aria-label="Meses a incluir">
            @for (m of meses; track m.numero) {
              <button type="button" class="mes" [class.activo]="marcados().has(m.numero)"
                      [attr.aria-pressed]="marcados().has(m.numero)" (click)="alternar(m.numero)">
                {{ m.nombre }}
              </button>
            }
          </div>
        </fieldset>
      </div>

      @if (error(); as e) {
        <div class="alerta-error" role="alert">
          <app-icono nombre="alerta" [tamano]="20" />
          <div><strong>{{ e.titulo }}</strong><p>{{ e.mensaje }}</p></div>
        </div>
      }

      <div class="pie">
        <span class="resumen">{{ resumen() }}</span>
        <button type="button" class="btn btn-primario" [disabled]="generando() || !marcados().size" (click)="descargar()">
          <app-icono nombre="descargar" [tamano]="16" />
          {{ generando() ? 'Generando…' : 'Descargar Excel' }}
        </button>
      </div>
    </section>
  `,
  styles: `
    .reporte { padding: 20px 24px; display: flex; flex-direction: column; gap: 18px; }
    .cabecera { display: flex; gap: 14px; align-items: flex-start;
      h2 { font-size: 16px; font-weight: 700; }
      p { font-size: 13px; color: var(--text-muted); margin-top: 4px; } }
    .icono { width: 40px; height: 40px; flex: none; border-radius: 10px; background: var(--primary-50); color: var(--primary-700);
      display: flex; align-items: center; justify-content: center; }
    .opciones { display: grid; grid-template-columns: 140px 1fr; gap: 24px; align-items: start; }
    fieldset { border: none; padding: 0; margin: 0; }
    legend { font-size: 13px; font-weight: 500; margin-bottom: 6px; display: flex; gap: 16px; align-items: center; width: 100%; }
    .todos { display: inline-flex; gap: 6px; align-items: center; font-weight: 400; color: var(--text-muted); cursor: pointer; }
    .grilla { display: grid; grid-template-columns: repeat(6, 1fr); gap: 8px; }
    .mes { border: 1px solid var(--border); background: #fff; color: var(--text-primary); border-radius: 8px;
      padding: 8px 4px; font-size: 13px; cursor: pointer;
      &:hover { background: var(--primary-50); }
      &.activo { background: var(--primary-600); border-color: var(--primary-600); color: #fff; } }
    .pie { display: flex; justify-content: space-between; align-items: center; gap: 16px; flex-wrap: wrap; }
    .resumen { font-size: 12px; color: var(--text-muted); }
    .btn-primario { display: inline-flex; align-items: center; gap: 8px; }
    @media (max-width: 700px) {
      .opciones { grid-template-columns: 1fr; }
      .grilla { grid-template-columns: repeat(3, 1fr); }
      .pie .btn { width: 100%; justify-content: center; }
    }
  `,
})
export class ReporteGeneral {
  private readonly api = inject(ApiService);

  private readonly actual = new Date().getFullYear();
  /** Del año siguiente hasta 10 años atrás. */
  protected readonly anios = Array.from({ length: 12 }, (_, i) => this.actual + 1 - i);
  protected readonly meses = MESES.map((_, i) => ({ numero: i + 1, nombre: nombreMes(i) }));

  protected readonly anio = signal(this.actual);
  protected readonly marcados = signal(new Set(this.meses.map((m) => m.numero)));
  protected readonly generando = signal(false);
  protected readonly error = signal<ErrorApi | null>(null);

  protected readonly todos = computed(() => this.marcados().size === 12);
  protected readonly resumen = computed(() => {
    const n = this.marcados().size;
    if (n === 0) return 'Seleccione al menos un mes.';
    if (n === 12) return `Se generarán 12 hojas: de enero a diciembre de ${this.anio()}.`;
    const nombres = [...this.marcados()].sort((a, b) => a - b).map((m) => MESES[m - 1]);
    return `Se ${n === 1 ? 'generará 1 hoja' : `generarán ${n} hojas`}: ${nombres.join(', ')} de ${this.anio()}.`;
  });

  protected alternar(mes: number): void {
    const s = new Set(this.marcados());
    if (s.has(mes)) s.delete(mes);
    else s.add(mes);
    this.marcados.set(s);
  }

  protected alternarTodos(): void {
    this.marcados.set(this.todos() ? new Set() : new Set(this.meses.map((m) => m.numero)));
  }

  protected async descargar(): Promise<void> {
    this.error.set(null);
    const meses = [...this.marcados()].sort((a, b) => a - b);
    if (!meses.length) {
      return this.error.set({ titulo: 'Sin meses', mensaje: 'Seleccione al menos un mes para el reporte.' });
    }
    this.generando.set(true);
    try {
      const { archivo, nombre } = await this.api.kardexExcel(this.anio(), meses);
      guardarArchivo(archivo, nombre ?? `Kardex Red Hga. ${this.anio()}.xlsx`);
    } catch (e) {
      this.error.set(aErrorApi(e));
    } finally {
      this.generando.set(false);
    }
  }
}
