# InventoryAPI

API REST de controle de estoque, versão **0.1.0**. O projeto demonstra desenvolvimento back-end em Java, modelagem relacional, validação de requisições e controle transacional de movimentações.

## Funcionalidades

- Cadastro e consulta de categorias. Cadastro, consulta, atualização e desativação lógica de produtos.
- Filtros combináveis por nome, SKU, categoria e situação, com paginação e ordenação.
- Entradas, saídas e ajustes com histórico de saldo anterior e posterior, inclusive no cadastro.
- Consulta de estoque baixo e resumo de unidades e valores a preço de custo e de venda.

## Tecnologias

Java 21 LTS, Spring Boot 4.2.0, Spring Web MVC, Spring Data JPA, Hibernate ORM, Bean Validation, PostgreSQL 18, Flyway, Maven Wrapper, Springdoc OpenAPI 3.2.1, Swagger UI, JUnit, Mockito, Testcontainers e Docker Compose. [Matriz de compatibilidade do Springdoc](https://springdoc.org/#what-is-the-compatibility-matrix-of-springdoc-openapi-with-spring-boot)

## Arquitetura

~~~mermaid
flowchart LR
    HTTP["Cliente HTTP / Swagger UI"] --> Controller
    Controller --> Service
    Service --> Repository
    Repository --> Entity["Entidades JPA / Hibernate"]
    Entity --> DB[("PostgreSQL")]
    Controller --- DTO["DTOs e validação"]
    Controller --- Errors["Tratamento de exceções"]
    Config["Configuração Spring"] --> Controller
    Flyway["Migrações Flyway"] --> DB
~~~

Os controllers traduzem HTTP para chamadas de serviço e os repositórios persistem as entidades. O Hibernate valida o esquema gerenciado pelo Flyway. O PostgreSQL serializa alterações de um mesmo produto com bloqueio pessimista de linha. O saldo e o histórico são gravados na mesma transação.

~~~mermaid
erDiagram
    CATEGORY ||--o{ PRODUCT : classifica
    PRODUCT ||--o{ STOCK_MOVEMENT : possui
    CATEGORY {
        bigint id PK
        varchar name UK
        varchar description
    }
    PRODUCT {
        bigint id PK
        varchar sku UK
        varchar name
        varchar description
        bigint category_id FK
        decimal cost_price
        decimal sale_price
        int quantity
        int minimum_quantity
        boolean active
        timestamptz created_at
        timestamptz updated_at
    }
    STOCK_MOVEMENT {
        bigint id PK
        bigint product_id FK
        varchar type
        int quantity
        int previous_balance
        int new_balance
        varchar note
        timestamptz occurred_at
    }
~~~

## Execução local

Instale o Docker com Compose v2. Clone este repositório e execute na raiz.

~~~powershell
Copy-Item .env.example .env
~~~

No Linux ou macOS, use `cp .env.example .env`. Defina uma senha local em `DB_PASSWORD` no `.env` e inicie os serviços.

~~~sh
docker compose up --build -d
docker compose logs -f api
~~~

Acesse o [Swagger UI](http://127.0.0.1:8080/swagger-ui/index.html) ou o [JSON OpenAPI](http://127.0.0.1:8080/v3/api-docs). Use **Try it out** e **Execute** para emitir uma requisição pela interface. Se a porta 8080 estiver ocupada, altere `API_PORT` no `.env`.

O arquivo de exemplo habilita o perfil `demo`, que popula um banco novo com dados fictícios e movimentos iniciais. Para começar com um banco vazio, deixe `SPRING_PROFILES_ACTIVE` em branco antes da primeira inicialização. Use `docker compose down` para parar os serviços. O volume persistente conserva os dados.

## Endpoints

| Método | Rota | Resposta de sucesso |
| --- | --- | --- |
| POST | `/api/categories` | 201 e categoria criada |
| GET | `/api/categories` | 200 e página de categorias |
| GET | `/api/categories/{id}` | 200 e categoria |
| POST | `/api/products` | 201 e produto criado |
| GET | `/api/products` | 200 e página de produtos |
| GET | `/api/products/{id}` | 200 e produto |
| PUT | `/api/products/{id}` | 200 e produto atualizado |
| DELETE | `/api/products/{id}` | 204 após desativação |
| GET | `/api/products/low-stock` | 200 e página de produtos ativos no limite ou abaixo do mínimo |
| GET | `/api/products/summary` | 200 e resumo do estoque ativo |
| POST | `/api/products/{productId}/movements` | 201 e movimento criado |
| GET | `/api/products/{productId}/movements` | 200 e página do histórico |
| GET | `/api/products/{productId}/movements/{movementId}` | 200 e movimento |

Respostas de criação incluem o cabeçalho `Location`. As listas aceitam `page` a partir de zero, `size` de até 100 e `sort=campo,asc` ou `sort=campo,desc`. A listagem de produtos ainda aceita `name` (trecho), `sku` (exato), `categoryId` e `active`. Nome e SKU são pesquisados sem distinção de maiúsculas. A ordenação padrão do histórico prioriza as movimentações mais recentes.

### Exemplos

No Swagger, execute `POST /api/categories` com `{"name":"Ferramentas"}`. Em seguida, use o ID retornado como `categoryId` em `POST /api/products`.

~~~json
{
  "sku": "TRN-01",
  "name": "Trena 5 m",
  "categoryId": 3,
  "costPrice": 12.50,
  "salePrice": 24.90,
  "minimumQuantity": 2,
  "initialQuantity": 8
}
~~~

Para retirar duas unidades de um produto recém-cadastrado, envie a carga abaixo para `POST /api/products/{productId}/movements`.

~~~json
{"type":"EXIT","quantity":2,"note":"Retirada para demonstração"}
~~~

Exemplo de resposta `201 Created` se o saldo anterior era 8 e o produto tinha ID 4.

~~~json
{
  "id": 5,
  "productId": 4,
  "type": "EXIT",
  "quantity": 2,
  "previousBalance": 8,
  "newBalance": 6,
  "note": "Retirada para demonstração",
  "occurredAt": "2026-12-06T19:00:00Z"
}
~~~

Use `ENTRY` ou `EXIT` com a quantidade movimentada. Em `ADJUSTMENT`, informe o novo saldo absoluto, inclusive zero. O `PUT` recebe todos os dados cadastrais e preserva o saldo. Produtos inativos continuam consultáveis e preservam seu histórico. Resumo e estoque baixo incluem somente produtos ativos.

Para consultar uma página, use `GET /api/products?name=trena&active=true&page=0&size=10&sort=name,asc`. A resposta contém `content`, `page`, `size`, `totalElements` e `totalPages`.

Erros usam `application/problem+json`. Campos inválidos recebem `400` e, quando aplicável, uma lista `errors`. Recursos inexistentes recebem `404`. Conflitos como SKU duplicado, saldo insuficiente ou movimentação em produto inativo recebem `409`.

~~~json
{
  "type": "about:blank",
  "title": "Conflict",
  "status": 409,
  "detail": "Já existe um produto com este SKU.",
  "instance": "/api/products",
  "code": "duplicate_sku"
}
~~~

## Testes

Com Java 21 e Docker em execução, rode `./mvnw verify` no Linux ou macOS ou `.\mvnw.cmd verify` no Windows. Os testes de integração constroem a imagem PostgreSQL atualizada e iniciam um banco descartável via Testcontainers. A suíte cobre persistência, concorrência, rollback, duplicidade, validação, filtros, paginação e o contrato REST. Os testes unitários usam Mockito nos repositórios.

Na verificação da versão 0.1.0, passaram 13 testes, sendo 4 unitários e 9 de integração.

## Capturas do Swagger UI

- [Estoque baixo com dados fictícios e resposta HTTP 200](docs/swagger-estoque-baixo.png)
- [Saída de estoque com resposta HTTP 201](docs/swagger-movimentacao.png)

## Segurança e limites

A API é uma demonstração local e funciona sem autenticação. **Mantenha-a fora de redes públicas até implementar autenticação e autorização.** O Compose publica a API apenas no loopback e mantém o banco na rede interna. A imagem da aplicação usa etapas distintas de build e execução e executa com usuário não-root. As credenciais vêm do ambiente, e o Git ignora o `.env`.

### Auditoria da Release v0.1.0 em 6 de dezembro de 2026

O Maven Wrapper e a imagem de compilação usam a distribuição oficial Maven 3.10.2, com verificação SHA-256. A distribuição inclui Guava 33.8.0-jre e corrige o alerta CVE-2026-102554 da antiga Guava 33.6.0. Os testes constroem o mesmo `Dockerfile.postgres` do Compose. A receita aplica as atualizações do Alpine e elimina a dependência de `gosu` iniciando o PostgreSQL como usuário `postgres`. A porta dinâmica necessária ao JDBC nos testes fica no loopback. O PostgreSQL do Compose fica sem porta publicada. [Maven 3.10.2](https://maven.apache.org/docs/3.10.2/release-notes.html) · [Alerta da Guava](https://github.com/advisories/GHSA-xxph-c9ww-hj94)

O Trivy 0.77.0 analisou as imagens Linux amd64 e o SBOM Maven, com dependências de teste incluídas. A reavaliação da antiga imagem da API confirmou 133 registros médios e 12 baixos, principalmente nos pacotes Ubuntu de criptografia, libc e bibliotecas de sistema, além de um registro médio em `pebble`. Bibliotecas de TLS e libc podem participar da execução do Java. A troca para o Temurin oficial em Alpine, com atualização dos pacotes, substituiu esses componentes e preservou o Java 21. A imagem final da API foi validada com requisições reais às 13 operações do OpenAPI.

| Escopo verificado | Críticos | Altos | Médios | Baixos |
| --- | ---: | ---: | ---: | ---: |
| 138 dependências Java declaradas no SBOM Maven | 0 | 0 | 0 | 0 |
| Imagem de execução da API | 0 | 0 | 0 | 0 |
| Imagem da etapa de compilação | 0 | 0 | 0 | 0 |
| Imagem PostgreSQL do Compose | 0 | 0 | 0 | 0 |
| Imagem PostgreSQL construída pelo Testcontainers | 0 | 0 | 0 | 0 |

O scan da imagem de compilação sinalizou três possíveis segredos de severidade alta. Os três trechos são exemplos comentados no `settings.xml` original da distribuição Maven, conferidos contra o arquivo upstream. Os alertas foram mantidos no resultado. O Trivy apontou também dois avisos baixos de ausência de `HEALTHCHECK` nos Dockerfiles. O Compose verifica o PostgreSQL com `pg_isready`, e a prontidão HTTP da API foi verificada durante a validação da Release. Um processo iniciado diretamente com `docker run` depende de uma verificação externa de prontidão.

A auditoria de licenças apontou componentes sob licenças recíprocas, alternativas e licenças de sistema que o scanner não classificou. A avaliação distingue essa classificação de vulnerabilidades. As imagens são construídas localmente e os componentes fornecidos pelas imagens-base conservam seus metadados. A Release contém o código-fonte e os avisos de terceiros mantidos no repositório.

A API recebe dados de estoque e não solicita dados pessoais. As descrições e observações aceitam texto livre e ficam armazenadas no PostgreSQL. Use dados fictícios e evite inserir informações pessoais nesses campos. Processos locais com acesso ao loopback podem chamar a API, e quem controla o Docker pode acessar os volumes e as variáveis dos containers. Logs de diagnóstico podem conter identificadores comerciais. O Git ignora o `.env`, as capturas contêm dados fictícios e a auditoria de segredos incluiu a árvore de trabalho e o histórico Git.

Para reproduzir a auditoria, use Maven Wrapper, Docker e Trivy. Em sistemas Unix, use `./mvnw` com `unzip` disponível para verificar a distribuição ZIP. No PowerShell, use `.\mvnw.cmd`. Configure o `.env` antes de executar `docker compose build`.

~~~sh
./mvnw -DincludeTestScope=true -DoutputName=inventoryapi-sbom org.cyclonedx:cyclonedx-maven-plugin:2.9.3:makeBom
trivy sbom --scanners vuln target/inventoryapi-sbom.json
docker compose build
docker build --target build -t inventoryapi-build:audit .
trivy image --scanners vuln,secret,license inventoryapi:0.1.0
trivy image --scanners vuln,secret,license inventoryapi-postgres:18.7
trivy image --scanners vuln,secret,license inventoryapi-build:audit
~~~

### Limitações

A versão 0.1.0 opera com um estoque, preços com duas casas decimais e uma moeda implícita. O resumo usa os preços atuais e representa valor potencial de venda. A desativação é definitiva pela API e mantém o saldo para consulta. Escritas diretas no banco ficam fora das regras de serviço.

## Licença e autor

O código do InventoryAPI é distribuído sob a licença [MIT](LICENSE) © 2026 Mateus Henrique Bueno de Carvalho. Os scripts do Maven Wrapper conservam a [licença Apache 2.0](LICENSES/Apache-2.0.txt) e o [aviso da ASF](LICENSES/Maven-Wrapper-NOTICE.txt). O SBOM registrou licenças declaradas para as 138 dependências, incluindo as alternativas EPL 2.0 e LGPL 2.1 do Logback e as licenças Jakarta com exceção de classpath. O build conserva os JARs de terceiros e a Release distribui os arquivos-fonte do repositório. [Licença do Logback](https://logback.qos.ch/license.html)

**Mateus Henrique Bueno de Carvalho** é estudante de Engenharia de Software na UniEVANGÉLICA. [GitHub](https://github.com/MateusBueno2034) · [Portfólio](https://mateusbueno2034.github.io/mateus-portfolio/)
