# Aula 14 no GamePort — autorização e perfis

## Política aplicada

| Operação | Público | OPERADOR | ADMINISTRADOR |
|---|---:|---:|---:|
| Health, OpenAPI, Swagger e login | Sim | Sim | Sim |
| Operações cotidianas da API (`/api/**`) | Não | Sim | Sim |
| Criar conta de acesso | Não | Não | Sim |
| Alterar perfis ou status de conta | Não | Não | Sim |
| Excluir recursos (`DELETE /api/**`) | Não | Não | Sim |
| Consultar/alterar a própria conta e senha | Não | Sim | Sim |

O administrador inicial recebe `OPERADOR` e `ADMINISTRADOR`, de forma que também possa usar as rotas cotidianas. O claim JWT continua contendo nomes do domínio (`OPERADOR`, `ADMINISTRADOR`); o conversor Spring acrescenta `ROLE_` ao construir as authorities.

## Sequências principais

```mermaid
sequenceDiagram
    actor Cliente
    participant Security as Spring Security
    participant Decoder as JwtDecoder
    participant Converter as JwtAuthenticationConverter
    participant Controller
    participant Service

    Cliente->>Security: Requisição com Bearer JWT
    Security->>Decoder: validar assinatura, emissor e validade
    Decoder-->>Converter: claims válidos, incluindo perfis
    Converter-->>Security: ROLE_OPERADOR / ROLE_ADMINISTRADOR
    alt rota cotidiana
        Security->>Controller: permitir OPERADOR ou ADMINISTRADOR
        Controller->>Service: executar operação
    else rota administrativa com OPERADOR
        Security-->>Cliente: 403 Forbidden
    else rota administrativa sem token válido
        Security-->>Cliente: 401 Unauthorized
    end
```

```mermaid
sequenceDiagram
    actor Admin as Administrador
    participant Runner as AdministradorInicialRunner
    participant Service as AdministradorInicialService
    participant Banco as PostgreSQL

    Runner->>Service: iniciar somente com INITIAL_ADMIN_ENABLED=true
    Service->>Banco: contar administradores ativos
    alt já existe administrador ativo
        Service-->>Runner: não criar outra conta
    else não existe administrador ativo
        Service->>Service: validar nome, e-mail, CPF, login e senha
        Service->>Banco: gravar Pessoa e ContaAcesso na transação
        Note over Banco: senha persistida somente como hash BCrypt
        Service-->>Runner: conta com OPERADOR e ADMINISTRADOR
    end
    Admin->>Admin: desativar bootstrap após a primeira execução
```

## Justificativa do desenho

O GamePort passou a emitir JWT na Aula 13, mas autenticação e autorização resolvem problemas diferentes. A assinatura válida demonstra que o token foi emitido pela aplicação e não foi alterado; ela não significa que a conta pode executar qualquer operação. Por isso o claim `perfis` é convertido em authorities `ROLE_*`, enquanto os nomes persistidos e enviados no token continuam sendo `OPERADOR` e `ADMINISTRADOR`. O cliente não informa o perfil no login nem pode escolher authorities no corpo de uma requisição.

A política segue o menor privilégio. O operador usa os recursos cotidianos do GamePort, mas não cria contas, não altera perfis, não bloqueia usuários e não exclui cadastros. A cadeia HTTP rejeita cedo as operações administrativas; `@PreAuthorize` também protege os casos de uso sensíveis nos serviços, inclusive contra futuras chamadas por outra entrada. Assim, ausência de token válido resulta em `401`, enquanto um token de operador usado numa operação administrativa resulta em `403`.

O cadastro público provisório da Aula 13 foi fechado. Como um banco novo ainda precisa de uma identidade capaz de administrar contas, o projeto oferece bootstrap por configuração externa, desligado por padrão. A senha não é escrita no código ou no repositório: o serviço valida as propriedades, grava o hash BCrypt e não cria uma segunda conta quando já encontra administrador ativo. Após a primeira inicialização, a flag deve voltar para `false`. O processo atende ao laboratório de uma instância; inicializações concorrentes em várias instâncias exigem coordenação adicional.

As alterações de perfil não modificam tokens já emitidos. O usuário precisa autenticar-se novamente para receber os claims atuais, e um token bloqueado anteriormente permanece válido até expirar, conforme o limite didático desta etapa. O serviço impede bloquear a própria conta e retirar o último administrador ativo. O contador, por si só, não serializa alterações simultâneas; isso permanece uma limitação declarada, coerente com o escopo da aula. Não foi criado changelog Liquibase, pois as tabelas e os perfis já existem desde a Aula 12.

## Preparar o administrador inicial

1. No `.env` local, configure `INITIAL_ADMIN_ENABLED=true` e preencha `INITIAL_ADMIN_NAME`, `INITIAL_ADMIN_EMAIL`, `INITIAL_ADMIN_CPF`, `INITIAL_ADMIN_LOGIN` e `INITIAL_ADMIN_PASSWORD`.
2. Use um CPF válido e uma senha com no mínimo 12 caracteres e no máximo 72 bytes em UTF-8. Não publique esses valores nem os inclua no Git.
3. Inicie a aplicação e confira no log se o bootstrap criou a conta ou informou que já existia um administrador ativo.
4. Desligue a aplicação, mude `INITIAL_ADMIN_ENABLED=false` e inicie novamente.
5. Faça login de administrador no Postman e execute a coleção `GamePort-Aula14-Autorizacao.postman_collection.json`.

O `.env.example` contém apenas nomes e marcadores, sem segredos reais. O projeto não modifica dados ou configurações do banco quando o ZIP é extraído; a conta inicial só é criada quando a aplicação é iniciada com a flag explícita.

## Evidências e testes

Os testes automatizados em `ContaAcessoSecurityTest` cobrem autenticação, acesso cotidiano, negação ao operador e proteção da própria conta administrativa. `AdministradorInicialServiceTest` cobre criação com os dois perfis, armazenamento do hash e idempotência. Execute localmente com `./mvnw test` ou, no PowerShell, `.\mvnw.cmd test` depois de configurar `.env` e o banco de teste.

No Postman, confirme pelo menos: rota sem token → `401`; operador em rota de negócio → `200`; operador criando/gerindo conta → `403`; administrador criando conta → `201`; tentativa de bloquear a própria conta → `400`. Não reutilize tokens após alterar perfis: faça novo login para observar o claim atualizado.
