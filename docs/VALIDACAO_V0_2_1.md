# Validação v0.2.1 · 31/12/2026

| Verificação local | Resultado |
| --- | --- |
| Java/H2 | 49 testes, sem falhas: 37 existentes e 12 de recuperação, agendamento e status |
| PostgreSQL 17 | Os mesmos 45 cenários de integração aprovados; não são funcionalidades adicionais |
| Vitest | 3 testes aprovados |
| TypeScript/Vite | Build aprovado |
| Chromium/Playwright | 6 testes aprovados, incluindo o indicador de recuperação desativada e o perfil consulta |

A recuperação é exercitada com agendamento real habilitado, seleção por idade, limite de lote, conflito concorrente, estado mudado depois da seleção, aplicação de um evento válido sem duplicação, preservação de rejeitados/aplicados e endpoint autenticado sem credenciais na resposta.

O workflow inclui uma verificação nativa em Windows para sintaxe PowerShell, instalação sobre v0.2.0 com configuração local, reaplicação, preservação de `.env`/dados, recusa de arquivo modificado, argumentos dos modos Local/PostgreSQL e diagnóstico de porta ocupada. Consulte o resultado efetivo dessa execução em Actions. O teste do inicializador captura os argumentos em um Java simulado; não representa execução integral da aplicação ou do Docker no Windows.

Os testes Java locais usaram Linux, Java 21 sem `ct.sym`, com `-Dmaven.compiler.release= -Dmaven.compiler.source=21 -Dmaven.compiler.target=21`. A CI usa JDK completo. PostgreSQL local foi iniciado como processo temporário. Sem teste de carga, transportadora real, modelo Ollama real ou Docker local. Não há alegação de cobertura de 100%.
