import { useState, type FormEvent } from 'react';
import { CheckCheck, Inbox, RefreshCw, Send, TriangleAlert } from 'lucide-react';
import { post } from './api';
import { Empty, ErrorBox, Field, Loading } from './components';
import { useData } from './hooks';
import type { InboundTracking, InboundSummary, Page, RecoveryStatus, ShipmentStatus } from './types';
import { inboundLabels, statusLabels } from './types';
import { date, message } from './utils';

const localNow = () => { const now = new Date(); return new Date(now.getTime() - now.getTimezoneOffset() * 60000).toISOString().slice(0, 23); };
export function TrackingScreen({ revision, writable, changed }: { revision: number; writable: boolean; changed: () => void }) {
 const [query, setQuery] = useState(''), [state, setState] = useState(''), [page, setPage] = useState(0);
 const [source, setSource] = useState('DEMO-CARRIER'), [eventId, setEventId] = useState(() => crypto.randomUUID() as string);
 const [tracking, setTracking] = useState(''), [status, setStatus] = useState<ShipmentStatus>('PICKED_UP');
 const [location, setLocation] = useState(''), [note, setNote] = useState(''), [occurredAt, setOccurredAt] = useState(localNow);
 const [busy, setBusy] = useState(false), [error, setError] = useState(''), [receipt, setReceipt] = useState<InboundTracking | null>(null);
 const params = new URLSearchParams({ q: query, page: String(page), size: '20', ...(state ? { state } : {}) });
 const rows = useData<Page<InboundTracking>>('/integrations/tracking/events?' + params.toString(), revision);
 const recovery = useData<RecoveryStatus>('/integrations/tracking/recovery', revision);
 const summary = useData<InboundSummary>('/integrations/tracking/summary', revision);
 async function receive(e: FormEvent) {
  e.preventDefault(); setBusy(true); setError(''); setReceipt(null);
  try {
   const result = await post<InboundTracking>('/integrations/tracking/events', { source, eventId, tracking, status, location, note, occurredAt: new Date(occurredAt).toISOString() });
   setReceipt(result); changed();
  } catch (e) { setError(message(e)); } finally { setBusy(false); }
 }
 async function retry(id: string) {
  setBusy(true); setError(''); setReceipt(null);
  try { const result = await post<InboundTracking>('/integrations/tracking/events/' + id + '/retry', {}); setReceipt(result); changed(); }
  catch (e) { setError(message(e)); } finally { setBusy(false); }
 }
 return <>
  <div className="page-actions"><div><h2>Central de rastreamento</h2><p>Eventos recebidos, histórico preservado e rejeições para revisão.</p></div><Inbox size={25}/></div>
  <div className="stats-grid tracking-stats">{[
   { label: 'Recebidos', count: summary.data?.total, icon: Inbox }, { label: 'Aplicados', count: summary.data?.applied, icon: CheckCheck },
   { label: 'Rejeitados', count: summary.data?.rejected, icon: TriangleAlert }, { label: 'Pendentes', count: summary.data?.pending, icon: RefreshCw },
  ].map(({ label, count, icon: Icon }) => <section className="stat panel" key={label}><div><span>{label}</span><Icon size={18}/></div><strong>{count ?? '—'}</strong><p>Total da central, sem filtros</p></section>)}</div>
  <section className="panel tracking-recovery" aria-label="Recuperação de pendentes">
   <strong>{recovery.data ? (recovery.data.enabled ? 'Recuperação automática ativa' : 'Recuperação automática desativada') : 'Consultando recuperação automática…'}</strong>
   {recovery.data && <p>{recovery.data.enabled ? `Até ${recovery.data.batchSize} pendentes por passagem · intervalo de ${Math.ceil(recovery.data.delayMs / 1000)} s · idade mínima de ${recovery.data.minAgeSeconds} s.` : 'Operadores podem reprocessar pendentes pela central.'} Eventos rejeitados continuam em revisão manual.</p>}
  </section>
  <ErrorBox error={error || rows.error || summary.error || recovery.error}/>
  {receipt && <div className={'tracking-receipt ' + receipt.state.toLowerCase()} role="status"><strong>{inboundLabels[receipt.state]}{receipt.duplicate ? ' · evento já recebido' : ''}</strong><p>{receipt.reason || (receipt.state === 'APPLIED' ? 'Movimentação confirmada no histórico da carga.' : 'Evento salvo. Reprocesse para concluir a atualização.')}</p><small>{receipt.source} · {receipt.eventId} · {receipt.attempts} tentativa(s)</small></div>}
  {writable && <details className="panel tracking-entry" open><summary>Receber um evento</summary><p className="muted">Envio manual para testar o fluxo de integração. Nenhuma transportadora é consultada automaticamente.</p>
   <form onSubmit={receive}>
    <div className="form-grid three">
     <Field label="Origem do evento *"><input required maxLength={64} pattern="[A-Za-z0-9][A-Za-z0-9._\-]{0,63}" value={source} onChange={e => setSource(e.target.value)}/></Field>
     <Field label="Identificador do evento *"><input required maxLength={120} value={eventId} onChange={e => setEventId(e.target.value)}/></Field>
     <Field label="Rastreio da carga *"><input required maxLength={40} placeholder="OLG-2026-…" value={tracking} onChange={e => setTracking(e.target.value)}/></Field>
     <Field label="Status recebido *"><select value={status} onChange={e => setStatus(e.target.value as ShipmentStatus)}>{Object.entries(statusLabels).map(([key, label]) => <option key={key} value={key}>{label}</option>)}</select></Field>
     <Field label="Local do evento *"><input required maxLength={160} value={location} onChange={e => setLocation(e.target.value)}/></Field>
     <Field label="Horário do evento *"><input required type="datetime-local" step="0.001" value={occurredAt} onChange={e => setOccurredAt(e.target.value)}/></Field>
     <Field label="Descrição do evento *" wide><textarea required maxLength={1000} rows={2} value={note} onChange={e => setNote(e.target.value)}/></Field>
    </div>
    <p className="footnote">A mesma origem e o mesmo identificador representam um único evento. Para uma nova movimentação, use outro identificador.</p>
    <div className="inline"><button className="button primary" disabled={busy}><Send size={16}/>{busy ? 'Processando…' : 'Receber evento'}</button><button type="button" className="button" disabled={busy} onClick={() => { setEventId(crypto.randomUUID()); setOccurredAt(localNow()); setReceipt(null); setError(''); }}>Novo identificador</button></div>
   </form>
  </details>}
  <section className="panel"><div className="toolbar"><input aria-label="Pesquisar eventos" placeholder="Rastreio, origem ou identificador" maxLength={120} value={query} onChange={e => { setQuery(e.target.value); setPage(0); }}/><select aria-label="Filtrar eventos" value={state} onChange={e => { setState(e.target.value); setPage(0); }}><option value="">Todas as situações</option>{Object.entries(inboundLabels).map(([key, label]) => <option key={key} value={key}>{label}</option>)}</select></div>
   {rows.loading ? <Loading/> : !rows.data?.content.length ? <Empty>Nenhum evento recebido com estes filtros.</Empty> : <div className="table-scroll"><table className="tracking-table"><thead><tr><th>Origem / identificador</th><th>Carga / etapa</th><th>Situação</th><th>Horário do evento</th><th>Revisão</th>{writable && <th>Ação</th>}</tr></thead><tbody>{rows.data.content.map(row => <tr key={row.id}><td><strong>{row.source}</strong><small>{row.eventId}</small></td><td><strong>{row.tracking}</strong><small>{statusLabels[row.status]} · {row.location}</small></td><td><span className={'badge ' + (row.state === 'APPLIED' ? 'status-delivered' : row.state === 'REJECTED' ? 'status-cancelled' : 'status-planned')}>{inboundLabels[row.state]}</span><small>{row.attempts} tentativa(s)</small></td><td>{date(row.occurredAt)}<small>Recebido: {date(row.receivedAt)}</small></td><td>{row.reason || (row.state === 'APPLIED' ? 'Histórico atualizado' : 'Aguardando processamento')}</td>{writable && <td>{row.state !== 'APPLIED' && <button className="button" disabled={busy} onClick={() => void retry(row.id)}><RefreshCw size={14}/>Reprocessar</button>}</td>}</tr>)}</tbody></table></div>}
   {rows.data && <div className="pagination"><span>{rows.data.totalElements} evento(s) · página {rows.data.page + 1} de {Math.max(1, rows.data.totalPages)}</span><div className="inline"><button className="button" disabled={page === 0 || rows.loading} onClick={() => setPage(p => p - 1)}>Anterior</button><button className="button" disabled={page + 1 >= rows.data.totalPages || rows.loading} onClick={() => setPage(p => p + 1)}>Próxima</button></div></div>}
  </section>
 </>;
}
