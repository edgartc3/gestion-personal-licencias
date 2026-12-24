import { Component, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ApiService, aErrorApi } from '../../core/api';
import { AuthService } from '../../core/auth';
import { ErrorApi, Establecimiento, Usuario } from '../../core/modelos';
import { Encabezado } from '../../compartido/encabezado';
import { Icono } from '../../compartido/iconos';
import { Pie } from '../../compartido/pie';
import { ModalBase } from '../detalle/modales/modal-base';
import { ModalUsuario } from './modal-usuario';

type Modal = { tipo: 'formulario'; usuario: Usuario | null } | { tipo: 'eliminar'; usuario: Usuario };

/** Gestión de usuarios (solo administradores). */
@Component({
  selector: 'app-usuarios',
  imports: [RouterLink, Encabezado, Pie, Icono, ModalBase, ModalUsuario],
  templateUrl: './usuarios.html',
  styleUrl: './usuarios.scss',
})
export class Usuarios {
  private readonly api = inject(ApiService);
  private readonly auth = inject(AuthService);

  protected readonly usuarios = signal<Usuario[]>([]);
  protected readonly establecimientos = signal<Establecimiento[]>([]);
  protected readonly cargando = signal(true);
  protected readonly error = signal<ErrorApi | null>(null);
  protected readonly modal = signal<Modal | null>(null);
  protected readonly eliminando = signal(false);
  protected readonly errorEliminar = signal<ErrorApi | null>(null);
  /** Nombre de usuario de quien tiene la sesión: no puede eliminarse a sí mismo. */
  protected readonly propio = computed(() => this.auth.sesion()?.username);

  constructor() {
    void this.cargar();
  }

  protected async cargar(): Promise<void> {
    try {
      const [usuarios, establecimientos] = await Promise.all([this.api.usuarios(), this.api.establecimientos()]);
      this.usuarios.set(usuarios);
      this.establecimientos.set(establecimientos);
      this.error.set(null);
    } catch (e) {
      this.error.set(aErrorApi(e));
    } finally {
      this.cargando.set(false);
    }
  }

  protected abrir(m: Modal): void {
    this.errorEliminar.set(null);
    this.modal.set(m);
  }

  protected cerrar(): void {
    this.modal.set(null);
  }

  protected guardado(): void {
    this.cerrar();
    void this.cargar();
  }

  protected async eliminar(u: Usuario): Promise<void> {
    this.eliminando.set(true);
    this.errorEliminar.set(null);
    try {
      await this.api.eliminarUsuario(u.id);
      this.guardado();
    } catch (e) {
      this.errorEliminar.set(aErrorApi(e));
    } finally {
      this.eliminando.set(false);
    }
  }
}
