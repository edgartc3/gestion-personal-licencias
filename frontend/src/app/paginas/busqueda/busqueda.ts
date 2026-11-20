import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { ApiService, aErrorApi } from '../../core/api';
import { ErrorApi, Trabajador } from '../../core/modelos';
import { Encabezado } from '../../compartido/encabezado';
import { Icono } from '../../compartido/iconos';
import { Pie } from '../../compartido/pie';

@Component({
  selector: 'app-busqueda',
  imports: [FormsModule, RouterLink, Encabezado, Pie, Icono],
  templateUrl: './busqueda.html',
  styleUrl: './busqueda.scss',
})
export class Busqueda {
  private readonly api = inject(ApiService);
  private readonly router = inject(Router);

  protected texto = '';
  protected readonly buscado = signal<string | null>(null);
  protected readonly resultados = signal<Trabajador[]>([]);
  protected readonly cargando = signal(false);
  protected readonly error = signal<ErrorApi | null>(null);

  constructor() {
    // Al volver desde el detalle se repite la última búsqueda (?q=...)
    const q = inject(ActivatedRoute).snapshot.queryParamMap.get('q');
    if (q) {
      this.texto = q;
      void this.buscar();
    }
  }

  protected async buscar(): Promise<void> {
    const q = this.texto.trim();
    this.error.set(null);
    if (q.length < 2) {
      this.error.set({ titulo: 'Búsqueda muy corta', mensaje: 'Ingrese al menos 2 caracteres del DNI o de los apellidos y nombres.' });
      return;
    }
    this.cargando.set(true);
    try {
      this.resultados.set(await this.api.buscarTrabajadores(q));
      this.buscado.set(q);
      void this.router.navigate([], { queryParams: { q }, replaceUrl: true });
    } catch (e) {
      this.error.set(aErrorApi(e));
    } finally {
      this.cargando.set(false);
    }
  }
}
