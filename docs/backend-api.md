# Backend API

## Base URL

- `http://{host}:8123/api`
- Content type: `application/json`
- SSE stream: `text/event-stream`

## Extraction Flow

### Start task

- `POST /ontology/extractions/start`

Request:

```json
{
  "content": "System shall support autonomous mission planning.",
  "documentId": "doc-001",
  "params": {}
}
```

Response:

```json
{
  "taskId": "task-123",
  "recordId": "record-123"
}
```

### Stream task progress

- `GET /ontology/extractions/{taskId}/stream`

SSE events:

- `message`
- `stage`
- `final`
- `error`

`final` example:

```json
{
  "taskId": "task-123",
  "recordId": "record-123",
  "response": {
    "nodes": [],
    "edges": [],
    "arbitration": {},
    "raw": {}
  },
  "layers": {
    "L0": [],
    "L1": [],
    "L2": [],
    "L3": []
  },
  "interLevelEdges": [],
  "intraLevelEdges": []
}
```

### Stop task

- `POST /ontology/extractions/{taskId}/stop`

### Refresh existing record

- `POST /ontology/extractions/{recordId}/refresh`

### Record APIs

- `GET /ontology/extractions/records`
- `GET /ontology/extractions/records/{recordId}`
- `DELETE /ontology/extractions/records/{recordId}`

## Neo4j APIs

### Generate graph

- `POST /ontology/graphs/neo4j/generate`

Request:

```json
{
  "recordId": "record-123"
}
```

### Query graph

- `GET /ontology/graphs/neo4j/{recordId}`

### Query node detail

- `GET /ontology/graphs/neo4j/{recordId}/nodes/{nodeId}`

### Export GraphXR

- `GET /ontology/graphs/graphxr/{recordId}/export`

## Tool APIs

### RAG search

- `POST /ontology/rag/search`

```json
{
  "query": "mission planning",
  "topK": 6
}
```

### Chunk indexing

- `POST /ontology/chunks/index`

### Arbitrator query

- `POST /ontology/arbitrator/query`

```json
{
  "template": "TRACE",
  "params": {
    "l3Id": "l3-001"
  }
}
```

### Physics check

- `POST /ontology/arbitrator/physics-check`

```json
{
  "constraints": {
    "unit": "A",
    "value": 1.5
  }
}
```

## Review And Quality

- `POST /review/pending`
- `POST /review/diff`
- `POST /quality/check`

## Shared Response Shapes

### OntologyNode

```json
{
  "id": "node-1",
  "level": "L0",
  "labels": ["Requirement"],
  "name": "Autonomous Mission Planning",
  "attributes": {},
  "chunkId": "chunk-1"
}
```

### OntologyEdge

```json
{
  "id": "edge-1",
  "type": "CONNECTS_TO",
  "fromId": "node-1",
  "toId": "node-2",
  "properties": {}
}
```

### ExtractionResponse

```json
{
  "nodes": [],
  "edges": [],
  "arbitration": {},
  "raw": {}
}
```

## Notes

- The old `/ontology/extract` and `/ontology/extract/sse` routes are no longer valid.
- A record must be `COMPLETED` before generating a Neo4j graph.
- Neo4j write failures caused by nested `Map` values are data-shape issues, not service availability issues.
