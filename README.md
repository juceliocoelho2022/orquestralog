![OrquestraLog — Orquestração inteligente. Logs sob controle.](docs/branding/orquestralog-logo.png)

# OrquestraLog · v0.2.1

**Inteligência que conecta cargas, pessoas e destinos.**

Sistema de gestão logística com backend Java 21/Spring Boot, interface React/TypeScript, PostgreSQL e assistente operacional. Desenvolvido como primeira base evolutiva para Jucelio Coelho. Este repositório contém código-fonte, dados fictícios de demonstração, scripts Windows/Linux e configuração Docker. O JAR é gerado pelo build e não é versionado.

## Comece pelo código-fonte

Com Git, JDK 21 e Node.js 22.12+ instalados:

```powershell
git clone https://github.com/juceliocoelho2022/orquestralog.git
cd orquestralog
.\scripts\Build-OrquestraLog.ps1
.\Iniciar-OrquestraLog.ps1
```

No Linux/macOS: `sh scripts/build.sh` e depois `sh iniciar.sh`. O primeiro build precisa de internet para obter as dependências.

## Iniciar após compilar ou extrair a distribuição

Pré-requisito: Java 21. Extraia o ZIP para `C:\Projetos` e execute no PowerShell:

```powershell
cd C:\Projetos\OrquestraLog
.\Iniciar-OrquestraLog.ps1
```

Quando aparecer `Started OrquestraLogApplication`, abra **http://localhost:8090**.

| Perfil | Usuário | Senha apenas do perfil demo |
| --- | --- | --- |
| Administrador | admin | Orquestra@Local2026 |
| Operação | operador | Operador@Local2026 |
| Consulta | consulta | Consulta@Local2026 |

Se o PowerShell bloquear o script, execute o JAR diretamente, dentro da mesma pasta:

```powershell
java -Xmx768m -jar .\releases\orquestralog-0.2.1.jar --spring.profiles.active=demo --server.address=127.0.0.1 --server.port=8090
```

No Linux/macOS: `sh iniciar.sh`. O programa fica em primeiro plano; `Ctrl+C` encerra. O banco H2 persiste em `data/`, relativo à pasta em que você iniciou o Java. Reinicie na mesma pasta. O aplicativo compilado funciona sem internet; os modelos do Ollama, se usados, precisam estar previamente disponíveis.

Se a porta estiver ocupada: `./Iniciar-OrquestraLog.ps1 -Porta 8091`. Não execute duas instâncias sobre a mesma pasta `data`.

## Novidades da v0.2.1

- Recuperação automática opcional de recebimentos pendentes, em lotes limitados e com idade mínima de segurança.
- Rechecagem do estado sob bloqueio no banco; eventos rejeitados continuam exigindo revisão manual.
- Indicador de recuperação ativa/desativada na central de rastreamento.
- `.env` carregado também ao executar a main pelo IntelliJ, com credenciais preservadas.
- Inicializador com modo PostgreSQL explícito, escolha de porta e diagnóstico de porta indisponível.
- Atualizador PowerShell com validação da base, backup, reaplicação e proteção de alterações locais.

Para PostgreSQL local já configurado no `.env`:

```powershell
.\Iniciar-OrquestraLog.ps1 -Modo PostgreSQL -Porta 8091 -RecuperacaoPendentes
```

Esse comando usa o PostgreSQL existente e habilita o worker. O modo `Local` mantém o perfil H2/demo; o modo `Docker` usa o Compose. As senhas da aplicação vêm do `.env`, quando configuradas. O modo demo só usa senhas padrão quando elas não foram personalizadas.

Veja [operação e recuperação](docs/RECUPERACAO_PENDENTES.md) e [contrato de rastreamento](docs/RASTREAMENTO.md). A conexão automática com uma transportadora real ainda depende de um adaptador específico.

## O que já funciona

- Painel com cargas ativas, prazos vencidos, ocorrências, pontualidade, fila de atenção e distribuição por modal.
- Cargas com filtros, paginação, rastreio gerado pelo sistema, edição, eventos e cancelamento com histórico preservado.
- Clientes, transportadoras, motoristas e veículos; edição e ativação/inativação pelo administrador.
- Validação de capacidade do veículo, vínculo com transportadora e tipos dos cadastros associados.
- Ocorrências abertas, em atendimento e resolvidas com descrição obrigatória da solução.
- Consulta operacional por regras, com fontes e registro de cada execução.
- Integração opcional com Ollama, ferramentas de leitura e fallback explícito para regras.
- Perfis e autorização no backend; auditoria das alterações e consultas do assistente.
- Exportação CSV das cargas filtradas; campos de texto protegidos contra fórmulas de planilha.
- Interface responsiva, menu recolhível e temas claro/moderado/escuro.

O conjunto inicial tem 12 cargas, 3 clientes, 3 transportadoras, 2 motoristas, 1 veículo e 3 ocorrências. Datas são criadas relativas à primeira inicialização. Todos os nomes operacionais são fictícios; não representam serviços ou contratos reais. O seed roda somente com a flag habilitada e a base vazia. Reiniciar não apaga nem recria os dados.

## Experimente um fluxo completo

1. Entre como `admin` e explore a **Visão geral**.
2. Em **Rede operacional**, cadastre cliente, transportadora, motorista e veículo.
3. Em **Cargas**, crie uma carga rodoviária e atribua os cadastros.
4. Abra o rastreio e registre: Coletada → Em trânsito → Em entrega → Entregue.
5. Cadastre uma ocorrência e encerre-a informando a solução.
6. Pergunte ao assistente: `Quais cargas precisam de atenção hoje?` ou `Onde está OLG-2026-00000001?`.
7. Confira **Auditoria** e exporte as cargas para CSV.
8. Saia e entre como `consulta`: as telas continuam consultáveis, com alterações bloqueadas também na API.

## PostgreSQL com Docker Desktop

Com o Docker Desktop iniciado:

```powershell
.\Iniciar-OrquestraLog.ps1 -Modo Docker
```

Na primeira execução, o script cria `.env` com senhas aleatórias, preservando o arquivo se já existir. Consulte `ADMIN_PASSWORD`, `OPERATOR_PASSWORD` e `VIEWER_PASSWORD` nele. Não utilize os valores literais `SUBSTITUA...` de `.env.example`.

O build compila frontend e backend e executa os testes Java. Os serviços ficam em `http://localhost:8090`, com acesso vinculado ao computador local. O PostgreSQL usa um volume persistente e não publica a porta 5432 no host.

```powershell
docker compose ps
docker compose logs --tail 100 app
docker compose down
```

`down` preserva o volume. Não use `down -v` se quiser manter os dados. `APP_SEED_DEMO=false` evita dados fictícios em uma base nova; não remove dados já existentes. Alterar `.env` exige recriar o serviço para aplicar configurações. Alterar a senha do PostgreSQL no arquivo depois da criação do volume exige também trocar a senha no banco; não há migração automática de credenciais.

### Backup PostgreSQL

Crie a pasta e gere o arquivo dentro do container para evitar conversão de bytes no PowerShell:

```powershell
New-Item -ItemType Directory -Force .\backups
docker compose exec -T db pg_dump -U orquestralog -d orquestralog -Fc -f /tmp/orquestralog.dump
docker compose cp db:/tmp/orquestralog.dump .\backups\orquestralog.dump
```

No modo local/H2, pare a aplicação antes de copiar a pasta `data`. Mantenha backups fora da pasta de trabalho e teste a restauração antes de depender deles.

## Assistente: regras e modelo local

O modo padrão **não usa LLM**. Ele consulta o estado persistido e responde sobre indicadores, rastreios, ocorrências e procedimentos de demonstração. Isso permite validar a operação sem instalar um modelo.

Para usar seu Ollama já instalado:

```powershell
ollama list
.\Iniciar-OrquestraLog.ps1 -Ollama -Modelo qwen2.5:3b
```

O Ollama deve estar em execução e o modelo precisa suportar ferramentas. Nenhum modelo é baixado pelo OrquestraLog. Se você ainda não tiver o modelo, obtenha-o separadamente pelo Ollama. No Docker, `OLLAMA_BASE_URL` aponta por padrão para `http://host.docker.internal:11434`; a disponibilidade desse endereço depende da configuração do Ollama/Docker no computador.

| Ferramenta | Escopo |
| --- | --- |
| `read_dashboard` | Indicadores e até 25 cargas na fila de atenção |
| `find_shipments` | Busca de até 20 cargas por rastreio, cliente, descrição ou cidade |
| `read_shipment` | Dados, movimentações e ocorrências de uma carga |
| `find_incidents` | Total e primeiras 20 ocorrências não resolvidas |
| `read_procedures` | Procedimentos fixos de demonstração |

O backend executa uma consulta inicial de indicadores e permite ao modelo até 6 chamadas adicionais em 3 rodadas, com prazo global de aproximadamente 45 segundos e até duas consultas concorrentes. Falhas, respostas vazias ou esgotamento dos limites geram uma resposta por regras com aviso visível. Fontes e nomes das consultas são exibidos; não há execução de SQL livre, código, comandos de terminal ou URLs fornecidas pelo modelo.

Cada pergunta é independente. Não há memória conversacional, busca vetorial ou treinamento com dados da empresa nesta versão. O histórico de execuções fica na tabela `agent_run`. Os testes da integração utilizam um servidor HTTP simulado; um modelo real não está incluído no ZIP.

## Arquitetura e desenvolvimento

| Camada | Tecnologia |
| --- | --- |
| Backend | Java 21, Spring Boot 3.5.16, Spring MVC, JPA/Hibernate, Validation |
| Banco | PostgreSQL 17; H2 em perfil demo/testes |
| Migrações | Flyway; Hibernate valida o esquema |
| Acesso | Spring Security, HTTP Basic explícito, BCrypt e três perfis |
| Interface | React 19.3.1, TypeScript 5.9.3, Vite 8.4.6, Lucide |
| Assistente | Java HttpClient + API nativa de ferramentas do Ollama |

```text
OrquestraLog/
  backend/        API, domínio, regras, migração e testes
  frontend/       telas React/TypeScript e testes de navegador
  docs/           regras, DER, API, procedimentos e roadmap
  scripts/        build e configuração de ambiente
  releases/       aplicativo Java executável com interface embutida
  compose.yaml    aplicação + PostgreSQL
```

Para recompilar no Windows: JDK 21, Node.js 22.12+ e internet na primeira compilação. O Maven Wrapper está incluído.

```powershell
.\scripts\Build-OrquestraLog.ps1
```

No Linux/macOS: `sh scripts/build.sh`. O script executa testes de utilitários, compila a interface, copia os assets para o backend, executa os testes Java e gera o JAR.

Desenvolvimento com recarga, em dois terminais:

```powershell
cd backend
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=demo"
```

```powershell
cd frontend
npm ci
npm run dev
```

Nesse caso, abra `http://localhost:5173`. O Vite encaminha `/api` ao backend em `127.0.0.1:8080`. No IntelliJ, importe `backend/pom.xml`, selecione JDK 21 e o perfil Spring `demo`.

## Testes

```powershell
cd backend
.\mvnw.cmd verify
```

```powershell
cd frontend
npm test
npm run build
```

Os testes Java cobrem autorização, validação, transições, concorrência por versão, capacidade, incidentes, pontualidade, moedas, filtros, CSV, auditoria e integração HTTP simulada com Ollama. Consulte `docs/VALIDACAO.md` para os resultados desta entrega, incluindo os testes de navegador e o que não foi executado. Consulte também [validação da v0.2](docs/VALIDACAO_V0_2.md).

Para validar a mesma suíte de integração em um PostgreSQL **exclusivo para testes** (os dados das tabelas são limpos a cada cenário):

```powershell
.\mvnw.cmd "-Dtest=LogisticsIntegrationTest,TrackingInboxIntegrationTest" "-Dtest.db.url=jdbc:postgresql://localhost:5432/orquestralog_test" "-Dtest.db.user=orquestralog" "-Dtest.db.password=SENHA_DO_BANCO_DE_TESTE" test
```

Testes de navegador, usando uma instância demo descartável na porta 18090:

```powershell
# Terminal 1, em uma pasta de trabalho descartável:
java -jar C:\Projetos\OrquestraLog\releases\orquestralog-0.2.1.jar --spring.profiles.active=demo --server.port=18090
# Terminal 2, em OrquestraLog/frontend:
npx playwright install chromium
npm run test:e2e
```

Esses testes criam registros `E2E` e esperam o conjunto inicial de demonstração. Não os execute sobre dados reais. O workflow `.github/workflows/ci.yml` está preparado para compilar e testar H2, PostgreSQL e navegador quando o projeto for enviado ao GitHub.

## Limites desta primeira versão

É um piloto local para uma organização, não uma plataforma mundial pronta para produção. Não há GPS real, consulta automática a transportadoras/TMS, previsão de trânsito, câmbio automático, declaração aduaneira, envio de mensagens, isolamento por cliente/empresa ou gestão dinâmica de usuários. Motorista e veículo representam uma atribuição simples; não há controle de disponibilidade ou múltiplos trechos de uma mesma carga.

Algumas consultas de indicadores e ocorrências carregam registros em memória; bases grandes exigem agregações SQL, paginação adicional e revisão dos índices antes da expansão. A moeda do frete é preservada; valores em moedas diferentes nunca são somados em um total único. A capacidade considera apenas a carga individual, não a soma de viagens simultâneas.

As credenciais ficam no ambiente do backend, e o frontend mantém o cabeçalho de autenticação apenas na memória; atualizar a página exige entrar novamente. HTTPS, SSO/OIDC, rotação de credenciais, limites de requisição e isolamento por organização devem preceder uma exposição pública. H2 é para demonstração; PostgreSQL é a base prevista para evolução operacional.

Veja [regras](docs/REGRAS_DE_NEGOCIO.md), [DER](docs/DER.md), [API](docs/API.md) e [roadmap](docs/ROADMAP.md).

Referências técnicas: [Spring Boot](https://docs.spring.io/spring-boot/3.5/), [Vite](https://vite.dev/guide/), [Ollama — ferramentas](https://docs.ollama.com/capabilities/tool-calling). As dependências preservam suas próprias licenças; veja `THIRD_PARTY_NOTICES.md`.
