import { Component, ElementRef, OnDestroy, OnInit, computed, inject, input, output, signal, viewChild } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ApiService, aErrorApi } from '../../core/api';
import { ErrorApi, Establecimiento, Rol, Trabajador, Usuario } from '../../core/modelos';
import { generarPassword } from '../../core/password';
import { Icono } from '../../compartido/iconos';
import { ModalBase } from '../detalle/modales/modal-base';

/** Espera tras la última tecla antes de buscar trabajadores. */
const ESPERA_MS = 300;
/** La lista tiene desplazamiento: alcanza para ver todo el personal de un establecimiento. */
const MAX_RESULTADOS = 200;

/** Crear o editar un usuario. */
@Component({
  selector: 'app-modal-usuario',
  imports: [ModalBase, Icono, FormsModule],
  template: `
    <app-modal [ancho]="560" [etiqueta]="titulo()" (cerrar)="cerrar.emit()">
      <form class="cuerpo" (ngSubmit)="guardar()" novalidate autocomplete="off">
        <div class="modal-cabecera">
          <div class="titulos"><h2>{{ titulo() }}</h2></div>
          <button type="button" class="btn-icono" (click)="cerrar.emit()" aria-label="Cerrar"><app-icono nombre="cerrar" /></button>
        </div>
        <div class="campos">
          <div class="campo buscador">
            <label for="u-nombre">Nombre completo</label>
            <input id="u-nombre" name="nombre" class="control" maxlength="150" autocomplete="off"
                   [placeholder]="usuario() ? '' : 'Busque por DNI, apellidos y nombres o establecimiento'"
                   [ngModel]="nombre()" (ngModelChange)="escribirNombre($event)" (keydown.escape)="cerrarResultados($event)" />
            @if (resultados(); as rs) {
              <div class="resultados" role="group" aria-label="Trabajadores encontrados">
                @for (t of rs.slice(0, maxResultados); track t.id) {
                  <button type="button" (click)="elegir(t)" (keydown.escape)="cerrarResultados($event)">
                    <strong>{{ t.nombreCompleto }}</strong>
                    <span>{{ t.tipoDocumento }} {{ t.dni }} · {{ t.establecimiento }}</span>
                  </button>
                } @empty { <p>No se encontraron trabajadores.</p> }
                @if (rs.length > maxResultados) { <p>Hay {{ rs.length - maxResultados }} más: siga escribiendo.</p> }
              </div>
            }
          </div>
          @if (!usuario()) {
            <!-- Al crear, el establecimiento es el del trabajador elegido y no se puede cambiar -->
            <div class="campo">
              <span class="etiqueta">Establecimiento</span>
              <p class="fijo" [class.vacio]="!establecimiento()">{{ establecimiento() ?? 'Se completa al elegir al trabajador' }}</p>
            </div>
          }
          <div class="campo">
            <label for="u-username">Usuario</label>
            <input id="u-username" name="username" class="control" maxlength="50" autocomplete="off" [(ngModel)]="username" />
          </div>
          <div class="campo">
            <label for="u-password">Contraseña @if (usuario()) { <span class="opcional">(vacía = no cambia)</span> }</label>
            <div class="clave">
              <input id="u-password" #clave name="password" [type]="verPassword() ? 'text' : 'password'" class="control" maxlength="72"
                     autocomplete="new-password" spellcheck="false" placeholder="Mínimo 8 caracteres"
                     [ngModel]="password()" (ngModelChange)="password.set($event); copiada.set(false)" />
              <button type="button" class="btn btn-secundario" (click)="verPassword.set(!verPassword())">{{ verPassword() ? 'Ocultar' : 'Ver' }}</button>
              <button type="button" class="btn btn-secundario" (click)="generar()">Generar</button>
              <button type="button" class="btn btn-secundario" [disabled]="!password()" (click)="copiar()">{{ copiada() ? 'Copiada' : 'Copiar' }}</button>
            </div>
            @if (password()) { <p class="nota">Cópiela antes de guardar: después no se podrá ver.</p> }
          </div>
          <div class="campo">
            <label for="u-rol">Rol</label>
            <select id="u-rol" name="rol" class="control" [disabled]="propio()" [ngModel]="rol()" (ngModelChange)="rol.set($event)">
              <option value="NORMAL">Normal</option>
              <option value="ADMIN">Administrador (gestiona usuarios y feriados, y ve todo el personal)</option>
            </select>
          </div>
          @if (usuario()) {
            <div class="campo">
              <label for="u-est">Establecimiento @if (rol() === 'ADMIN') { <span class="opcional">(opcional)</span> }</label>
              <select id="u-est" name="est" class="control" [(ngModel)]="establecimientoId">
                <option [ngValue]="null">{{ rol() === 'ADMIN' ? 'Ninguno' : 'Seleccione…' }}</option>
                @for (e of establecimientos(); track e.id) { <option [ngValue]="e.id">{{ e.nombre }}</option> }
              </select>
            </div>
          }
          <label class="activo"><input type="checkbox" name="activo" [disabled]="propio()" [(ngModel)]="activo" /> Activo (puede iniciar sesión)</label>
          @if (error(); as e) {
            <div class="alerta-error" role="alert"><app-icono nombre="alerta" [tamano]="20" /><div><strong>{{ e.titulo }}</strong><p>{{ e.mensaje }}</p></div></div>
          }
        </div>
        <div class="acciones">
          <button type="button" class="btn btn-secundario" (click)="cerrar.emit()">Cancelar</button>
          <button type="submit" class="btn btn-primario" [disabled]="guardando()">{{ guardando() ? 'Guardando…' : 'Guardar' }}</button>
        </div>
      </form>
    </app-modal>
  `,
  styles: `
    .cuerpo { padding: 8px 4px 24px; }
    .campos { display: flex; flex-direction: column; gap: 16px; padding: 4px 24px 0; }
    .buscador { position: relative; }
    .resultados { position: absolute; top: calc(100% + 4px); left: 0; right: 0; z-index: 10; max-height: 300px; overflow-y: auto;
      background: #fff; border: 1px solid var(--border); border-radius: 8px; box-shadow: 0 8px 24px rgba(15, 23, 33, .16); }
    .resultados button { display: block; width: 100%; padding: 9px 14px; border: 0; border-bottom: 1px solid var(--border-soft);
      background: none; text-align: left; }
    .resultados button:hover, .resultados button:focus-visible { background: var(--primary-50); }
    .resultados strong { display: block; font-size: 13px; font-weight: 600; }
    .resultados span, .resultados p, .nota { font-size: 12px; color: var(--text-muted); }
    .resultados p { padding: 9px 14px; }
    .clave { display: flex; gap: 8px; }
    .clave .control { flex: 1; min-width: 0; font-family: Consolas, monospace; }
    .clave .btn { padding: 0 12px; font-size: 13px; }
    .etiqueta { font-size: 13px; font-weight: 500; }
    .fijo { min-height: 44px; padding: 11px 14px; border-radius: 8px; background: var(--surface-page); }
    .fijo.vacio { color: var(--text-muted); }
    .opcional { font-weight: 400; color: var(--text-muted); }
    .activo { display: flex; align-items: center; gap: 8px; font-size: 13px; }
    .acciones { display: flex; justify-content: flex-end; gap: 12px; padding: 24px 24px 0; }
    @media (max-width: 520px) { .clave { flex-wrap: wrap; } .clave .control { flex-basis: 100%; } .clave .btn { height: 36px; } }
  `,
})
export class ModalUsuario implements OnInit, OnDestroy {
  private readonly api = inject(ApiService);

  /** Si viene, se edita; si no, se crea uno nuevo. */
  readonly usuario = input<Usuario | null>(null);
  readonly establecimientos = input.required<Establecimiento[]>();
  /** Es el usuario de la sesión: no puede quitarse el rol ni desactivarse. */
  readonly propio = input(false);
  readonly cerrar = output<void>();
  readonly guardado = output<Usuario>();

  protected readonly titulo = computed(() => (this.usuario() ? 'Editar usuario' : 'Nuevo usuario'));
  protected readonly rol = signal<Rol>('NORMAL');
  protected readonly nombre = signal('');
  protected readonly username = signal('');
  protected readonly password = signal('');
  protected readonly verPassword = signal(false);
  protected readonly copiada = signal(false);
  private readonly campoClave = viewChild.required<ElementRef<HTMLInputElement>>('clave');
  protected readonly establecimientoId = signal<number | null>(null);
  protected readonly establecimiento = computed(() => this.establecimientos().find((e) => e.id === this.establecimientoId())?.nombre);
  protected activo = true;
  protected readonly guardando = signal(false);

  protected readonly maxResultados = MAX_RESULTADOS;
  /** Trabajadores encontrados (null = lista cerrada). */
  protected readonly resultados = signal<Trabajador[] | null>(null);
  private espera?: ReturnType<typeof setTimeout>;
  /** Número de la consulta más reciente, para descartar respuestas que llegan tarde. */
  private consulta = 0;

  protected readonly error = signal<ErrorApi | null>(null);

  ngOnInit(): void {
    const u = this.usuario();
    if (!u) {
      this.generar();
      return;
    }
    this.nombre.set(u.nombre);
    this.username.set(u.username);
    this.rol.set(u.rol);
    this.establecimientoId.set(u.establecimiento?.id ?? null);
    this.activo = u.activo;
  }

  ngOnDestroy(): void {
    clearTimeout(this.espera);
  }

  /**
   * Al crear, busca en los trabajadores mientras se escribe. Si ya había uno elegido, se descartan sus datos.
   * Solo un administrador puede no estar en la lista: el usuario normal necesita el establecimiento.
   */
  protected escribirNombre(texto: string): void {
    this.nombre.set(texto);
    if (this.usuario()) return;
    this.cerrarResultados();
    if (this.establecimientoId() != null) {
      this.establecimientoId.set(null);
      this.username.set('');
    }
    const q = texto.trim();
    if (q.length < 2) return;
    const n = this.consulta;
    this.espera = setTimeout(async () => {
      try {
        const encontrados = await this.api.buscarTrabajadoresParaUsuario(q);
        if (n === this.consulta) this.resultados.set(encontrados);
      } catch (e) {
        if (n === this.consulta) this.error.set(aErrorApi(e));
      }
    }, ESPERA_MS);
  }

  /** Cierra la lista; con Esc, sin cerrar también la ventana. */
  protected cerrarResultados(ev?: Event): void {
    if (ev && this.resultados()) ev.stopPropagation();
    clearTimeout(this.espera);
    this.consulta++;
    this.resultados.set(null);
  }

  /** Completa nombre, usuario y establecimiento con los datos del trabajador. */
  protected async elegir(t: Trabajador): Promise<void> {
    this.cerrarResultados();
    const n = this.consulta;
    this.error.set(null);
    try {
      const s = await this.api.sugerirUsuario(t.id);
      if (n !== this.consulta) return;
      this.nombre.set(s.nombre);
      this.username.set(s.username);
      this.establecimientoId.set(s.establecimientoId);
    } catch (e) {
      this.error.set(aErrorApi(e));
    }
  }

  protected generar(): void {
    this.password.set(generarPassword());
    this.verPassword.set(true);
    this.copiada.set(false);
  }

  protected async copiar(): Promise<void> {
    try {
      await navigator.clipboard.writeText(this.password());
      this.copiada.set(true);
    } catch {
      // Sin HTTPS (p. ej. desde otra PC de la red) el navegador no ofrece clipboard: se copia desde el campo
      const campo = this.campoClave().nativeElement;
      campo.type = 'text';
      campo.select();
      this.copiada.set(document.execCommand('copy'));
      campo.type = this.verPassword() ? 'text' : 'password';
    }
  }

  protected async guardar(): Promise<void> {
    this.error.set(null);
    if (!this.usuario() && this.rol() === 'NORMAL' && this.establecimientoId() == null) {
      return this.error.set({ titulo: 'Datos incompletos', mensaje: 'Busque al trabajador y elíjalo de la lista.' });
    }
    this.guardando.set(true);
    try {
      // Las validaciones las hace el backend y su mensaje se muestra en el formulario
      this.guardado.emit(await this.api.guardarUsuario(this.usuario()?.id ?? null, {
        username: this.username().trim(), nombre: this.nombre().trim(), rol: this.rol(),
        establecimientoId: this.establecimientoId(), activo: this.activo, password: this.password() || null,
      }));
    } catch (e) {
      this.error.set(aErrorApi(e));
    } finally {
      this.guardando.set(false);
    }
  }
}
