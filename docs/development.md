# Ambiente de desenvolvimento

Checkout autorizado: C:\\projetos\\dev\\brasea-engineering-os. A criação em C:\\projetos\\dev\\brasea foi negada pelas permissões atuais.

Ferramentas observadas: Java Temurin 25.0.4.1, Node 24.16.0, npm 11.13.0 e pnpm 9.15.4. Maven 3.9.16 existe no cache local do wrapper; não está no PATH. Docker CLI existe, mas o daemon não está em execução.

Execute:

```powershell
.\scripts\verify-foundation.ps1
.\scripts\build-services.ps1
```

Se Maven não estiver no PATH, o script procura apenas o cache de wrapper do usuário. Para resolução de dependências, é necessário acesso à rede. Use -Offline para validar com cache existente; a ausência de dependência no cache é um bloqueio do ambiente, não evidência de compatibilidade.

Base inicial: Java 25 e Spring Boot 4.1.2 disponível no cache, dentro da família candidata 4.1.x. Não é certificação da stack completa. A documentação oficial em https://docs.spring.io/spring-boot/4.1/system-requirements.html lista a família 4.1; atualizar patch exige build real. Spring Cloud, Spring AI e Modulith permanecem sem BOM fixado até integração e build.

Serviços contêm somente bootstrap. Sem endpoints de negócio, bancos, Kafka ou provedor de IA configurados. Segurança padrão bloqueia acessos; o BFF ainda não implementa OIDC. Próximo trabalho: incorporar Starter original e desenvolver a fatia vertical homologada.

