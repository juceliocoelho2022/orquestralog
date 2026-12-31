# Dependências de terceiros

O projeto utiliza componentes de terceiros, cada um sob sua própria licença. O código desenvolvido para o projeto não altera os direitos ou as obrigações desses componentes.

Componentes principais: Spring Boot, Spring Framework, Spring Security, Apache Maven/Maven Wrapper (Apache License 2.0); React, Vite, TypeScript (MIT/Apache, conforme componente); Hibernate ORM (LGPL 2.1); H2 (MPL 2.0/EPL 1.0); PostgreSQL JDBC (BSD-2-Clause); Flyway (Apache 2.0 para os módulos utilizados); Lucide (ISC).

Os JARs de dependências dentro de `releases/orquestralog-0.1.0.jar`, em `BOOT-INF/lib`, preservam seus arquivos `META-INF/LICENSE*`, `NOTICE*` e metadados quando fornecidos pelos distribuidores. O frontend usa os pacotes enumerados em `frontend/package-lock.json`; o Maven Wrapper mantém metadados próprios no JAR em `.mvn/wrapper`.

Antes de redistribuir comercialmente, confira as licenças completas das versões efetivamente utilizadas e os requisitos de aviso/atribuição. Você pode gerar a árvore Java com `./mvnw dependency:tree` e consultar `npm ls` no frontend.
