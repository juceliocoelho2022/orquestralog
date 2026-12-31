import type { ShipmentStatus } from './types';
export function date(value: string | null, short = false) {
 if (!value) return '—';
 return new Intl.DateTimeFormat('pt-BR', short ? { day: '2-digit', month: 'short', hour: '2-digit', minute: '2-digit' } : { dateStyle: 'short', timeStyle: 'short' }).format(new Date(value));
}
export function money(value: number, currency: string) { return new Intl.NumberFormat('pt-BR', { style: 'currency', currency }).format(value); }
export function number(value: number) { return new Intl.NumberFormat('pt-BR', { maximumFractionDigits: 2 }).format(value); }
export function localDateTime(value: string) {
 const d = new Date(value); return new Date(d.getTime() - d.getTimezoneOffset() * 60000).toISOString().slice(0, 16);
}
export function transitions(status: ShipmentStatus): ShipmentStatus[] {
 const next: Record<ShipmentStatus, ShipmentStatus[]> = {
  PLANNED: ['PLANNED', 'PICKED_UP', 'CANCELLED'], PICKED_UP: ['PICKED_UP', 'IN_TRANSIT', 'CANCELLED'],
  IN_TRANSIT: ['IN_TRANSIT', 'CUSTOMS', 'OUT_FOR_DELIVERY', 'CANCELLED'], CUSTOMS: ['CUSTOMS', 'IN_TRANSIT', 'OUT_FOR_DELIVERY', 'CANCELLED'],
  OUT_FOR_DELIVERY: ['OUT_FOR_DELIVERY', 'DELIVERED', 'CANCELLED'], DELIVERED: [], CANCELLED: []
 }; return next[status];
}
export function terminal(status: ShipmentStatus) { return status === 'DELIVERED' || status === 'CANCELLED'; }
export function message(error: unknown) { return error instanceof Error ? error.message : 'Não foi possível concluir a operação.'; }
