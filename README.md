# Ontology Workspace

A lightweight ontology extraction workspace built with Spring Boot, FastAPI, React, and Neo4j.

## Services

- Neo4j: `http://127.0.0.1:7474`, Bolt `bolt://127.0.0.1:7687`
- Python sidecar: `http://127.0.0.1:8128`
- Backend API: `http://127.0.0.1:8123/api`
- Frontend: `http://127.0.0.1:5173`

## Start Order

1. Neo4j
2. Python sidecar
3. Backend
4. Frontend

## Quick Start

### 0. Required API Key

Extraction requires an OpenAI-compatible API key. Set it before starting the backend and sidecar:

```powershell
$env:OPENAI_API_KEY = "your-api-key"
```

Optional if you use a compatible gateway:

```powershell
$env:OPENAI_BASE_URL = "https://api.openai.com/v1"
```

### 1. Neo4j

Use the direct Java entrypoint. It is more reliable here than `neo4j.bat`.

```powershell
cd D:\javacode\ea-ai-agent
powershell -NoProfile -ExecutionPolicy Bypass -File tools\neo4j\start-neo4j-console.ps1 -Neo4jHome "D:\software\neo4j"
```

See [tools/neo4j/README.md](/D:/javacode/ea-ai-agent/tools/neo4j/README.md).

### 2. Python sidecar

```powershell
cd D:\javacode\ea-ai-agent\services\ontology-langgraph
uvicorn app:app --host 0.0.0.0 --port 8128
```

Health check:

```text
http://127.0.0.1:8128/health
```

### 3. Backend

```powershell
cd D:\javacode\ea-ai-agent
mvn -q -DskipTests spring-boot:run
```

OpenAPI:

```text
http://127.0.0.1:8123/api/v3/api-docs
```

### 4. Frontend

```powershell
cd D:\javacode\ea-ai-agent\frontend
npm install
npm run dev
```

## API Docs

- Frontend guide: [docs/frontend-api.md](/D:/javacode/ea-ai-agent/docs/frontend-api.md)
- Backend API: [docs/backend-api.md](/D:/javacode/ea-ai-agent/docs/backend-api.md)

## Runtime Config

Important backend defaults from [application.yml](/D:/javacode/ea-ai-agent/src/main/resources/application.yml):

```yaml
server:
  port: 8123
  servlet:
    context-path: /api

ontology:
  extraction:
    sidecar-base-url: http://localhost:8128

openai:
  base-url: https://api.openai.com/v1
  l3l2-model: gpt-4.1-mini
  l1l0-model: gpt-4.1-mini
  embedding-model: text-embedding-3-small

neo4j:
  uri: bolt://localhost:7687
  username: neo4j
  password: 12345678
```

## Notes

- The extraction flow is task-based: start task first, then consume SSE stream.
- The frontend should use `/ontology/extractions/*`, not the removed `/ontology/extract*` routes.
- If Neo4j graph generation fails with `Property values can only be of primitive types or arrays thereof`, the issue is in graph property shape, not in connectivity.
