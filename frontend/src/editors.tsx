import { useEffect, useState, type FormEvent } from 'react';
import { api, post } from './api';
import { ErrorBox, Field, Loading, Modal, PriorityBadge, StatusBadge } from './components';
import { useData } from './hooks';
import type { Detail, Incident, Party, PartyKind, Shipment, Vehicle, Page } from './types';
import { incidentLabels, modeLabels, priorityLabels, severityLabels, statusLabels } from './types';
import { date, localDateTime, message, money, number, terminal, transitions } from './utils';

type Close = { close: () => void; saved: () => void };
export function PartyEditor({ kind, initial, close, saved }: Close & { kind: PartyKind; initial?: Party }) {
 const [error, setError] = useState(''), [busy, setBusy] = useState(false);
 async function submit(e: FormEvent<HTMLFormElement>) {
  e.preventDefault(); setBusy(true); setError(''); const f = new FormData(e.currentTarget);
  try { await post('/parties/' + kind + (initial ? '/' + initial.id : ''), { name: f.get('name'), email: f.get('email'), country: f.get('country'), active: f.get('active') === 'on', version: initial?.version ?? 0 }, initial ? 'PUT' : 'POST'); saved(); }
  catch (e) { setError(message(e)); } finally { setBusy(false); }
 }
 return <Modal title={(initial ? 'Editar ' : 'Novo ') + { CUSTOMER: 'cliente', CARRIER: 'transportador', DRIVER: 'motorista' }[kind]} close={close}>
  <form onSubmit={submit} className="modal-body"><ErrorBox error={error}/><div className="form-grid">
   <Field label="Nome *" wide><input name="name" required maxLength={120} defaultValue={initial?.name}/></Field>
   <Field label="E-mail *"><input name="email" type="email" required maxLength={180} defaultValue={initial?.email}/></Field>
   <Field label="País (ISO de 2 letras) *"><input name="country" required minLength={2} maxLength={2} pattern="[A-Za-z]{2}" defaultValue={initial?.country || 'BR'}/></Field>
   <label className="check"><input name="active" type="checkbox" defaultChecked={initial?.active ?? true}/> Cadastro ativo</label>
  </div><div className="form-actions"><button type="button" className="button" onClick={close}>Voltar</button><button disabled={busy} className="button primary">{busy ? 'Salvando…' : 'Salvar cadastro'}</button></div></form>
 </Modal>;
}
export function VehicleEditor({ initial, close, saved }: Close & { initial?: Vehicle }) {
 const { data: carriers, error: loadError, loading } = useData<Party[]>('/parties/CARRIER');
 const [error, setError] = useState(''), [busy, setBusy] = useState(false);
 async function submit(e: FormEvent<HTMLFormElement>) {
  e.preventDefault(); setBusy(true); setError(''); const f = new FormData(e.currentTarget);
  try { await post('/vehicles' + (initial ? '/' + initial.id : ''), { plate: f.get('plate'), model: f.get('model'), capacityKg: Number(f.get('capacityKg')), carrierId: f.get('carrierId'), active: f.get('active') === 'on', version: initial?.version ?? 0 }, initial ? 'PUT' : 'POST'); saved(); }
  catch (e) { setError(message(e)); } finally { setBusy(false); }
 }
 return <Modal title={initial ? 'Editar veículo' : 'Novo veículo'} close={close}><form onSubmit={submit} className="modal-body"><ErrorBox error={error || loadError}/>{loading ? <Loading/> : <div className="form-grid">
  <Field label="Identificação / placa *"><input name="plate" required maxLength={20} defaultValue={initial?.plate}/></Field>
  <Field label="Modelo *"><input name="model" required maxLength={100} defaultValue={initial?.model}/></Field>
  <Field label="Capacidade em kg *"><input name="capacityKg" type="number" min="0.01" max="999999999999.99" step="0.01" required defaultValue={initial?.capacityKg}/></Field>
  <Field label="Transportadora *"><select name="carrierId" required defaultValue={initial?.carrierId || ''}><option value="">Selecione</option>{carriers?.filter(c => c.active || c.id === initial?.carrierId).map(c => <option key={c.id} value={c.id}>{c.name}</option>)}</select></Field>
  <label className="check"><input name="active" type="checkbox" defaultChecked={initial?.active ?? true}/> Veículo ativo</label>
 </div>}<div className="form-actions"><button type="button" className="button" onClick={close}>Voltar</button><button className="button primary" disabled={busy || loading || !!loadError}>{busy ? 'Salvando…' : 'Salvar veículo'}</button></div></form></Modal>;
}
export function ShipmentEditor({ initial, close, saved }: { initial?: Shipment; close: () => void; saved: (s: Shipment) => void }) {
 const [catalogs, setCatalogs] = useState<{ customers: Party[]; carriers: Party[]; drivers: Party[]; vehicles: Vehicle[] } | null>(null);
 const [error, setError] = useState(''), [busy, setBusy] = useState(false);
 const [mode, setMode] = useState(initial?.transportMode || 'ROAD'), [carrier, setCarrier] = useState(initial?.carrierId || '');
 useEffect(() => { let active = true; Promise.all([api<Party[]>('/parties/CUSTOMER'), api<Party[]>('/parties/CARRIER'), api<Party[]>('/parties/DRIVER'), api<Vehicle[]>('/vehicles')])
  .then(([customers, carriers, drivers, vehicles]) => { if (active) setCatalogs({ customers, carriers, drivers, vehicles }); }).catch(e => { if (active) setError(message(e)); }); return () => { active = false; }; }, []);
 async function submit(e: FormEvent<HTMLFormElement>) {
  e.preventDefault(); setBusy(true); setError(''); const f = new FormData(e.currentTarget);
  const d = { ...Object.fromEntries(f), transportMode: mode, carrierId: carrier, driverId: mode === 'ROAD' ? f.get('driverId') || null : null,
   vehicleId: mode === 'ROAD' ? f.get('vehicleId') || null : null, eta: new Date(String(f.get('eta'))).toISOString(),
   weightKg: Number(f.get('weightKg')), freightAmount: Number(f.get('freightAmount')), version: initial?.version ?? 0 };
  try { saved(await post<Shipment>('/shipments' + (initial ? '/' + initial.id : ''), d, initial ? 'PUT' : 'POST')); }
  catch (e) { setError(message(e)); } finally { setBusy(false); }
 }
 function options(parties: Party[]) { return parties.filter(p => p.active).map(p => <option key={p.id} value={p.id}>{p.name}</option>); }
 return <Modal title={initial ? 'Editar ' + initial.tracking : 'Cadastrar carga'} close={close} large><form onSubmit={submit} className="modal-body"><ErrorBox error={error}/>{!catalogs ? (!error && <Loading/>) : <>
  <p className="muted">O código de rastreio é gerado automaticamente. Datas são informadas no fuso deste dispositivo.</p>
  <div className="form-grid three">
   <Field label="Descrição da carga *" wide><input name="description" maxLength={240} required defaultValue={initial?.description}/></Field>
   <Field label="Cliente *"><select name="customerId" required defaultValue={initial?.customerId || ''}><option value="">Selecione</option>{options(catalogs.customers)}</select></Field>
   <Field label="Transportadora *"><select required value={carrier} onChange={e => setCarrier(e.target.value)}><option value="">Selecione</option>{options(catalogs.carriers)}</select></Field>
   <Field label="Modal *"><select value={mode} onChange={e => setMode(e.target.value)}>{Object.entries(modeLabels).map(([k, v]) => <option key={k} value={k}>{v}</option>)}</select></Field>
   <Field label="Prioridade *"><select name="priority" defaultValue={initial?.priority || 'NORMAL'}>{Object.entries(priorityLabels).map(([k, v]) => <option key={k} value={k}>{v}</option>)}</select></Field>
   <Field label="Cidade de origem *"><input name="origin" maxLength={120} required defaultValue={initial?.origin}/></Field>
   <Field label="País de origem (ISO) *"><input name="originCountry" pattern="[A-Za-z]{2}" minLength={2} maxLength={2} required defaultValue={initial?.originCountry || 'BR'}/></Field>
   <Field label="Cidade de destino *"><input name="destination" maxLength={120} required defaultValue={initial?.destination}/></Field>
   <Field label="País de destino (ISO) *"><input name="destinationCountry" pattern="[A-Za-z]{2}" minLength={2} maxLength={2} required defaultValue={initial?.destinationCountry || 'BR'}/></Field>
   <Field label="Previsão de entrega (hora local) *"><input name="eta" type="datetime-local" required defaultValue={localDateTime(initial?.eta || new Date(Date.now() + 86400000).toISOString())}/></Field>
   <Field label="Peso em kg *"><input name="weightKg" type="number" min="0.01" max="999999999999.99" step="0.01" required defaultValue={initial?.weightKg || ''}/></Field>
   <Field label="Valor do frete *"><input name="freightAmount" type="number" min="0" max="999999999999.99" step="0.01" required defaultValue={initial?.freightAmount ?? ''}/></Field>
   <Field label="Moeda *"><select name="currency" defaultValue={initial?.currency || 'BRL'}>{['BRL', 'USD', 'EUR', 'GBP', 'JPY', 'ARS', 'CNY'].map(c => <option key={c}>{c}</option>)}</select></Field>
   {mode === 'ROAD' && <><Field label="Motorista (opcional)"><select name="driverId" defaultValue={initial?.driverId || ''}><option value="">Sem atribuição</option>{options(catalogs.drivers)}</select></Field>
    <Field label="Veículo (opcional)"><select key={carrier} name="vehicleId" defaultValue={initial?.carrierId === carrier ? initial?.vehicleId || '' : ''}><option value="">Sem atribuição</option>{catalogs.vehicles.filter(v => v.active && v.carrierId === carrier).map(v => <option key={v.id} value={v.id}>{v.plate} · {number(v.capacityKg)} kg</option>)}</select></Field></>}
  </div></>}
  <div className="form-actions"><button type="button" className="button" onClick={close}>Voltar</button><button disabled={busy || !catalogs} className="button primary">{busy ? 'Salvando…' : 'Salvar carga'}</button></div>
 </form></Modal>;
}
export function ShipmentDetail({ id, close, edit, incident, writable, revision, changed }: { id: string; close: () => void; edit: (s: Shipment) => void; incident: (s: Shipment) => void; writable: boolean; revision: number; changed: () => void }) {
 const { data, loading, error } = useData<Detail>('/shipments/' + id, revision);
 const [saveError, setSaveError] = useState(''), [busy, setBusy] = useState(false);
 async function event(e: FormEvent<HTMLFormElement>) {
  e.preventDefault(); if (!data) return; const f = new FormData(e.currentTarget);
  if (f.get('status') === 'CANCELLED' && !confirm('Confirmar o cancelamento desta carga? O histórico será preservado.')) return;
  setBusy(true); setSaveError('');
  try { await post('/shipments/' + id + '/events', { ...Object.fromEntries(f), version: data.shipment.version }); changed(); }
  catch (e) { setSaveError(message(e)); } finally { setBusy(false); }
 }
 const s = data?.shipment;
 return <Modal title={s?.tracking || 'Detalhes da carga'} close={close} large><div className="modal-body"><ErrorBox error={error || saveError}/>{loading ? <Loading/> : s && data && <>
  <div className="detail-title"><div><h3>{s.description}</h3><p>{s.customerName}</p></div><div className="inline"><StatusBadge status={s.status}/><PriorityBadge priority={s.priority}/></div></div>
  <div className="detail-route"><div><small>ORIGEM · {s.originCountry}</small><h3>{s.origin}</h3></div><span>→</span><div><small>DESTINO · {s.destinationCountry}</small><h3>{s.destination}</h3></div></div>
  <div className="detail-grid"><div><small>Previsão local</small><strong className={s.overdue ? 'danger-text' : ''}>{date(s.eta)}</strong></div><div><small>Transportadora</small><strong>{s.carrierName}</strong></div><div><small>Modal / peso</small><strong>{modeLabels[s.transportMode]} · {number(s.weightKg)} kg</strong></div><div><small>Frete contratado</small><strong>{money(s.freightAmount, s.currency)}</strong></div><div><small>Motorista / veículo</small><strong>{s.driverName || 'Sem motorista'} · {s.vehiclePlate || 'Sem veículo'}</strong></div><div><small>Entrega confirmada</small><strong>{date(s.deliveredAt)}</strong></div></div>
  {writable && <div className="inline spaced">{!terminal(s.status) && <button className="button" onClick={() => edit(s)}>Editar carga</button>}{s.status !== 'CANCELLED' && <button className="button" onClick={() => incident(s)}>Abrir ocorrência</button>}</div>}
  <div className="detail-columns"><section><h3>Histórico de movimentações</h3><div className="timeline">{data.events.map(e => <div key={e.id} className="timeline-event"><i/><div><strong>{statusLabels[e.status]} · {e.location}</strong><p>{e.note}</p><small>{date(e.occurredAt)} · {e.actor} · {e.source}{e.externalEventId ? " / " + e.externalEventId : ""}</small></div></div>)}</div></section>
   <section><h3>Ocorrências ({data.incidents.length})</h3>{!data.incidents.length && <p className="muted">Nenhuma ocorrência registrada.</p>}{data.incidents.map(i => <article className="mini-incident" key={i.id}><strong>{i.title}</strong><p>{i.description}</p><span className="badge">{incidentLabels[i.status]}</span>{i.resolution && <p>Solução: {i.resolution}</p>}</article>)}</section></div>
  {writable && !terminal(s.status) && <form key={s.version} onSubmit={event} className="event-form"><h3>Registrar movimentação</h3><div className="form-grid"><Field label="Status *"><select name="status" defaultValue={s.status}>{transitions(s.status).map(k => <option key={k} value={k}>{statusLabels[k]}</option>)}</select></Field>
   <Field label="Local confirmado *"><input name="location" required maxLength={160} placeholder="Ex.: Terminal de Guarulhos"/></Field><Field label="Descrição *" wide><textarea name="note" required maxLength={1000} rows={2}/></Field></div><button className="button primary" disabled={busy}>{busy ? 'Registrando…' : 'Registrar movimentação'}</button></form>}
 </>}</div></Modal>;
}
export function IncidentEditor({ shipment, close, saved }: Close & { shipment?: Shipment }) {
 const [query, setQuery] = useState('');
 const { data, error: loadError, loading } = useData<Page<Shipment>>('/shipments?size=100&q=' + encodeURIComponent(query));
 const [error, setError] = useState(''), [busy, setBusy] = useState(false);
 async function submit(e: FormEvent<HTMLFormElement>) {
  e.preventDefault(); setBusy(true); setError(''); const f = new FormData(e.currentTarget);
  try { await post('/incidents', { ...Object.fromEntries(f), shipmentId: shipment?.id || f.get('shipmentId') }); saved(); }
  catch (e) { setError(message(e)); } finally { setBusy(false); }
 }
 return <Modal title="Abrir ocorrência" close={close}><form onSubmit={submit} className="modal-body"><ErrorBox error={error || loadError}/><div className="form-grid">
  {shipment ? <p className="wide muted">Carga: {shipment.tracking}</p> : <><Field label="Pesquisar carga" wide><input value={query} onChange={e => setQuery(e.target.value)} placeholder="Rastreio, cliente ou cidade"/></Field>
   <Field label="Carga *" wide><select name="shipmentId" required disabled={loading}><option value="">{loading ? 'Buscando…' : 'Selecione uma carga'}</option>{data?.content.filter(s => s.status !== 'CANCELLED').map(s => <option key={s.id} value={s.id}>{s.tracking} · {s.destination}</option>)}</select><small>Até 100 resultados por busca.</small></Field></>}
  <Field label="Título *" wide><input name="title" required maxLength={160}/></Field><Field label="Gravidade *"><select name="severity" defaultValue="MEDIUM">{Object.entries(severityLabels).map(([k, v]) => <option key={k} value={k}>{v}</option>)}</select></Field>
  <Field label="Descrição *" wide><textarea name="description" required maxLength={2000} rows={4}/></Field>
 </div><div className="form-actions"><button className="button" type="button" onClick={close}>Voltar</button><button className="button primary" disabled={busy || (!shipment && loading)}>{busy ? 'Salvando…' : 'Abrir ocorrência'}</button></div></form></Modal>;
}
export function IncidentUpdate({ initial, close, saved }: Close & { initial: Incident }) {
 const [status, setStatus] = useState('IN_PROGRESS'), [error, setError] = useState(''), [busy, setBusy] = useState(false);
 async function submit(e: FormEvent<HTMLFormElement>) {
  e.preventDefault(); setBusy(true); setError(''); const f = new FormData(e.currentTarget);
  try { await post('/incidents/' + initial.id, { status, resolution: f.get('resolution') || null, version: initial.version }, 'PATCH'); saved(); }
  catch (e) { setError(message(e)); } finally { setBusy(false); }
 }
 return <Modal title="Atender ocorrência" close={close}><form onSubmit={submit} className="modal-body"><ErrorBox error={error}/><p className="eyebrow">{initial.tracking}</p><h3>{initial.title}</h3><p className="muted">{initial.description}</p><div className="form-grid">
  <Field label="Situação" wide><select value={status} onChange={e => setStatus(e.target.value)}><option value="IN_PROGRESS">Em atendimento</option><option value="RESOLVED">Resolvida</option></select></Field>
  {status === 'RESOLVED' && <Field label="Solução aplicada *" wide><textarea name="resolution" required maxLength={2000} rows={4}/></Field>}
 </div><div className="form-actions"><button type="button" className="button" onClick={close}>Voltar</button><button className="button primary" disabled={busy}>{busy ? 'Salvando…' : 'Atualizar ocorrência'}</button></div></form></Modal>;
}
