import { Component, inject, OnInit, signal } from "@angular/core";
import { HttpClient } from "@angular/common/http";
import { DatePipe } from "@angular/common";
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
  imports: [DatePipe],
  templateUrl: "./usuarios.component.html",
})
export class UsuariosComponent implements OnInit {
  private readonly http = inject(HttpClient);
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
