import { Component, computed, effect, inject, signal } from '@angular/core';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { ApiService, aErrorApi } from '../../core/api';
import { AuthService } from '../../core/auth';
import { ErrorApi, Trabajador } from '../../core/modelos';
import { Encabezado } from '../../compartido/encabezado';
import { Icono } from '../../compartido/iconos';
import { Pie } from '../../compartido/pie';
import { ModalReingreso } from './modal-reingreso';
import { ModalTrabajador } from './modal-trabajador';
import { ReporteGeneral } from './reporte-general';

/** Espera tras la última tecla antes de consultar al backend. */
const ESPERA_MS = 300;
const MINIMO = 2;

@Component({
  selector: 'app-busqueda',
  imports: [RouterLink, Encabezado, Pie, Icono, ModalReingreso, ModalTrabajador, ReporteGeneral],
  templateUrl: './busqueda.html',
  styleUrl: './busqueda.scss',
})
export class Busqueda {
  private readonly api = inject(ApiService);
  private readonly router = inject(Router);

  private readonly auth = inject(AuthService);

  protected readonly esAdmin = this.auth.esAdmin;
  /** Formulario abierto: trabajador null = nuevo. */
  protected readonly ventana = signal<{ trabajador: Trabajador | null; reingreso?: boolean } | null>(null);
  protected readonly minimo = MINIMO;
  protected readonly soloEstablecimiento = computed(() => this.auth.sesion()?.soloEstablecimiento);
  /** Al volver desde el detalle se recupera la última búsqueda (?q=...). */
  protected readonly texto = signal(inject(ActivatedRoute).snapshot.queryParamMap.get('q') ?? '');
  protected readonly buscado = signal<string | null>(null);
  protected readonly resultados = signal<Trabajador[]>([]);
  protected readonly cargando = signal(false);
  protected readonly error = signal<ErrorApi | null>(null);

  /** Número de la consulta más reciente, para descartar respuestas que llegan tarde. */
  private consulta = 0;

  constructor() {
    // Busca a medida que el usuario escribe, con una pequeña espera entre teclas.
    effect((onCleanup) => {
      const q = this.texto().trim();
      const n = ++this.consulta;
      if (q.length < MINIMO) {
        this.limpiar();
        return;
      }
      const t = setTimeout(() => void this.buscar(q, n), ESPERA_MS);
      onCleanup(() => clearTimeout(t));
    });
  }

  protected escribir(ev: Event): void {
    this.texto.set((ev.target as HTMLInputElement).value);
  }

  protected borrar(campo: HTMLInputElement): void {
    this.texto.set('');
    campo.focus();
  }

  /** Abre el formulario sin entrar al detalle (la fila completa es un enlace). */
  protected editar(ev: Event, t: Trabajador, reingreso = false): void {
    ev.stopPropagation();
    this.ventana.set({ trabajador: t, reingreso });
  }

  /** Editado: se actualiza su fila. Nuevo: se busca por su documento para que aparezca en la lista. */
  protected alGuardar(t: Trabajador): void {
    if (this.ventana()?.trabajador) this.resultados.update((rs) => rs.map((r) => (r.id === t.id ? t : r)));
    else this.texto.set(t.dni);
    this.ventana.set(null);
  }

  private limpiar(): void {
    this.resultados.set([]);
    this.buscado.set(null);
    this.error.set(null);
    this.cargando.set(false);
    void this.router.navigate([], { queryParams: {}, replaceUrl: true });
  }

  private async buscar(q: string, n: number): Promise<void> {
    this.cargando.set(true);
    try {
      const encontrados = await this.api.buscarTrabajadores(q);
      if (n !== this.consulta) return; // el usuario siguió escribiendo
      this.error.set(null);
      this.resultados.set(encontrados);
      this.buscado.set(q);
      void this.router.navigate([], { queryParams: { q }, replaceUrl: true });
    } catch (e) {
      if (n === this.consulta) this.error.set(aErrorApi(e));
    } finally {
      if (n === this.consulta) this.cargando.set(false);
    }
  }
}
