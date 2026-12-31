import { describe, expect, it } from 'vitest';
import { localDateTime, terminal, transitions } from './utils';
describe('Apresentação do fluxo operacional', () => {
 it('não oferece retorno de cargas finalizadas', () => { expect(transitions('DELIVERED')).toEqual([]); expect(transitions('CANCELLED')).toEqual([]); expect(terminal('DELIVERED')).toBe(true); });
 it('permite registrar posição sem trocar status', () => { expect(transitions('IN_TRANSIT')).toContain('IN_TRANSIT'); expect(transitions('PLANNED')).not.toContain('DELIVERED'); });
 it('preserva o instante ao converter a data para formulário local', () => { const original = '2026-12-31T15:30:00.000Z'; expect(new Date(localDateTime(original)).toISOString()).toBe(original); });
});
