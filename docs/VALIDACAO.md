# Validação da entrega · 31/12/2026

| Verificação | Resultado |
| --- | --- |
| Backend com H2 | 20 testes aprovados: 16 cenários HTTP/domínio, 3 cenários Ollama simulado e 1 inicialização/idempotência do seed |
| PostgreSQL 17.12 real | Os mesmos 16 cenários de integração aprovados em uma instância temporária |
| Interface / utilitários | 3 testes aprovados |
| TypeScript + Vite | Compilação aprovada |
| Navegador Chromium | 4 testes ponta a ponta aprovados |
| Persistência H2 em arquivo | Reinicialização confirmou a mesma carga, duas movimentações e ocorrência resolvida |
| Scripts shell | Verificação de sintaxe aprovada |
| Aplicativo Java | JAR executável com interface embutida; bytecode Java 21, major 65 |

## Cenários de navegador executados

1. Login real, painel, três temas, pesquisa de carga e leitura do histórico, sem erro JavaScript capturado.
2. Cadastro de carga, movimentação para coletada, abertura de ocorrência e resolução com justificativa.
3. Assistente por regras, consulta de ocorrências e exibição de consultas/fontes.
4. Perfil consulta, restrição dos botões de escrita e layout de celular 390 × 844 sem transbordamento horizontal da página.

Capturas reais da demonstração estão em `orquestralog-dashboard.png` e `orquestralog-mobile.png`, nesta pasta. São dados fictícios do ambiente de testes.

## Condições e limites da verificação

- Java 21 e Node.js 24 em ambiente Linux. O ambiente possui runtime Java reduzido, sem `ct.sym`; a compilação local foi feita com `source=21` e `target=21`. O projeto entregue mantém o padrão `release=21` para um JDK completo.
- PostgreSQL foi iniciado diretamente como processo temporário; Docker Desktop e os scripts PowerShell não puderam ser executados neste ambiente. A configuração Compose e os scripts foram revisados, mas não há alegação de teste nativo no Windows.
- A integração Ollama foi validada com servidor HTTP simulado, incluindo chamada de ferramenta, resposta final, erro e limite de rodadas. Não houve execução com um modelo real nesta entrega.
- A suíte PostgreSQL executa os mesmos 16 cenários, não representa 16 funcionalidades adicionais. Os dados do banco de testes são descartáveis.
- Não foram realizados testes de carga, validação com transportadoras reais, auditoria independente de segurança ou implantação pública.

Os comandos de reprodução estão no README. O workflow GitHub foi incluído como configuração, sem execução remota nesta entrega.
