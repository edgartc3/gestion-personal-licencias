import { Component, OnInit, computed, inject, input, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ApiService, aErrorApi } from '../../../core/api';
import { desdeIso, diasEntre, diasHabilesEntre, dmy, esFinDeSemana } from '../../../core/fechas';
import { CODIGO_VACACIONES, ErrorApi, Registro, RegistroRequest, TipoRegistro, Trabajador } from '../../../core/modelos';
import { Icono } from '../../../compartido/iconos';
import { ModalBase } from './modal-base';

/** 05 · Nuevo registro  /  07 · Editar registro (tipo y días). */
@Component({
  selector: 'app-modal-formulario',
  imports: [ModalBase, Icono, FormsModule],
  template: `
    <app-modal [ancho]="560" [etiqueta]="titulo()" (cerrar)="cerrar.emit()">
      <form class="cuerpo" (ngSubmit)="guardar()" novalidate>
        <div class="modal-cabecera">
          <div class="titulos">
            <h2>{{ titulo() }}</h2>
            <p class="sub">{{ trabajador().nombreCompleto }} · DNI {{ trabajador().dni }}</p>
          </div>
          <button type="button" class="btn-icono" (click)="cerrar.emit()" aria-label="Cerrar"><app-icono nombre="cerrar" /></button>
        </div>

        <div class="campos">
          <div class="campo">
            <label for="tipo">Tipo de registro</label>
            <select id="tipo" name="tipo" class="control" [(ngModel)]="tipoId" required>
              <option [ngValue]="null" disabled>Seleccione…</option>
              @for (t of tipos(); track t.id; let i = $index) {
                <option [ngValue]="t.id">{{ i + 1 }}. {{ t.nombre }}</option>
              }
            </select>
          </div>

          <div class="fechas">
            <div class="campo">
              <label for="desde">Desde</label>
              <input id="desde" name="desde" type="date" class="control" [ngModel]="desde()" (ngModelChange)="cambiarDesde($event)" required />
            </div>
            <div class="campo">
              <label for="hasta">Hasta</label>
              <input id="hasta" name="hasta" type="date" class="control" [min]="desde()" [ngModel]="hasta()" (ngModelChange)="hasta.set($event)" required />
            </div>
          </div>
          <p class="total">Total: {{ dias() }} {{ dias() === 1 ? 'día' : 'días' }} {{ tipoId == null || esVacaciones() ? 'calendario' : 'de lunes a viernes' }}</p>

          <div class="campo">
            <label for="doc">Documento de sustento <span class="opcional">(opcional)</span></label>
            <input id="doc" name="doc" class="control" maxlength="150" placeholder="Ej.: Res. Dir. N° 245-2026" [(ngModel)]="documento" />
          </div>

          @if (error(); as e) {
            <div class="alerta-error" role="alert">
              <app-icono nombre="alerta" [tamano]="20" />
              <div><strong>{{ e.titulo }}</strong><p>{{ e.mensaje }}</p></div>
            </div>
          }
        </div>

        <div class="acciones">
          <button type="button" class="btn btn-secundario" (click)="cancelar.emit()">Cancelar</button>
          <button type="submit" class="btn btn-primario" [disabled]="guardando()">
            {{ guardando() ? 'Guardando…' : registro() ? 'Guardar cambios' : 'Registrar' }}
          </button>
        </div>
      </form>
    </app-modal>
  `,
  styles: `
    .cuerpo { padding: 8px 4px 24px; }
    .modal-cabecera { padding: 20px 24px 8px; }
    .campos { display: flex; flex-direction: column; gap: 16px; padding: 12px 24px 0; }
    .fechas { display: grid; grid-template-columns: 1fr 1fr; gap: 16px; }
    .total { font-size: 12px; color: var(--text-muted); margin-top: -6px; }
    .opcional { font-weight: 400; color: var(--text-muted); }
    .acciones { display: flex; justify-content: flex-end; gap: 12px; padding: 24px 24px 0; }
    @media (max-width: 520px) { .fechas { grid-template-columns: 1fr; } }
  `,
})
export class ModalFormulario implements OnInit {
  private readonly api = inject(ApiService);

  readonly trabajador = input.required<Trabajador>();
  readonly tipos = input.required<TipoRegistro[]>();
  /** Si viene, se edita este registro; si no, se crea uno nuevo. */
  readonly registro = input<Registro | null>(null);
  /** Día del calendario en que se hizo clic (nuevo registro). */
  readonly fechaInicial = input<string | null>(null);

  readonly cerrar = output<void>();
  readonly cancelar = output<void>();
  readonly guardado = output<Registro>();

  protected tipoId: number | null = null;
  protected documento = '';
  protected readonly desde = signal('');
  protected readonly hasta = signal('');
  /** Vacaciones cuentan días calendario; los demás tipos, solo de lunes a viernes. */
  protected esVacaciones(): boolean {
    return this.tipos().find((t) => t.id === this.tipoId)?.codigo === CODIGO_VACACIONES;
  }

  protected dias(): number {
    return this.tipoId == null || this.esVacaciones()
      ? diasEntre(this.desde(), this.hasta())
      : diasHabilesEntre(this.desde(), this.hasta());
  }
  protected readonly guardando = signal(false);
  protected readonly error = signal<ErrorApi | null>(null);
  protected readonly titulo = computed(() => (this.registro() ? 'Editar registro' : 'Crear nuevo registro'));

  ngOnInit(): void {
    const r = this.registro();
    if (r) {
      this.tipoId = r.tipo.id;
      this.desde.set(r.fechaDesde);
      this.hasta.set(r.fechaHasta);
      this.documento = r.documento ?? '';
    } else {
      const f = this.fechaInicial() ?? '';
      this.desde.set(f);
      this.hasta.set(f);
    }
  }

  protected cambiarDesde(v: string): void {
    this.desde.set(v);
    if (!this.hasta() || this.hasta() < v) this.hasta.set(v);
  }

  protected async guardar(): Promise<void> {
    this.error.set(null);
    if (this.tipoId == null) return this.error.set({ titulo: 'Datos incompletos', mensaje: 'Seleccione el tipo de registro.' });
    if (!this.desde() || !this.hasta()) return this.error.set({ titulo: 'Datos incompletos', mensaje: 'Ingrese las fechas desde y hasta.' });
    if (this.hasta() < this.desde()) return this.error.set({ titulo: 'Fechas no válidas', mensaje: 'La fecha hasta no puede ser anterior a la fecha desde.' });

    // Salvo vacaciones, solo cuentan los días de lunes a viernes: no se empieza ni termina en fin de semana.
    const tipo = this.tipos().find((t) => t.id === this.tipoId);
    if (tipo && tipo.codigo !== CODIGO_VACACIONES) {
      for (const [campo, f] of [['desde', this.desde()], ['hasta', this.hasta()]]) {
        if (esFinDeSemana(f)) {
          return this.error.set({
            titulo: 'Día no permitido',
            mensaje: `El tipo «${tipo.nombre}» se registra solo de lunes a viernes (los sábados y domingos no se cuentan). `
              + `La fecha ${campo} ${dmy(f)} es ${desdeIso(f).getDay() === 6 ? 'sábado' : 'domingo'}; elija un día de lunes a viernes. `
              + 'Solo las vacaciones pueden incluir fines de semana.',
          });
        }
      }
    }

    const req: RegistroRequest = {
      tipoId: this.tipoId,
      fechaDesde: this.desde(),
      fechaHasta: this.hasta(),
      documento: this.documento.trim() || null,
    };
    this.guardando.set(true);
    try {
      const r = this.registro();
      const res = r ? await this.api.actualizarRegistro(r.id, req) : await this.api.crearRegistro(this.trabajador().id, req);
      this.guardado.emit(res);
    } catch (e) {
      this.error.set(aErrorApi(e));
    } finally {
      this.guardando.set(false);
    }
  }
}
