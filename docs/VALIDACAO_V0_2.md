# Validação da v0.2.0 · 31/12/2026

| Verificação | Resultado local |
| --- | --- |
| Java / H2 | 37 testes aprovados: 16 de logística, 17 de recebimento integrado, 3 de Ollama simulado e 1 de seed |
| PostgreSQL 17 | 33 testes de integração aprovados: os mesmos 16 de logística e 17 da central |
| Vitest | 3 testes aprovados; nenhuma suíte Playwright descoberta pelo Vitest |
| TypeScript / Vite | Build aprovado |
| Chromium / Playwright | 6 cenários ponta a ponta aprovados, incluindo rastreamento, reenvio, reprocessamento e consulta em tela de 390 px |
| Atualização v0.1 → v0.2 | Migração Flyway V2 preservou os identificadores das 12 cargas da base de demonstração em H2 em arquivo |
| Persistência | Evento aplicado sobreviveu à reinicialização; reenvio após reiniciar retornou o mesmo recebimento sem movimentação adicional |
| Scripts Linux | `sh -n scripts/build.sh` e `sh -n iniciar.sh` aprovados |
| Pacote Java | JAR executável gerado por Maven com interface embutida |

Os 33 testes PostgreSQL repetem contratos também verificados com H2; não representam 33 funcionalidades adicionais.

## Contratos novos exercitados

Recebimento aplicado com origem/auditoria, reenvio idêntico, conteúdo conflitante para a mesma chave, chaves independentes por origem, rastreio inexistente, rejeição sem tentativa automática, etapa faltante e reprocessamento, reprocessamento idempotente de aplicado, ordenação por instante, relógio futuro, carga finalizada, instante da entrega, validação de campos, RBAC, filtros/paginação, resumo por situação, quatro entregas simultâneas da mesma chave, identificador inexistente, precisão temporal e recuperação de pendente.

Os testes de navegador acrescentam envio pela tela, rejeição, chegada da etapa anterior, reprocessamento, reconhecimento de reenvio sem duplicação, consulta sem botões de escrita e ausência de transbordamento horizontal da central no celular. Captura da central: [orquestralog-tracking.png](orquestralog-tracking.png).

## Reprodução

```powershell
cd frontend
npm ci
npm test
npm run build
cd ../backend
.\mvnw.cmd verify
```

Para PostgreSQL exclusivo de testes, use as propriedades `test.db.url`, `test.db.user` e `test.db.password`, selecionando `-Dtest=LogisticsIntegrationTest,TrackingInboxIntegrationTest`. As suítes limpam os dados de suas tabelas antes de cada cenário. Para navegador, execute a demonstração descartável na porta 18090 e use `npm run test:e2e` em `frontend`.

## Condições e limites

Linux, Node.js 24 e Java 21. O runtime local não contém `ct.sym`: o build local usou `-Dmaven.compiler.release= -Dmaven.compiler.source=21 -Dmaven.compiler.target=21`. O POM mantém `release=21` padrão para JDK completo na CI e no computador do desenvolvedor.

PostgreSQL foi executado como processo temporário isolado; Docker e PowerShell nativo não foram executados. A integração com transportadora é um contrato genérico de entrada, sem validação com fornecedor real, GPS ou autenticação de serviço. Não houve teste de carga, multiempresa ou modelo Ollama real nesta evolução. Não há alegação de cobertura de 100%.

A primeira CI da v0.1 falhou porque o Vitest descobria `e2e/operations.spec.ts`. A configuração nova limita Vitest a testes de `src`; Playwright continua responsável por `e2e`. O resultado remoto da nova execução deve ser consultado na aba Actions.
