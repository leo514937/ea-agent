# Neo4j Quick Start

Use Neo4j at `D:\software\neo4j`.

Install Neo4j separately, then use the scripts in this folder for password setup, startup, and local verification.

## One-Time Setup

### 1. Install Neo4j

Install or extract Neo4j so that the final home directory is:

```text
D:\software\neo4j
```

### 2. Set initial password

Only do this before first startup.

```powershell
cd D:\javacode\ea-ai-agent
powershell -NoProfile -ExecutionPolicy Bypass -File tools\neo4j\set-neo4j-initial-password.ps1 -Neo4jHome "D:\software\neo4j"
```

Default credentials used by this project:

```text
neo4j / 12345678
```

## Daily Start

Use the direct Java entrypoint. It is more reliable here than `neo4j.bat`.

```powershell
cd D:\javacode\ea-ai-agent
powershell -NoProfile -ExecutionPolicy Bypass -File tools\neo4j\start-neo4j-console.ps1 -Neo4jHome "D:\software\neo4j"
```

## Health Check

```powershell
cd D:\javacode\ea-ai-agent
powershell -NoProfile -ExecutionPolicy Bypass -File tools\neo4j\check-neo4j-local.ps1
```

Optional graph generation verification:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File tools\neo4j\check-neo4j-local.ps1 -RecordId record-xxxx
```

## Addresses

- Browser: `http://127.0.0.1:7474`
- Bolt: `bolt://127.0.0.1:7687`

## Backend Defaults

```yaml
neo4j:
  uri: bolt://localhost:7687
  username: neo4j
  password: 12345678
```
