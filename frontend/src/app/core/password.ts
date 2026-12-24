/** Sin caracteres que se confunden al leerlos o dictarlos (0/O, 1/l/I). */
const GRUPOS = ['ABCDEFGHJKLMNPQRSTUVWXYZ', 'abcdefghijkmnpqrstuvwxyz', '23456789', '!#$%*+-=?@'];
const LARGO = 14;

/** Entero aleatorio uniforme en [0, n) del generador criptográfico del navegador. */
function azar(n: number): number {
  const limite = 2 ** 32 - (2 ** 32 % n); // descarta los valores que harían más probables unos resultados que otros
  const v = new Uint32Array(1);
  do crypto.getRandomValues(v);
  while (v[0] >= limite);
  return v[0] % n;
}

/** Contraseña segura con al menos una mayúscula, una minúscula, un número y un símbolo. */
export function generarPassword(): string {
  const todos = GRUPOS.join('');
  const letras = Array.from({ length: LARGO }, (_, i) => {
    const grupo = GRUPOS[i] ?? todos;
    return grupo[azar(grupo.length)];
  });
  for (let i = letras.length - 1; i > 0; i--) {
    const j = azar(i + 1);
    [letras[i], letras[j]] = [letras[j], letras[i]];
  }
  return letras.join('');
}
