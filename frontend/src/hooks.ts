import { useEffect, useState } from 'react';
import { api } from './api';
import { message } from './utils';
export function useData<T>(path: string, revision = 0) {
 const [data, setData] = useState<T | null>(null);
 const [error, setError] = useState('');
 const [loading, setLoading] = useState(true);
 useEffect(() => {
  let active = true; setLoading(true); setError('');
  api<T>(path).then(d => { if (active) setData(d); }).catch(e => { if (active) { setData(null); setError(message(e)); } }).finally(() => { if (active) setLoading(false); });
  return () => { active = false; };
 }, [path, revision]);
 return { data, error, loading };
}
