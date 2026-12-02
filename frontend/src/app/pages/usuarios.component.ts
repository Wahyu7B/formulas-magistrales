import { Component, inject, OnInit, signal } from "@angular/core";
import { HttpClient } from "@angular/common/http";
import { DatePipe } from "@angular/common";
import { FormBuilder, ReactiveFormsModule, Validators } from "@angular/forms";
import { finalize } from "rxjs";
import { API, mensajeError } from "../core/api.service";

interface Cuenta {
  id: number;
  usuario: string;
  rol: "ADMIN" | RolOperativo;
}

type RolOperativo = "QUIMICO" | "ATENCION" | "USUARIO";

interface Cambio {
  id: number;
  cuenta: string;
  realizadoPor: string;
  anterior: string;
  nuevo: string;
  fecha: string;
}

@Component({
  selector: "app-usuarios",
  imports: [DatePipe, ReactiveFormsModule],
  templateUrl: "./usuarios.component.html",
  styleUrl: "./usuarios.component.scss",
})
export class UsuariosComponent implements OnInit {
  private readonly http = inject(HttpClient);
  private readonly fb = inject(FormBuilder);
  readonly roles = [
    { valor: "USUARIO", etiqueta: "Usuario" },
    { valor: "QUIMICO", etiqueta: "Químico" },
    { valor: "ATENCION", etiqueta: "Atención" },
  ] as const;
  readonly nuevaCuenta = this.fb.nonNullable.group({
    username: ["", [Validators.required, Validators.pattern(/^[a-zA-Z0-9_]{4,40}$/)]],
    password: ["", [Validators.required, Validators.minLength(8), Validators.maxLength(72), Validators.pattern(/\S/)]],
    rol: this.fb.nonNullable.control<RolOperativo>("USUARIO"),
  });
  readonly cuentas = signal<Cuenta[]>([]);
  readonly historial = signal<Cambio[]>([]);
  readonly errorHistorial = signal("");
  readonly ocupado = signal(false);
  readonly error = signal("");
  readonly aviso = signal("");

  ngOnInit(): void {
    this.cargarHistorial();
    this.ocupado.set(true);
    this.http.get<Cuenta[]>(API + "/usuarios")
      .pipe(finalize(() => this.ocupado.set(false)))
      .subscribe({
        next: cuentas => this.cuentas.set(cuentas),
        error: e => this.error.set(mensajeError(e)),
      });
  }

  cargarHistorial(): void {
    this.errorHistorial.set("");
    this.http.get<Cambio[]>(API + "/usuarios/historial").subscribe({
      next: cambios => this.historial.set(cambios),
      error: e => this.errorHistorial.set(mensajeError(e)),
    });
  }

  crear(): void {
    this.nuevaCuenta.markAllAsTouched();
    if (this.ocupado() || this.nuevaCuenta.invalid) return;
    const datos = this.nuevaCuenta.getRawValue();
    this.error.set("");
    this.aviso.set("");
    if (new TextEncoder().encode(datos.password).length > 72) {
      this.error.set("La contraseña admite hasta 72 bytes.");
      return;
    }
    this.ocupado.set(true);
    this.http.post<Cuenta>(API + "/usuarios", datos)
      .pipe(finalize(() => this.ocupado.set(false)))
      .subscribe({
        next: cuenta => {
          this.cuentas.update(cuentas => [...cuentas, cuenta].sort((a, b) => a.usuario.localeCompare(b.usuario)));
          this.nuevaCuenta.reset();
          this.aviso.set("Cuenta creada para " + cuenta.usuario + ".");
        },
        error: e => this.error.set(mensajeError(e)),
      });
  }

  eliminar(cuenta: Cuenta): void {
    if (this.ocupado() || cuenta.rol === "ADMIN" || !confirm("¿Dar de baja la cuenta " + cuenta.usuario + "?")) return;
    this.error.set("");
    this.aviso.set("");
    this.ocupado.set(true);
    this.http.delete<void>(API + "/usuarios/" + cuenta.id)
      .pipe(finalize(() => this.ocupado.set(false)))
      .subscribe({
        next: () => {
          this.cuentas.update(cuentas => cuentas.filter(item => item.id !== cuenta.id));
          this.aviso.set("Cuenta dada de baja: " + cuenta.usuario + ".");
        },
        error: e => this.error.set(mensajeError(e)),
      });
  }

  guardar(cuenta: Cuenta, rol: string): void {
    if (this.ocupado() || cuenta.rol === "ADMIN" || rol === cuenta.rol) return;
    this.error.set("");
    this.aviso.set("");
    this.ocupado.set(true);
    this.http.patch<Cuenta>(API + "/usuarios/" + cuenta.id + "/rol", { rol })
      .pipe(finalize(() => this.ocupado.set(false)))
      .subscribe({
        next: actualizada => {
          this.cuentas.update(cuentas => cuentas.map(c => c.id === actualizada.id ? actualizada : c));
          this.aviso.set("Rol actualizado para " + actualizada.usuario + ".");
          this.cargarHistorial();
        },
        error: e => this.error.set(mensajeError(e)),
      });
  }
}
