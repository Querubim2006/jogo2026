# Aula 16 — Ciclo de vida dos tokens no GamePort

## Escopo implementado

O GamePort continua usando Spring Security como Resource Server para validar access tokens JWT. A etapa acrescenta refresh tokens opacos, com 32 bytes aleatórios gerados por `SecureRandom`; a API devolve o valor ao cliente e persiste somente seu SHA-256 hexadecimal. Cada emissão e rotação cria um registro em `sessao_refresh_token`.

A família permanece identificada pelo claim `sid` no access token. A rotação marca a geração apresentada como utilizada e cria uma nova geração com o mesmo identificador de família e a mesma expiração absoluta. Inatividade é medida desde a última atividade da geração atual. Reutilizar uma geração já usada revoga a família inteira e retorna `401`; a operação transacional permite que a revogação seja confirmada mesmo quando a resposta é erro.

As renovações de uma conta são serializadas com lock pessimista na linha de `conta_acesso` e o registro de token é bloqueado antes da decisão. Isso evita que um replay antigo concorra com uma renovação mais recente da mesma conta.

## Configuração

`application.properties` usa estes padrões:

```properties
app.security.jwt.expiration=PT30M
app.security.refresh-token.idle-timeout=PT30M
app.security.refresh-token.absolute-expiration=PT8H
```

As variáveis opcionais no `.env` são `REFRESH_TOKEN_IDLE_TIMEOUT` e `REFRESH_TOKEN_ABSOLUTE_EXPIRATION`. Use durações ISO-8601; a duração absoluta precisa ser maior que o limite de inatividade. A implementação não requer trocar sua chave `JWT_SECRET`.

## Endpoints

| Método e rota | Acesso | Resultado |
|---|---|---|
| `POST /api/autenticacao/login` | público | access token e refresh token |
| `POST /api/autenticacao/refresh` | público | rotaciona o refresh token e devolve um novo par |
| `POST /api/autenticacao/logout` | público | revoga a família do refresh token; retorna `204` |
| `POST /api/autenticacao/logout-todos` | Bearer | revoga todas as famílias renováveis da conta; retorna `204` |

O corpo de refresh/logout é `{"refreshToken":"valor-opaco"}`. Em uma resposta de login/refresh, substitua juntos o `accessToken` e o `refreshToken`. Token desconhecido, expirado, utilizado, revogado ou de conta inativa retorna a mesma mensagem `401`.

Logout impede novas renovações. O access token que já foi emitido continua funcionando até o `exp` (30 minutos por padrão), pois as rotas não consultam a sessão a cada requisição.

## Banco

A migration nova é `011-sessoes-refresh-token.yaml`, incluída ao final do changelog mestre. Ela cria tabela, chave estrangeira com cascade, índices e verificações. Não altera changesets anteriores. No GamePort há 33 changesets antes desta aula e dois novos changesets (35 no total); o roteiro da aula cita 36 porque usa outro projeto.

Para inspecionar sem expor o hash:

```sql
SELECT id, conta_acesso_id, familia_id, criada_em, ultima_atividade_em,
       expira_em, utilizada_em, revogada_em, motivo_revogacao
FROM sessao_refresh_token
ORDER BY id;
```

Não selecione `token_hash` em telas, relatórios ou logs.

## Testes e execução local

Os testes unitários de domínio cobrem as fronteiras do relógio sem `sleep`. `CicloTokenApiTest` cobre login, rotação, replay e logout usando o profile `test`; `OpenApiDocumentationTest` verifica as rotas na especificação. Os testes Spring usam `jogos2026_test`, nunca o banco de desenvolvimento.

Para executar em ambiente local, pare o servidor GamePort antes de compilar (o Windows pode bloquear arquivos dentro de `target`). Use `mvnw.cmd test` para a suíte. Para verificar cobertura, execute `mvnw.cmd verify` sem `clean` se a pasta `target` estiver bloqueada. O verify depende do PostgreSQL isolado do profile de teste estar disponível.

## Decisão arquitetural desta etapa

1. **Armazenamento:** a coleção Postman mantém os tokens em variáveis locais para o exercício. Em um cliente web real, avaliar cookie `HttpOnly`, `Secure` e `SameSite` para o refresh token, com proteção CSRF adequada.
2. **Durações:** access token de 30 minutos, inatividade de 30 minutos e limite absoluto da família de 8 horas. Assim uma sessão ativa pode renovar sem novo login, mas não permanece válida indefinidamente.
3. **Após logout:** o refresh token e a família não renovam mais; o access token que já foi emitido ainda funciona até seu `exp`, pois o Resource Server não consulta o banco em cada chamada.
4. **Ameaça reduzida:** rotação e detecção de replay limitam o uso contínuo de um refresh token copiado. Reutilizar uma geração já consumida revoga todos os refreshes da família.
5. **Duas renovações simultâneas:** o servidor bloqueia a linha da conta e a linha do token em transação. Uma rotação é processada primeiro; a tentativa repetida é tratada como replay e encerra a família. O cliente deve coordenar a renovação e substituir o par junto.
6. **Limite assumido:** revogar refresh tokens não revoga imediatamente JWTs de acesso já emitidos. Revogação imediata exigiria consultar estado/denylist por `sid` ou `jti` em chamadas protegidas, aumentando dependência do banco.

## Postman

Importe `postman/GamePort-Aula16-Ciclo-Tokens.postman_collection.json`. Defina `authLogin` e `authPassword` com uma conta GamePort existente. Execute login, refresh, replay e confirmação da revogação em ordem. O replay encerra a família; faça novo login antes de experimentar outros fluxos. A sequência de logout global cria duas famílias para a mesma conta, encerra-as e confirma que ambas retornam `401` no refresh.
