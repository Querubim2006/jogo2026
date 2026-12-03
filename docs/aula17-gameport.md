# Aula 17 — Auditoria e proteção da autenticação

Esta adaptação adiciona proteção contra tentativas repetidas de login e uma trilha de auditoria para autenticação e operações administrativas de contas.

## Proteção de login

- Após cinco falhas dentro de `AUTH_FAILURE_WINDOW` (padrão `PT15M`), o login fica temporariamente bloqueado por `AUTH_LOCK_DURATION` (padrão `PT15M`). Os três parâmetros são configuráveis no `.env` local.
- O login é normalizado e correlacionado somente por SHA-256. O valor digitado não é gravado na tabela de proteção nem nos eventos.
- Login inexistente, senha incorreta, conta inativa e tentativa bloqueada retornam a mesma resposta genérica de credenciais inválidas.
- Um login bem-sucedido zera o contador e a janela de falhas.
- O bloqueio é compartilhado entre instâncias por meio do PostgreSQL e bloqueio pessimista da linha.

## Eventos gravados

Os eventos cobrem login aceito ou recusado, bloqueio temporário, criação e alteração administrativa de contas, mudança de senha, refresh, logout individual e logout global. A tabela guarda horário, tipo, IDs numéricos opcionais de ator e alvo, hash do login para correlação e endereço de origem.

Senhas, access tokens, refresh tokens, hashes de refresh e cabeçalhos `Authorization` nunca são armazenados como dados de auditoria. A consulta administrativa também omite o hash do login. O endereço vem de `HttpServletRequest.getRemoteAddr()`; cabeçalhos encaminhados pelo cliente não são considerados confiáveis.

As gravações de auditoria de operações administrativas e de sessão participam da transação da operação. Falhas de autenticação e de refresh são persistidas em transações próprias antes da resposta de erro.

## Consulta administrativa

`GET /api/auditoria-seguranca?page=0&size=20&tipo=LOGIN_FALHA` exige o perfil `ADMINISTRADOR`. `tipo` é opcional; `page` começa em zero e `size` aceita de 1 a 100. A resposta é paginada e não contém `identificadorHash`.

## Banco e migrations

A migration `012-auditoria-protecao-autenticacao.yaml` acrescenta três changesets e cria `protecao_autenticacao`, `evento_seguranca` e índices da consulta. A linha de base desta versão do GamePort tem 35 changesets; depois da migration 012, o total esperado é 38. Não altere migrations já aplicadas. Aplique e teste primeiro em `jogos2026_test`.

Para verificar eventos no banco de teste, sem expor identificadores:

```sql
SELECT id, tipo, ocorrido_em, ator_conta_id, alvo_conta_id, endereco_origem
FROM evento_seguranca
ORDER BY id DESC;

SELECT tipo, COUNT(*)
FROM evento_seguranca
GROUP BY tipo
ORDER BY tipo;

SELECT falhas_consecutivas, janela_iniciada_em, bloqueada_ate
FROM protecao_autenticacao;
```

Não consulte nem exporte `identificador_hash` em capturas ou relatórios. O hash existe somente para correlacionar eventos e tentativas sem guardar o login original.

## Exercícios no Postman

Importe `postman/GamePort-Aula17-Auditoria.postman_collection.json`. Configure `baseUrl`, `operatorLogin`, `operatorPassword`, `adminLogin` e `adminPassword` com contas já existentes no banco de teste. Execute em ordem:

1. Login válido como operador para confirmar o login e zerar um contador anterior.
2. Execute quatro tentativas com senha inválida.
3. Execute a quinta tentativa inválida; deve retornar `401` e registrar o bloqueio.
4. Tente login com a senha correta durante o bloqueio; ainda deve retornar `401` genérico.
5. Entre com a conta administrativa e consulte os eventos. Confira paginação, filtro e ausência do campo de hash.

Para repetir as tentativas, aguarde `AUTH_LOCK_DURATION` ou use outro login de teste. Não limpe nem trunque tabelas. Use apenas o banco `jogos2026_test` para estes exercícios.

Os testes automatizados desta aula incluem regras temporais, respostas sem dados sensíveis, controle de acesso ao endpoint, eventos transacionais e concorrência do contador. A compilação pode ser verificada sem `clean` com `mvnw.cmd -DskipTests test-compile`; os testes de integração requerem o banco de teste configurado.
