# order-api-tests

Projeto de testes REST independentes para a `order-api`. Usa **JUnit 5** + **REST Assured** e bate direto nas rotas HTTP da API em execução — sem subir a aplicação nem banco de dados (diferente dos testes do projeto principal, que usam Testcontainers).

## Pré-requisitos

- Java 21+
- Docker (para o MySQL)
- A `order-api` rodando localmente

## Subindo o ambiente

Na raiz do repositório:

```bash
# 1. Sobe o MySQL (container order-mysql)
docker compose -f docker/docker-compose.yml up -d

# 2. Sobe a API em http://localhost:8080
./gradlew bootRun
```

## Rodando os testes

```bash
cd tests
./gradlew test
```

Relatório HTML: `tests/build/reports/tests/test/index.html`

## Apontando para outra URL

Por padrão os testes usam `http://localhost:8080`. Para outro ambiente:

```bash
./gradlew test -Dapi.base.url=http://meu-host:8080
```

## Cenários cobertos

| Teste | Rota | Valida |
|---|---|---|
| `shouldCreateOrder` | `POST /orders` | Criação com 200 e body correto |
| `shouldListOrders` | `GET /orders` | Listagem retorna array JSON |
| `shouldListOrdersContainingCreatedOrder` | POST + GET | Pedido criado aparece na listagem |
| `shouldRejectOrderWithInvalidPrice` | `POST /orders` | 400 com mensagem de validação |
| `shouldImportOrdersFromExcelFile` | `POST /orders/import` | Importa `../excel/file.xlsx` (3 pedidos) |
| `shouldRejectExcelFileWithInvalidData` | `POST /orders/import` | `fileforcerror.xlsx` retorna 400 + erros |
| `shouldRejectEmptyFileUpload` | `POST /orders/import` | Arquivo vazio retorna 400 |

## Estrutura

```
tests/
├── build.gradle                  # Java 21, JUnit 5.10.2, REST Assured 5.5.6
├── settings.gradle
├── gradlew / gradlew.bat         # Gradle wrapper (9.4.1)
└── src/test/java/com/leonardo/ordertests/
    └── OrderApiTest.java         # Testes REST batendo na API
```

## Observações

- Os arquivos Excel usados nos testes ficam em `../excel/` (raiz do repositório).
- A importação via `/orders/import` é **tudo-ou-nada**: qualquer linha inválida faz a requisição inteira falhar com 400.
- Como não há limpeza de banco entre execuções, a listagem (`GET /orders`) acumula pedidos — os testes usam `UUID` nos customers para não depender de estado.
