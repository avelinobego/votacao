# 🗳️ API de Votação Cooperativa

API REST + **Server-Driven UI (SDUI)** para gerenciamento de sessões de votação em assembleias cooperativas.

---

## 📐 Decisões de design

| Decisão | Motivo |
|---|---|
| **Java 25 + Records** | Imutabilidade nos DTOs, código conciso sem boilerplate |
| **Spring Boot 3.5** | ProblemDetail nativo (RFC 7807), suporte a records JPA |
| **H2** | Roda sem dependências externas no desenvolvimento |
| **Flyway** | Migrações versionadas, schema nunca se perde no restart |
| **SDUI separado do domínio** | `/telas/**` retorna descrições de tela; `/pautas/**` retorna recursos |
| **Versionamento por URL** | `/api/v1/...` — simples, compatível com proxies e caches |
| **ProblemDetail (RFC 7807)** | Formato de erro padronizado para clientes mobile |

---

## 🚀 Executando a aplicação

### Opção 1 — Apenas Java

```bash
./mvnw spring-boot:run
```

Acesse: http://localhost:8080/swagger-ui.html  
H2 Console: http://localhost:8080/h2-console (JDBC URL: `jdbc:h2:mem:votacaodb`, User: `sa`, Senha: vazia)

---

### Opção 2 — Docker Compose

```bash
docker compose up --build
```

---

## 🧪 Testes

```bash
./mvnw test
```

Cobertura: unitários (Service, Client) + integração (Controllers + SDUI completo).

---

## 📋 API REST de domínio

```
POST   /api/v1/pautas                      → Cadastrar pauta
GET    /api/v1/pautas                      → Listar pautas (paginado)
GET    /api/v1/pautas/{id}                 → Buscar pauta
POST   /api/v1/pautas/{id}/sessao          → Abrir sessão (duracaoMinutos opcional, padrão 1)
GET    /api/v1/pautas/{id}/sessao          → Consultar status da sessão
POST   /api/v1/pautas/{id}/votos           → Registrar voto (Sim/Não)
GET    /api/v1/pautas/{id}/resultado       → Resultado da votação
```

---

## 📱 Server-Driven UI (SDUI)

Endpoints que retornam **descrições de tela** para o app mobile.
O app nunca precisa conhecer regras de negócio — o servidor decide o que renderizar.

```
GET  /api/v1/telas/pautas                  → Tela SELECAO com lista de pautas
GET  /api/v1/telas/pautas/{id}             → Tela FORMULARIO adaptada ao estado da sessão
GET  /api/v1/telas/pautas/{id}/resultado   → Tela FORMULARIO display-only com resultado
```

### Tipos de tela

**`SELECAO`** — lista de itens clicáveis. Ao tocar, o app faz:
```
POST {item.url}   body: {item.body}
```

**`FORMULARIO`** — campos + botões. Ao clicar um botão, o app faz **merge**:
```
POST {botao.url}
body: { ...botao.body, campo1Id: valor1, campo2Id: valor2, ... }
         ^body fixo^    ^campos com obrigatorio=true, preenchidos pelo usuário^
```

### Atributos do campo

| Atributo | Quando presente | Significado |
|---|---|---|
| `obrigatorio: true` | campos de entrada | Input editável; valor incluído no body do POST via merge |
| `obrigatorio: false` | campos de exibição | Label somente-leitura; **não** incluído no POST |
| `opcoes: [...]` | tipo `SELECAO` | Opções do dropdown |
| `valor: ...` | display-only | Valor pré-preenchido exibido pelo app |

### Máquina de estados da tela de votação

```
GET /telas/pautas/{id}

  Estado               Campos                        Botões
  ─────────────────    ──────────────────────────    ──────────────────────────────────
  Sem sessão           status (display-only)         [Abrir sessão de votação]
                       duracaoMinutos (editável)      [Voltar para lista]

  Sessão aberta        associadoId (editável)         [Votar] → POST /pautas/{id}/votos
                       resposta (SELECAO editável)    [Ver Resultado]

  Sessão encerrada     status (display-only)          [Ver Resultado]
                       encerramento (display-only)    [Voltar para lista]
```

### Exemplo: fluxo completo via SDUI

```bash
# 1. Listar pautas
curl http://localhost:8080/api/v1/telas/pautas | jq .

# 2. Ver tela de votação (sem sessão ainda)
curl http://localhost:8080/api/v1/telas/pautas/1 | jq .
# → campos: status + duracaoMinutos | botão: Abrir sessão

# 3. Abrir sessão (simulando o POST que o app faria ao clicar o botão + preencher duracaoMinutos)
curl -X POST http://localhost:8080/api/v1/pautas/1/sessao \
  -H "Content-Type: application/json" \
  -d '{"duracaoMinutos": 5}'

# 4. Ver tela de votação (sessão aberta)
curl http://localhost:8080/api/v1/telas/pautas/1 | jq .
# → campos: associadoId + resposta | botão Votar com body fixo {pautaId:1}

# 5. Votar (simulando o merge: body fixo + campos preenchidos)
curl -X POST http://localhost:8080/api/v1/pautas/1/votos \
  -H "Content-Type: application/json" \
  -d '{"pautaId": 1, "associadoId": "52998224725", "resposta": "Sim"}'

# 6. Ver resultado
curl http://localhost:8080/api/v1/telas/pautas/1/resultado | jq .
# → campos display-only: resultado, totalVotos, votosSim, votosNao
```

---

## 🎁 Tarefas Bônus implementadas

### Bônus 1 — Validação de CPF (Fake Client)

`CpfValidationClient` valida matematicamente os dígitos verificadores do CPF:
- CPF com dígitos inválidos → `RegraDeNegocioException` (equivalente ao HTTP 404 externo)
- CPF válido → retorna aleatoriamente `ABLE_TO_VOTE` ou `UNABLE_TO_VOTE`
- Aceita CPF formatado (com pontos e traço) ou apenas dígitos

### Bônus 2 — Performance

- Índice em `voto(sessao_id)` e constraint única `(sessao_id, associado_id)` no banco
- Paginação nas listagens — sem full table scan
- `@Transactional(readOnly = true)` em todas as queries de leitura

### Bônus 3 — Versionamento da API

Estratégia: **versionamento por URL** (`/api/v1/`, `/api/v2/`).

- Explícito, testável, compatível com gateways e caches
- O prefixo é configurável via `api.prefix` em `application.properties` ou variável de ambiente
- Nova versão = novo controller + novo prefixo; a v1 continua funcionando intacta

---

## 🌐 Documentação

Swagger UI: http://localhost:8080/swagger-ui.html  
OpenAPI JSON: http://localhost:8080/api-docs
