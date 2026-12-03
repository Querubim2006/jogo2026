# Tema do projeto

## Aula 16 — ciclo de vida dos tokens

Login e renovação devolvem access token JWT e refresh token opaco rotativo. Consulte [`docs/aula16-gameport.md`](docs/aula16-gameport.md) e importe [`postman/GamePort-Aula16-Ciclo-Tokens.postman_collection.json`](postman/GamePort-Aula16-Ciclo-Tokens.postman_collection.json) para exercitar o ciclo. A migration Liquibase `011` registra apenas hashes SHA-256 dos refresh tokens.

## Aula 15 — testes e cobertura

A estratégia de testes do GamePort e os comandos para JaCoCo estão em [`docs/aula15-gameport.md`](docs/aula15-gameport.md). O teste unitário de `ContaAcesso` fica em `src/test/java/com/curso/jogo2026/domain/ContaAcessoTest.java`.

## Aula 14 — autorização por perfis

As rotas de negócio exigem JWT Bearer. `OPERADOR` acessa as operações cotidianas; `ADMINISTRADOR` também pode criar e administrar contas e excluir recursos. A política e os passos do bootstrap estão em [`docs/aula14-gameport.md`](docs/aula14-gameport.md). A coleção Postman desta etapa está em [`postman/GamePort-Aula14-Autorizacao.postman_collection.json`](postman/GamePort-Aula14-Autorizacao.postman_collection.json).

O bootstrap administrativo fica desativado por padrão. Configure as variáveis `INITIAL_ADMIN_*` somente no `.env` local, habilite `INITIAL_ADMIN_ENABLED=true` durante a primeira inicialização e volte a flag para `false` depois. Nunca inclua senha real no Git.

##Identificação

Nome do projeto: GamePort
Tema: Jogo 2026
Objetivo em uma frase: Permitir o cadastro e a pesquisa de jogos, seus valores, gêneros e plataformas compatíveis.

##Entidade de classificação

Nome no singular: Gênero
Nome no plural: Gêneros
Exemplo 1: Ação/Aventura
Exemplo 2: Corrida

##Entidade principal

Nome no singular: Jogo
Nome no plural: Jogos
Código único: id_jogo
Descrição: Sinopse
Medida quantitativa: Nº de cópias
Valor monetário: Preço do jogo
Data relevante: Data de lançamento
Status: Em estoque/Fora de estoque

##Relacionamento

Uma classificação pode possuir vários: Jogos
Cada registro principal pertence a: Um gênero

##Três exemplos de registros

1.God of War II — Ação/Aventura — R$ 99,90 — PlayStation 2
2.Forza Horizon 5 — Corrida — R$ 249,90 — Xbox Series X/S, Xbox One e PC
3.The Legend of Zelda: Breath of the Wild — Ação/Aventura — R$ 299,90 — Nintendo Switch e Wii U

## Aula 13 — Autenticação JWT

A API emite access tokens JWT HS256 pelo endpoint público `POST /api/autenticacao/login`. Rotas protegidas aceitam `Authorization: Bearer <token>`; HTTP Basic foi substituído. O token dura 30 minutos e carrega emissor, login, identificador único, horários de emissão/expiração e perfis. O conteúdo do JWT é assinado, não criptografado.

Configure `JWT_SECRET` no arquivo local `.env` como uma chave aleatória em Base64 com pelo menos 32 bytes decodificados. Gere uma chave sem exibi-la no terminal com PowerShell:

```powershell
$bytes = New-Object byte[] 32
[System.Security.Cryptography.RandomNumberGenerator]::Fill($bytes)
[Convert]::ToBase64String($bytes) | Set-Clipboard
```

Cole o valor no `.env` (`JWT_SECRET=...`). Não compartilhe nem versione esse arquivo. Para testar a etapa, importe `postman/GamePort-Aula13-JWT.postman_collection.json` e execute os requests em ordem. Os testes automatizados rodam no perfil `test`; não use a base de desenvolvimento para os testes da suíte.
## Aula 17 — auditoria e proteção da autenticação

A API agora bloqueia temporariamente tentativas repetidas de login e registra eventos de segurança sem guardar credenciais ou tokens. Veja [`docs/aula17-gameport.md`](docs/aula17-gameport.md) para configuração, consulta administrativa e os exercícios Postman. Importe [`postman/GamePort-Aula17-Auditoria.postman_collection.json`](postman/GamePort-Aula17-Auditoria.postman_collection.json) e use somente `jogos2026_test` nos testes.

