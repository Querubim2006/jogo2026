# Aula 15 no GamePort — estratégia de testes e JaCoCo

## Inventário da suíte existente

| Nível | Teste do GamePort | Evidência principal |
|---|---|---|
| Unitário de domínio | `JogoTest`, `PessoaTest`, `VendaTest`, `DocumentoFiscalTest`, `GeneroJogoTest` | regras locais em memória |
| Unitário de aplicação com Mockito | `AdministradorInicialServiceTest` | service isolado com collaborators substituídos |
| Integração de aplicação | `JogoServiceTest` | service, Spring Data, Hibernate e PostgreSQL de teste |
| Persistência | `PersistenciaJpaTest` | mapeamento e constraints criadas pelo Liquibase no PostgreSQL |
| API/MockMvc | `AulaOitoApiTest`, `AulaDezApiTest`, `JogoApiTest`, `GeneroJogoApiTest`, `DesenvolvedoraApiTest` | validação HTTP, serialização e casos de negócio |
| Contrato | `OpenApiDocumentationTest` | documento OpenAPI publicado |
| Segurança | `ContaAcessoSecurityTest` | JWT, autenticação e autorização |
| Concorrência | `VendaServiceTest` | transações concorrentes e estoque |

Os testes de integração usam o profile `test`, que aponta para `jogos2026_test`. A suíte não deve usar `jogos2026_dev`.

## Teste unitário de `ContaAcesso`

`src/test/java/com/curso/jogo2026/domain/ContaAcessoTest.java` testa normalização do login, perfis, status e autenticação da conta e da pessoa. O teste parametrizado representa quatro entradas inválidas (`null`, string vazia e duas strings em branco), totalizando oito execuções para a classe.

O exemplo da apostila pertence a outro projeto: ele usa o pacote `com.curso.suporteos` e um método `concederPerfil` que não existe no GamePort. O teste foi adaptado ao pacote do GamePort e ao método disponível `substituirPerfis`. O fixture de hash também não inclui espaços: a entidade atual valida que o hash não esteja em branco, mas armazena o texto recebido sem normalizá-lo. Nenhuma regra de produção foi alterada só para encaixar o exemplo.

Execute a classe isoladamente no PowerShell:

```powershell
.\mvnw.cmd "-Dtest=ContaAcessoTest" test
```

Resultado esperado: `Tests run: 8, Failures: 0, Errors: 0, Skipped: 0`.

## JaCoCo

O POM configura JaCoCo `0.8.16`, o agente durante os testes e o relatório mais o portão na fase Maven `verify`. Os limites iniciais pedidos pela aula são 70% para linhas e 40% para branches, aplicados ao bundle. A meta é proteger contra quedas amplas; percentual não substitui revisão dos cenários e asserções.

O ZIP não contém `.env` nem usa o banco do usuário durante esta preparação. Por isso, a cobertura agregada real do GamePort ainda precisa ser medida na máquina local, com `jogos2026_test` disponível. Os números de cobertura da apostila pertencem ao projeto de referência e não são apresentados como métricas do GamePort.

Antes da medição completa, pare o servidor local para evitar bloqueio dos arquivos em `target`. Execute:

```powershell
.\mvnw.cmd clean verify
```

O relatório HTML será gerado em `target/site/jacoco/index.html`. O `clean verify` executa os testes da suíte e, ao final, valida os limites do JaCoCo. Se o goal `check` falhar, leia a cobertura medida no relatório antes de mudar o limite ou adicionar testes.

## Falha controlada do portão

Como experimento da aula, altere temporariamente no `pom.xml`:

```xml
<jacoco.minimum.branch.coverage>0.90</jacoco.minimum.branch.coverage>
```

Rode `verify`, observe a falha do JaCoCo e restaure imediatamente `0.40`. Não faça commit do valor temporário. A execução controlada só deve ser feita no banco de teste.

## TDD e escopo

A nova classe fornece feedback rápido sobre regras já existentes. A atividade TDD da apostila pede que o estudante escolha uma regra nova do seu domínio e registre RED, GREEN e REFACTOR. Como a Aula 15 não especifica uma nova regra de estoque, vendas ou contas para o GamePort, não foi inventado comportamento de produção para criar uma sequência artificial de commits. O teste unitário e a suíte existente permanecem as evidências automatizadas desta implementação.
