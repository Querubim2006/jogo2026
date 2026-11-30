#Tema do projeto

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
