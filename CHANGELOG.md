# Histórico de versões

## 0.2.1 — 31/12/2026

Recuperação automática opcional de PENDING, seleção paginada, idade mínima, rechecagem de estado dentro da transação e auditoria de recuperação. Endpoint autenticado e painel informam a configuração efetiva. Leitura de `.env` na configuração base, inicializador com PostgreSQL explícito, diagnóstico de porta ocupada e atualizador protegido para a mesma pasta. Testes de agendamento real e concorrência ampliados; sem migração adicional de banco.

## 0.2.0 — 31/12/2026

Central de rastreamento com contrato genérico autenticado, inbox persistente, idempotência por origem/identificador, detecção de payload conflitante, proteção de transições e ordem cronológica, reprocessamento manual e recuperação de pendentes. Migração Flyway V2 preserva V1 e identifica a origem das movimentações. Interface inclui consulta, filtros, paginação, indicadores e permissões. Testes de concorrência, integração e navegador ampliados. Vitest passa a descobrir apenas testes em `src`, corrigindo a execução indevida de suítes Playwright.

## 0.1.0 — 31/12/2026

Primeira entrega funcional do OrquestraLog. Backend Java 21/Spring Boot, frontend React/TypeScript, banco PostgreSQL com Flyway e demo local com H2. Inclui fluxo de cargas, cadastros, movimentações, ocorrências, indicadores, CSV, permissões, auditoria e assistente com regras ou Ollama opcional. Aplicativo Java compilado e scripts de inicialização incluídos.
