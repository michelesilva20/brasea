# Keycloak local da BRASEA

Realm de desenvolvimento `brasea`. O realm `master` permanece só para a administração do Keycloak.

Origem canônica local: `http://localhost:8180`. O navegador, o discovery, o callback e o cookie de sessão usam `localhost`. O gateway continua em `127.0.0.1:8080` e o Vite encaminha `/api`, `/oauth2` e `/login/oauth2`.

## O que é versionado

- `realm/brasea-realm.json` descreve o realm e o cliente `brasea-gateway`. O segredo é o marcador `${BRASEA_GATEWAY_CLIENT_SECRET}` e é aplicado só em memória.
- `themes/brasea` é o tema de login. A fotografia gastronômica não entra aqui: a licença continua pendente.
- Poppins vem dos arquivos OFL já instalados no workspace. Não há CDN.

## O que não é versionado

`infra/compose/.env` guarda o segredo do cliente e a senha do usuário sintético `brasea.dev`. `scripts/local-secrets.ps1` acrescenta as chaves ausentes sem recriar o arquivo e sem imprimir valores.

## Provisionar

Com o Compose no ar:

```powershell
.\scripts\provision-keycloak.ps1
```

O script cria o realm quando ele não existe e, nas execuções seguintes, atualiza política, tema, cliente e usuário sem apagar o banco. Cadastro público e Direct Access Grants ficam desligados. O access token do cliente inclui a audiência `brasea-identity`.

O SMTP aponta para o Mailpit local (`127.0.0.1:8025`). Nenhum e-mail sai da máquina.
