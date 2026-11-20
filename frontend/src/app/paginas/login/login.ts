import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { aErrorApi } from '../../core/api';
import { AuthService } from '../../core/auth';
import { ErrorApi } from '../../core/modelos';
import { Icono } from '../../compartido/iconos';
import { Logo } from '../../compartido/logo';
import { Pie } from '../../compartido/pie';

@Component({
  selector: 'app-login',
  imports: [FormsModule, Logo, Pie, Icono],
  templateUrl: './login.html',
  styleUrl: './login.scss',
})
export class Login {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  protected username = '';
  protected password = '';
  protected readonly cargando = signal(false);
  protected readonly error = signal<ErrorApi | null>(null);

  protected async ingresar(): Promise<void> {
    if (!this.username.trim() || !this.password) {
      this.error.set({ titulo: 'Datos incompletos', mensaje: 'Ingrese su usuario y contraseña.' });
      return;
    }
    this.cargando.set(true);
    this.error.set(null);
    try {
      await this.auth.login(this.username, this.password);
      await this.router.navigate(['/busqueda']);
    } catch (e) {
      this.error.set(aErrorApi(e));
    } finally {
      this.cargando.set(false);
    }
  }
}
