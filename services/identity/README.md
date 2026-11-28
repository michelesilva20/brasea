# identity

Projeto Maven independente (DEC-052–060). Bootstrap com Java 25 / Spring Boot 4.1.2, bloqueio de acesso por padrão e bind local. Nenhuma regra de negócio ou integração implementada. Camadas domain/application/ports serão criadas por contexto à medida que a primeira fatia vertical for desenvolvida; adapters contém somente segurança de bootstrap.

Execute `mvn verify` neste diretório. Após build: `java -jar target/identity-0.1.0-SNAPSHOT.jar`. Porta padrão 8080; variável PORT permite alteração. Nenhum endpoint funcional é liberado até implementação da segurança OIDC e autorização contextual.

Persistência, contratos e eventos ainda dependem da implementação e dos testes de integração.

