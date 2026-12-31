let credentials = '';
export function setCredentials(username: string, password: string) {
 const bytes = new TextEncoder().encode(`${username}:${password}`);
 credentials = 'Basic ' + btoa(Array.from(bytes, b => String.fromCharCode(b)).join(''));
}
export function clearCredentials() { credentials = ''; }
export async function api<T>(path: string, options: RequestInit = {}): Promise<T> {
 const response = await fetch('/api' + path, { ...options, credentials: 'omit', cache: 'no-store',
  headers: { 'Content-Type': 'application/json', Authorization: credentials, ...options.headers },
  signal: options.signal ?? AbortSignal.timeout(60000) });
 if (!response.ok) {
  const body = await response.json().catch(() => ({}));
  throw new Error(body.detail || (response.status === 403 ? 'Seu perfil não permite esta ação.' : `Falha na solicitação (${response.status}).`));
 }
 return response.json() as Promise<T>;
}
export function post<T>(path: string, body: unknown, method = 'POST') { return api<T>(path, { method, body: JSON.stringify(body) }); }
export async function downloadCSV(params: string) {
 const response = await fetch('/api/shipments/export.csv?' + params, { headers: { Authorization: credentials }, credentials: 'omit', cache: 'no-store' });
 if (!response.ok) throw new Error('Não foi possível exportar as cargas.');
 const url = URL.createObjectURL(await response.blob());
 const a = document.createElement('a'); a.href = url; a.download = 'orquestralog-cargas.csv'; a.click();
 setTimeout(() => URL.revokeObjectURL(url), 1000);
}
