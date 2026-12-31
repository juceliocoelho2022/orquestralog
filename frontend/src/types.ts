export type PartyKind = 'CUSTOMER' | 'CARRIER' | 'DRIVER';
export type Role = 'ADMIN' | 'OPERATOR' | 'VIEWER';
export type ShipmentStatus = 'PLANNED' | 'PICKED_UP' | 'IN_TRANSIT' | 'CUSTOMS' | 'OUT_FOR_DELIVERY' | 'DELIVERED' | 'CANCELLED';
export type IncidentStatus = 'OPEN' | 'IN_PROGRESS' | 'RESOLVED';
export interface User { username: string; role: Role; demo: boolean; version: string }
export interface Party { id: string; version: number; kind: PartyKind; name: string; email: string; country: string; active: boolean }
export interface Vehicle { id: string; version: number; plate: string; model: string; capacityKg: number; carrierId: string; carrierName: string; active: boolean }
export interface Shipment {
 id: string; version: number; tracking: string; description: string;
 customerId: string; customerName: string; carrierId: string; carrierName: string;
 driverId: string | null; driverName: string | null; vehicleId: string | null; vehiclePlate: string | null;
 origin: string; originCountry: string; destination: string; destinationCountry: string;
 transportMode: string; status: ShipmentStatus; priority: string; eta: string; deliveredAt: string | null;
 weightKg: number; freightAmount: number; currency: string; createdAt: string; overdue: boolean; openIncidents: number;
}
export interface Event { id: string; status: ShipmentStatus; location: string; note: string; actor: string; occurredAt: string; source: string; externalEventId: string | null }
export interface Incident { id: string; version: number; shipmentId: string; tracking: string; title: string; description: string; severity: string; status: IncidentStatus; resolution: string | null; createdAt: string; resolvedAt: string | null }
export interface Detail { shipment: Shipment; events: Event[]; incidents: Incident[] }
export interface Page<T> { content: T[]; totalElements: number; totalPages: number; page: number; size: number }
export interface Dashboard {
 total: number; active: number; overdue: number; delivered: number; openIncidents: number; onTimeRate: number | null;
 byStatus: Record<string, number>; byMode: Record<string, number>; freightByCurrency: Record<string, number>;
 attention: Shipment[]; generatedAt: string;
}
export interface AgentAnswer { runId: string; provider: string; answer: string; warning: string | null; tools: { tool: string; description: string }[]; sources: string[]; generatedAt: string }
export interface AgentStatus { provider: string; model: string; readOnly: boolean; maxConcurrent: number; maxToolCalls: number; maxRounds: number }
export interface AuditEntry { id: string; actor: string; action: string; entityId: string; detail: string; occurredAt: string }
export const statusLabels: Record<ShipmentStatus, string> = { PLANNED: 'Planejada', PICKED_UP: 'Coletada', IN_TRANSIT: 'Em trânsito', CUSTOMS: 'Na alfândega', OUT_FOR_DELIVERY: 'Em entrega', DELIVERED: 'Entregue', CANCELLED: 'Cancelada' };
export const modeLabels: Record<string, string> = { ROAD: 'Rodoviário', AIR: 'Aéreo', SEA: 'Marítimo', RAIL: 'Ferroviário' };
export const priorityLabels: Record<string, string> = { LOW: 'Baixa', NORMAL: 'Normal', HIGH: 'Alta', CRITICAL: 'Crítica' };
export const severityLabels: Record<string, string> = { LOW: 'Baixa', MEDIUM: 'Média', HIGH: 'Alta', CRITICAL: 'Crítica' };
export const incidentLabels: Record<IncidentStatus, string> = { OPEN: 'Aberta', IN_PROGRESS: 'Em atendimento', RESOLVED: 'Resolvida' };
export const roleLabels: Record<Role, string> = { ADMIN: 'Administrador', OPERATOR: 'Operador', VIEWER: 'Consulta' };

export type InboundState = 'PENDING' | 'APPLIED' | 'REJECTED';
export interface InboundTracking {
 id: string; source: string; eventId: string; tracking: string; status: ShipmentStatus;
 location: string; note: string; occurredAt: string; receivedAt: string; processedAt: string | null;
 state: InboundState; reason: string | null; attempts: number; duplicate: boolean;
}
export interface InboundSummary { total: number; applied: number; rejected: number; pending: number }
export const inboundLabels: Record<InboundState, string> = { PENDING: 'Pendente', APPLIED: 'Aplicado', REJECTED: 'Rejeitado' };

export interface RecoveryStatus { enabled: boolean; batchSize: number; minAgeSeconds: number; delayMs: number }
