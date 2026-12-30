import { Component, OnInit, inject, input, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ApiService, aErrorApi } from '../../core/api';
import { Catalogos, ErrorApi, Trabajador } from '../../core/modelos';
import { Icono } from '../../compartido/iconos';
import { ModalBase } from '../detalle/modales/modal-base';

/** Reingreso de un trabajador que cesó, en el mismo o en otro establecimiento (solo administradores). */
@Component({
  selector: 'app-modal-reingreso',
  imports: [ModalBase, Icono, FormsModule],
  template: `
    <app-modal [ancho]="720" etiqueta="Registrar reingreso" (cerrar)="cerrar.emit()">
      <form (ngSubmit)="guardar()" novalidate autocomplete="off">
        <div class="modal-cabecera">
          <div class="titulos">
            <h2>Registrar reingreso</h2>
            <p class="sub">{{ trabajador().nombreCompleto }} · {{ trabajador().tipoDocumento }} {{ trabajador().dni }}</p>
          </div>
          <button type="button" class="btn-icono" (click)="cerrar.emit()" aria-label="Cerrar"><app-icono nombre="cerrar" /></button>
        </div>
        <div class="cuerpo">
          @if (catalogos(); as c) {
            <fieldset>
              <legend>Periodo que terminó (se conserva)</legend>
              <p class="anterior">{{ trabajador().establecimiento }} · {{ trabajador().cargo }} · {{ trabajador().regimenLaboral }}</p>
              <div class="grilla">
                <div class="campo">
                  <label for="r-inicio-ant">Inicio</label>
                  <input id="r-inicio-ant" name="inicioAnt" type="date" class="control" [ngModel]="trabajador().fechaInicio" disabled />
                </div>
                <div class="campo">
                  <label for="r-fin">Fin</label>
                  <input id="r-fin" name="fin" type="date" class="control" [min]="trabajador().fechaInicio" [(ngModel)]="finAnterior" />
                </div>
              </div>
            </fieldset>
            <fieldset>
              <legend>Nuevo periodo</legend>
              <div class="grilla">
              <div class="campo">
                <label for="r-inicio">Fecha de reingreso</label>
                <input id="r-inicio" name="inicio" type="date" class="control" [min]="finAnterior" [(ngModel)]="fechaInicio" />
              </div>
              <div class="campo">
                <label for="r-est">Establecimiento</label>
                <select id="r-est" name="est" class="control" [(ngModel)]="establecimientoId">
                  <option [ngValue]="null">Seleccione…</option>
                  @for (o of c.establecimientos; track o.id) { <option [ngValue]="o.id">{{ o.nombre }}</option> }
                </select>
              </div>
              <div class="campo">
                <label for="r-cargo">Cargo</label>
                <select id="r-cargo" name="cargo" class="control" [(ngModel)]="cargoId">
                  <option [ngValue]="null">Seleccione…</option>
                  @for (o of c.cargos; track o.id) { <option [ngValue]="o.id">{{ o.nombre }}</option> }
                </select>
              </div>
              <div class="campo">
                <label for="r-regimen">Régimen laboral</label>
                <select id="r-regimen" name="regimen" class="control" [(ngModel)]="regimenLaboral">
                  <option [ngValue]="null">Seleccione…</option>
                  @for (r of c.regimenes; track r) { <option [ngValue]="r">{{ r }}</option> }
                </select>
              </div>
              <div class="campo">
                <label for="r-condicion">Condición laboral</label>
                <select id="r-condicion" name="condicion" class="control" [(ngModel)]="condicionLaboralId">
                  <option [ngValue]="null">Seleccione…</option>
                  @for (o of c.condiciones; track o.id) { <option [ngValue]="o.id">{{ o.nombre }}</option> }
                </select>
              </div>
              </div>
            </fieldset>
          } @else if (!error()) { <p class="anterior">Cargando…</p> }
          @if (error(); as e) {
            <div class="alerta-error" role="alert"><app-icono nombre="alerta" [tamano]="20" /><div><strong>{{ e.titulo }}</strong><p>{{ e.mensaje }}</p></div></div>
          }
        </div>
        <div class="acciones">
          <button type="button" class="btn btn-secundario" (click)="cerrar.emit()">Cancelar</button>
          <button type="submit" class="btn btn-primario" [disabled]="guardando() || !catalogos()">{{ guardando() ? 'Guardando…' : 'Registrar reingreso' }}</button>
        </div>
      </form>
    </app-modal>
  `,
  styles: `
    form { padding: 8px 4px 24px; }
    .cuerpo { display: flex; flex-direction: column; gap: 20px; padding: 4px 24px 0; }
    fieldset { border: 0; margin: 0; padding: 0; min-width: 0; }
    legend { padding: 0; margin-bottom: 12px; font-weight: 600; color: var(--primary-700); }
    .anterior { margin-bottom: 12px; font-size: 13px; color: var(--text-muted); }
    .grilla { display: grid; grid-template-columns: 1fr 1fr; gap: 14px 16px; }
    .campo { min-width: 0; }
    .control:disabled { background: var(--surface-page); color: var(--text-muted); }
    .acciones { display: flex; justify-content: flex-end; gap: 12px; padding: 24px 24px 0; }
    @media (max-width: 520px) { .grilla { grid-template-columns: 1fr; } }
  `,
})
export class ModalReingreso implements OnInit {
  private readonly api = inject(ApiService);

  readonly trabajador = input.required<Trabajador>();
  readonly cerrar = output<void>();
  readonly guardado = output<Trabajador>();

  protected readonly catalogos = signal<Catalogos | null>(null);
  protected readonly guardando = signal(false);
  protected readonly error = signal<ErrorApi | null>(null);
  protected finAnterior: string | null = null;
  protected fechaInicio: string | null = null;
  /** Sin valor propuesto: puede ser otro. Los demás datos parten de los del periodo anterior. */
  protected establecimientoId: number | null = null;
  protected cargoId: number | null = null;
  protected condicionLaboralId: number | null = null;
  protected regimenLaboral: string | null = null;

  async ngOnInit(): Promise<void> {
    this.finAnterior = this.trabajador().fechaFin;
    try {
      const [catalogos, d] = await Promise.all([this.api.catalogos(), this.api.datosTrabajador(this.trabajador().id)]);
      this.cargoId = d.cargoId;
      this.condicionLaboralId = d.condicionLaboralId;
      this.regimenLaboral = d.regimenLaboral;
      this.catalogos.set(catalogos);
    } catch (e) {
      this.error.set(aErrorApi(e));
    }
  }

  protected async guardar(): Promise<void> {
    if (this.guardando()) return;
    this.error.set(null);
    const { finAnterior, fechaInicio, establecimientoId, cargoId, condicionLaboralId, regimenLaboral } = this;
    const incompleto = (mensaje: string) => this.error.set({ titulo: 'Datos incompletos', mensaje });
    if (!finAnterior) return incompleto('Ingrese el fin del periodo anterior.');
    if (!fechaInicio) return incompleto('Ingrese la fecha de reingreso.');
    if (establecimientoId == null) return incompleto('Seleccione el establecimiento.');
    if (cargoId == null) return incompleto('Seleccione el cargo.');
    if (regimenLaboral == null) return incompleto('Seleccione el régimen laboral.');
    if (condicionLaboralId == null) return incompleto('Seleccione la condición laboral.');
    this.guardando.set(true);
    try {
      this.guardado.emit(await this.api.reingresar(this.trabajador().id,
        { finAnterior, fechaInicio, establecimientoId, cargoId, condicionLaboralId, regimenLaboral }));
    } catch (e) {
      this.error.set(aErrorApi(e));
    } finally {
      this.guardando.set(false);
    }
  }
}
