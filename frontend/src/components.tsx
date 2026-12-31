import { Children, cloneElement, isValidElement, useEffect, useId, useRef, type ReactElement, type ReactNode } from 'react';
import { ArrowRight, Package, Plane, Ship, TrainFront, Truck, X } from 'lucide-react';
import type { Shipment, ShipmentStatus } from './types';
import { modeLabels, priorityLabels, statusLabels } from './types';
import { date } from './utils';
export function Logo({ compact = false }: { compact?: boolean }) { return <div className="logo"><span className="logo-mark"><Package size={25}/></span>{!compact && <span>Orquestra<span className="accent">Log</span><small>GLOBAL LOGISTICS WORKSPACE</small></span>}</div>; }
export function ModeIcon({ mode, size = 17 }: { mode: string; size?: number }) { const Icon = { ROAD: Truck, AIR: Plane, SEA: Ship, RAIL: TrainFront }[mode] || Package; return <Icon size={size}/>; }
export function StatusBadge({ status }: { status: ShipmentStatus }) { return <span className={'badge status-' + status.toLowerCase()}><i/>{statusLabels[status]}</span>; }
export function PriorityBadge({ priority }: { priority: string }) { return <span className={'priority priority-' + priority.toLowerCase()}>{priorityLabels[priority] || priority}</span>; }
export function Empty({ children }: { children: ReactNode }) { return <div className="empty"><Package size={30}/><p>{children}</p></div>; }
export function Loading() { return <div className="loading"><span className="spinner"/> Carregando operação…</div>; }
export function ErrorBox({ error }: { error: string }) { return error ? <div className="error" role="alert">{error}</div> : null; }
export function Field({ label, children, wide = false }: { label: string; children: ReactNode; wide?: boolean }) {
 const id = useId();
 return <div className={'field' + (wide ? ' wide' : '')}><label htmlFor={id}>{label}</label>{Children.map(children, child =>
  isValidElement(child) && typeof child.type === 'string' && ['input', 'select', 'textarea'].includes(child.type)
   ? cloneElement(child as ReactElement<{ id?: string }>, { id }) : child)}</div>;
}
export function Modal({ title, children, close, large = false }: { title: string; children: ReactNode; close: () => void; large?: boolean }) {
 const ref = useRef<HTMLDialogElement>(null);
 useEffect(() => { ref.current?.showModal(); return () => ref.current?.close(); }, []);
 return <dialog ref={ref} className={'modal' + (large ? ' modal-large' : '')} onCancel={e => { e.preventDefault(); close(); }}>
  <div className="modal-header"><h2>{title}</h2><button className="icon-button" onClick={close} aria-label="Fechar janela"><X size={20}/></button></div>{children}
 </dialog>;
}
export function ShipmentTable({ rows, open }: { rows: Shipment[]; open: (id: string) => void }) {
 if (!rows.length) return <Empty>Nenhuma carga encontrada com estes filtros.</Empty>;
 return <div className="table-scroll"><table><thead><tr><th>Carga / cliente</th><th>Rota</th><th>Modal</th><th>Status</th><th>Previsão local</th><th>Prioridade</th><th><span className="sr-only">Detalhes</span></th></tr></thead>
  <tbody>{rows.map(s => <tr key={s.id}><td><button className="tracking" onClick={() => open(s.id)}>{s.tracking}</button><small>{s.customerName}</small></td>
   <td><div className="route"><span>{s.origin} <b>{s.originCountry}</b></span><ArrowRight size={13}/><span>{s.destination} <b>{s.destinationCountry}</b></span></div></td>
   <td><span className="mode"><ModeIcon mode={s.transportMode}/>{modeLabels[s.transportMode]}</span></td><td><StatusBadge status={s.status}/></td>
   <td className={s.overdue ? 'danger-text' : ''}>{date(s.eta, true)}{s.overdue && <small>Prazo vencido</small>}</td>
   <td><PriorityBadge priority={s.priority}/></td><td><button className="icon-button" onClick={() => open(s.id)} aria-label={'Ver carga ' + s.tracking}><ArrowRight size={17}/></button></td></tr>)}</tbody></table></div>;
}
