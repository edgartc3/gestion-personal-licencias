/** Utilidades de fechas sin zona horaria (las fechas viajan como 'yyyy-MM-dd'). */

export const MESES = ['enero', 'febrero', 'marzo', 'abril', 'mayo', 'junio', 'julio', 'agosto',
  'septiembre', 'octubre', 'noviembre', 'diciembre'];

export function iso(d: Date): string {
  const m = String(d.getMonth() + 1).padStart(2, '0');
  const dd = String(d.getDate()).padStart(2, '0');
  return `${d.getFullYear()}-${m}-${dd}`;
}

export function desdeIso(s: string): Date {
  const [y, m, d] = s.split('-').map(Number);
  return new Date(y, m - 1, d);
}

/** 'yyyy-MM-dd' → 'dd/MM/yyyy' */
export function dmy(s: string | null | undefined): string {
  if (!s) return '';
  const [y, m, d] = s.split('-');
  return `${d}/${m}/${y}`;
}

/** Días calendario entre dos fechas ISO, contando ambos extremos (0 si no son válidas). */
export function diasEntre(desde: string, hasta: string): number {
  if (!desde || !hasta) return 0;
  const n = Math.round((desdeIso(hasta).getTime() - desdeIso(desde).getTime()) / 86_400_000) + 1;
  return n > 0 ? n : 0;
}

/** Si la fecha ISO cae en sábado o domingo. */
export function esFinDeSemana(s: string): boolean {
  const d = desdeIso(s).getDay();
  return d === 0 || d === 6;
}

/** Días de lunes a viernes entre dos fechas ISO, contando ambos extremos (0 si no son válidas). */
export function diasHabilesEntre(desde: string, hasta: string): number {
  if (!desde || !hasta) return 0;
  const fin = desdeIso(hasta);
  let n = 0;
  for (const d = desdeIso(desde); d <= fin; d.setDate(d.getDate() + 1)) {
    if (d.getDay() !== 0 && d.getDay() !== 6) n++;
  }
  return n;
}

export function nombreMes(mes0: number): string {
  const m = MESES[mes0];
  return m.charAt(0).toUpperCase() + m.slice(1);
}

export function plural(n: number, uno: string, varios: string): string {
  return `${n} ${n === 1 ? uno : varios}`;
}
