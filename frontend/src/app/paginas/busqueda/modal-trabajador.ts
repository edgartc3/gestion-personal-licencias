import { Component, OnInit, computed, inject, input, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ApiService, aErrorApi } from '../../core/api';
import { Catalogos, ErrorApi, Opcion, Trabajador, TrabajadorDatos } from '../../core/modelos';
import { Icono } from '../../compartido/iconos';
import { ModalBase } from '../detalle/modales/modal-base';

/** Condiciones laborales de cada régimen, en el orden en que se muestran (nombres de la tabla condicion_laboral). */
const CONDICIONES_POR_REGIMEN: Record<string, string[]> = {
  'Regimen 1057 (CAS)': ['Contratado a Plazo Determinado', 'Contratado a Plazo Indeterminado'],
  'Regimen 276': ['Contratado 276 - Plazo fijo', 'Nombrado', 'Designado', 'Destacado', 'Reincorporado'],
};

/** Crear un trabajador o editar sus datos personales y laborales (solo administradores). */
@Component({
  selector: 'app-modal-trabajador',
  imports: [ModalBase, Icono, FormsModule],
  template: `
    <app-modal [ancho]="720" [etiqueta]="titulo()" (cerrar)="cerrar.emit()">
      <form (ngSubmit)="guardar()" novalidate autocomplete="off">
        <div class="modal-cabecera">
          <div class="titulos">
            <h2>{{ titulo() }}</h2>
            @if (trabajador(); as t) { <p class="sub">{{ t.nombreCompleto }}</p> }
          </div>
          <button type="button" class="btn-icono" (click)="cerrar.emit()" aria-label="Cerrar"><app-icono nombre="cerrar" /></button>
        </div>
        <div class="cuerpo">
          @if (catalogos(); as c) {
            <fieldset>
              <legend>Datos personales</legend>
              <div class="grilla">
                <div class="campo">
                  <label for="t-tipo">Tipo de documento</label>
                  <select id="t-tipo" name="tipo" class="control" [(ngModel)]="d.tipoDocumentoId">
                    <option [ngValue]="null">Seleccione…</option>
                    @for (o of c.tiposDocumento; track o.id) { <option [ngValue]="o.id">{{ o.nombre }}</option> }
                  </select>
                </div>
                <div class="campo">
                  <label for="t-dni">Número de documento</label>
                  <input id="t-dni" name="dni" class="control" maxlength="12" autocomplete="off" [(ngModel)]="d.dni" />
                </div>
                <div class="campo">
                  <label for="t-paterno">Apellido paterno</label>
                  <input id="t-paterno" name="paterno" class="control" maxlength="60" autocomplete="off" [(ngModel)]="d.apellidoPaterno" />
                </div>
                <div class="campo">
                  <label for="t-materno">Apellido materno <span class="opcional">(opcional)</span></label>
                  <input id="t-materno" name="materno" class="control" maxlength="60" autocomplete="off" [(ngModel)]="d.apellidoMaterno" />
                </div>
                <div class="campo">
                  <label for="t-nombres">Nombres</label>
                  <input id="t-nombres" name="nombres" class="control" maxlength="100" autocomplete="off" [(ngModel)]="d.nombres" />
                </div>
                <div class="campo">
                  <label for="t-genero">Género</label>
                  <select id="t-genero" name="genero" class="control" [(ngModel)]="d.generoId">
                    <option [ngValue]="null">Seleccione…</option>
                    @for (o of c.generos; track o.id) { <option [ngValue]="o.id">{{ o.nombre }}</option> }
                  </select>
                </div>
                <div class="campo">
                  <label for="t-profesion">Profesión <span class="opcional">(opcional)</span></label>
                  <select id="t-profesion" name="profesion" class="control" [(ngModel)]="d.profesionId">
                    <option [ngValue]="null">No indicada</option>
                    @for (o of c.profesiones; track o.id) { <option [ngValue]="o.id">{{ o.nombre }}</option> }
                  </select>
                </div>
              </div>
            </fieldset>
            <fieldset>
              <legend>Datos laborales</legend>
              <div class="grilla">
                <div class="campo">
                  <label for="t-est">Establecimiento</label>
                  <select id="t-est" name="est" class="control" [(ngModel)]="d.establecimientoId">
                    <option [ngValue]="null">Seleccione…</option>
                    @for (o of c.establecimientos; track o.id) { <option [ngValue]="o.id">{{ o.nombre }}</option> }
                  </select>
                </div>
                <div class="campo">
                  <label for="t-cargo">Cargo</label>
                  <select id="t-cargo" name="cargo" class="control" [(ngModel)]="d.cargoId">
                    <option [ngValue]="null">Seleccione…</option>
                    @for (o of c.cargos; track o.id) { <option [ngValue]="o.id">{{ o.nombre }}</option> }
                  </select>
                </div>
                <div class="campo">
                  <label for="t-regimen">Régimen laboral</label>
                  <select id="t-regimen" name="regimen" class="control" [(ngModel)]="d.regimenLaboral" (ngModelChange)="alCambiarRegimen(c)">
                    <option [ngValue]="null">Seleccione…</option>
                    @for (r of c.regimenes; track r) { <option [ngValue]="r">{{ r }}</option> }
                  </select>
                </div>
                <div class="campo">
                  <label for="t-condicion">Condición laboral</label>
                  <select id="t-condicion" name="condicion" class="control" [disabled]="!d.regimenLaboral" [(ngModel)]="d.condicionLaboralId">
                    <option [ngValue]="null">{{ d.regimenLaboral ? 'Seleccione…' : 'Seleccione primero el régimen' }}</option>
                    @for (o of condiciones(c); track o.id) { <option [ngValue]="o.id">{{ o.nombre }}</option> }
                  </select>
                </div>
                <div class="campo">
                  <label for="t-inicio">Inicio de labores</label>
                  <input id="t-inicio" name="inicio" type="date" class="control" [(ngModel)]="d.fechaInicio" />
                </div>
                <div class="campo">
                  <label for="t-fin">Fin de labores <span class="opcional">(vacío = sigue laborando)</span></label>
                  <input id="t-fin" name="fin" type="date" class="control" [min]="d.fechaInicio" [(ngModel)]="d.fechaFin" />
                </div>
              </div>
              @if (trabajador(); as t) {
                <label class="activo"><input type="checkbox" name="activo" [(ngModel)]="d.activo" /> Activo (si no lo está, no se puede ver su detalle)</label>
                @if (!t.activo && d.activo && d.fechaFin) { <p class="nota">Si volvió a laborar después de cesar, cancele y use «Reingreso»: así se conserva el periodo anterior.</p> }
              }
            </fieldset>
          } @else if (!error()) { <p class="cargando">Cargando…</p> }
          @if (error(); as e) {
            <div class="alerta-error" role="alert"><app-icono nombre="alerta" [tamano]="20" /><div><strong>{{ e.titulo }}</strong><p>{{ e.mensaje }}</p></div></div>
          }
        </div>
        <div class="acciones">
          <button type="button" class="btn btn-secundario" (click)="cerrar.emit()">Cancelar</button>
          <button type="submit" class="btn btn-primario" [disabled]="guardando() || !catalogos()">{{ guardando() ? 'Guardando…' : 'Guardar' }}</button>
        </div>
      </form>
    </app-modal>
  `,
  styles: `
    form { padding: 8px 4px 24px; }
    .cuerpo { display: flex; flex-direction: column; gap: 20px; padding: 4px 24px 0; }
    fieldset { border: 0; margin: 0; padding: 0; min-width: 0; }
    legend { padding: 0; margin-bottom: 12px; font-weight: 600; color: var(--primary-700); }
    .grilla { display: grid; grid-template-columns: 1fr 1fr; gap: 14px 16px; }
    .campo { min-width: 0; }
    .opcional { font-weight: 400; color: var(--text-muted); }
    .control:disabled { background: var(--surface-page); color: var(--text-muted); }
    .activo { display: flex; align-items: center; gap: 8px; margin-top: 16px; font-size: 13px; }
    .nota { margin-top: 6px; font-size: 13px; color: #6b4e00; }
    .cargando { color: var(--text-muted); }
    .acciones { display: flex; justify-content: flex-end; gap: 12px; padding: 24px 24px 0; }
    @media (max-width: 520px) { .grilla { grid-template-columns: 1fr; } }
  `,
})
export class ModalTrabajador implements OnInit {
  private readonly api = inject(ApiService);

  /** Si viene, se edita; si no, se crea uno nuevo. */
  readonly trabajador = input<Trabajador | null>(null);
  readonly cerrar = output<void>();
  readonly guardado = output<Trabajador>();

  protected readonly titulo = computed(() => (this.trabajador() ? 'Editar trabajador' : 'Nuevo trabajador'));
  protected readonly catalogos = signal<Catalogos | null>(null);
  protected readonly guardando = signal(false);
  protected readonly error = signal<ErrorApi | null>(null);
  protected d: TrabajadorDatos = {
    tipoDocumentoId: null, dni: '', apellidoPaterno: '', apellidoMaterno: null, nombres: '', generoId: null, profesionId: null,
    cargoId: null, condicionLaboralId: null, establecimientoId: null, regimenLaboral: null, fechaInicio: null, fechaFin: null, activo: true,
  };

  /** Régimen y condición con que se abrió la edición. */
  private guardados: Pick<TrabajadorDatos, 'regimenLaboral' | 'condicionLaboralId'> | null = null;

  async ngOnInit(): Promise<void> {
    try {
      const id = this.trabajador()?.id;
      const [catalogos, datos] = await Promise.all([this.api.catalogos(), id == null ? null : this.api.datosTrabajador(id)]);
      if (datos) {
        this.d = datos;
        this.guardados = { regimenLaboral: datos.regimenLaboral, condicionLaboralId: datos.condicionLaboralId };
      } else this.d.tipoDocumentoId = catalogos.tiposDocumento.find((t) => t.nombre === 'DNI')?.id ?? null;
      this.catalogos.set(catalogos);
    } catch (e) {
      this.error.set(aErrorApi(e));
    }
  }

  /** Condiciones del régimen elegido. Al editar, también la que ya tenía con ese régimen, aunque hoy no le corresponda. */
  protected condiciones(c: Catalogos): Opcion[] {
    const { regimenLaboral } = this.d;
    if (!regimenLaboral) return [];
    const opciones = (CONDICIONES_POR_REGIMEN[regimenLaboral] ?? [])
      .map((nombre) => c.condiciones.find((o) => o.nombre === nombre))
      .filter((o) => o !== undefined);
    const previa = this.guardados?.regimenLaboral === regimenLaboral
      ? c.condiciones.find((o) => o.id === this.guardados?.condicionLaboralId) : undefined;
    return previa && !opciones.includes(previa) ? [...opciones, previa] : opciones;
  }

  /** La condición elegida se borra si no corresponde al nuevo régimen. */
  protected alCambiarRegimen(c: Catalogos): void {
    if (!this.condiciones(c).some((o) => o.id === this.d.condicionLaboralId)) this.d.condicionLaboralId = null;
  }

  protected async guardar(): Promise<void> {
    if (this.guardando()) return;
    this.error.set(null);
    const falta = this.faltante();
    if (falta) return this.error.set({ titulo: 'Datos incompletos', mensaje: falta });
    this.guardando.set(true);
    try {
      // Las demás validaciones las hace el backend y su mensaje se muestra en el formulario
      this.guardado.emit(await this.api.guardarTrabajador(this.trabajador()?.id ?? null, {
        ...this.d, fechaInicio: this.d.fechaInicio || null, fechaFin: this.d.fechaFin || null,
      }));
    } catch (e) {
      this.error.set(aErrorApi(e));
    } finally {
      this.guardando.set(false);
    }
  }

  /** Primer dato obligatorio sin llenar, en el orden del formulario. */
  private faltante(): string | null {
    const d = this.d;
    if (d.tipoDocumentoId == null) return 'Seleccione el tipo de documento.';
    if (!d.dni.trim()) return 'Ingrese el número de documento.';
    if (!d.apellidoPaterno.trim()) return 'Ingrese el apellido paterno.';
    if (!d.nombres.trim()) return 'Ingrese los nombres.';
    if (d.generoId == null) return 'Seleccione el género.';
    if (d.establecimientoId == null) return 'Seleccione el establecimiento.';
    if (d.cargoId == null) return 'Seleccione el cargo.';
    if (d.regimenLaboral == null) return 'Seleccione el régimen laboral.';
    if (d.condicionLaboralId == null) return 'Seleccione la condición laboral.';
    if (!this.trabajador() && !d.fechaInicio) return 'Ingrese la fecha de inicio de labores.';
    return null;
  }
}
