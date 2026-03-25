# Frontend API Guide

## Base Info

- Base URL: `http://{host}:8123/api`
- Content type: `application/json`
- SSE stream content type: `text/event-stream`
- Default local addresses:
  - Backend: `http://127.0.0.1:8123/api`
  - Sidecar health: `http://127.0.0.1:8128/health`
  - Neo4j Browser: `http://127.0.0.1:7474`

## Quick Start

The extraction flow is task-based now.

1. Call `POST /ontology/extractions/start` to create a task.
2. Read `taskId` and `recordId` from the response.
3. Open `GET /ontology/extractions/{taskId}/stream` as SSE.
4. Wait for `final` or `error`.
5. Use `recordId` for history, refresh, and Neo4j graph generation.

## Extraction APIs

### Start Extraction

- Method: `POST`
- Path: `/ontology/extractions/start`

Request:

```json
{
  "content": "System shall support autonomous mission planning.",
  "documentId": "doc-001",
  "params": {
    "openaiApiKey": "optional",
    "openaiBaseUrl": "optional",
    "runtimeConfig": {
      "l3l2Model": "optional",
      "l1l0Model": "optional"
    }
  }
}
```

Response:

```json
{
  "taskId": "task-123",
  "recordId": "record-123"
}
```

Notes:

- `content` must be non-empty.
- `params` is optional and defaults to `{}`.

### Stream Extraction Progress

- Method: `GET`
- Path: `/ontology/extractions/{taskId}/stream`
- Response type: `text/event-stream`

Supported SSE events:

- `message`: plain text progress log
- `stage`: stage payload from sidecar
- `final`: terminal success payload
- `error`: terminal failure payload

Example stream:

```text
event: message
data: Extraction task started

event: stage
data: {"stage":"L3_L2","payload":{"items":[]}}

event: final
data: {"taskId":"task-123","recordId":"record-123","response":{"nodes":[],"edges":[],"arbitration":{},"raw":{}},"layers":{"L0":[],"L1":[],"L2":[],"L3":[]},"interLevelEdges":[],"intraLevelEdges":[]}
```

`final` payload shape:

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

`error` payload example:

```json
{
  "message": "OPENAI_API_KEY is missing or blank",
  "taskId": "task-123",
  "recordId": "record-123"
}
```

### Stop Extraction

- Method: `POST`
- Path: `/ontology/extractions/{taskId}/stop`

Response:

```json
{
  "taskId": "task-123",
  "status": "CANCELLED",
  "message": "Task cancelled"
}
```

Possible `status` values:

- `CANCELLED`
- `IGNORED`
- `NOT_FOUND`

### Refresh a Record

- Method: `POST`
- Path: `/ontology/extractions/{recordId}/refresh`

Response:

```json
{
  "taskId": "task-456",
  "recordId": "record-456"
}
```

Use this to rerun extraction from a previous record's saved content.

### List Extraction Records

- Method: `GET`
- Path: `/ontology/extractions/records`

Response:

```json
[
  {
    "recordId": "record-123",
    "taskId": "task-123",
    "parentRecordId": null,
    "documentId": "doc-001",
    "status": "COMPLETED",
    "createdAt": 1742170000000,
    "updatedAt": 1742170010000,
    "nodeCount": 12,
    "edgeCount": 18,
    "errorMessage": null
  }
]
```

### Get Record Detail

- Method: `GET`
- Path: `/ontology/extractions/records/{recordId}`

Response:

```json
{
  "recordId": "record-123",
  "taskId": "task-123",
  "parentRecordId": null,
  "content": "System shall support autonomous mission planning.",
  "documentId": "doc-001",
  "params": {},
  "status": "COMPLETED",
  "createdAt": 1742170000000,
  "updatedAt": 1742170010000,
  "errorMessage": null,
  "stageResults": {},
  "nodes": [],
  "edges": [],
  "arbitration": {},
  "raw": {},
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

### Delete Record

- Method: `DELETE`
- Path: `/ontology/extractions/records/{recordId}`

Response:

```json
{
  "recordId": "record-123",
  "deleted": true
}
```

## Neo4j Graph APIs

### Generate Neo4j Graph from Record

- Method: `POST`
- Path: `/ontology/graphs/neo4j/generate`

Request:

```json
{
  "recordId": "record-123"
}
```

Response:

```json
{
  "recordId": "record-123",
  "generated": true,
  "nodeCount": 12,
  "edgeCount": 18
}
```

Notes:

- The record must exist.
- The record status must be `COMPLETED`.

### Query Neo4j Graph by Record

- Method: `GET`
- Path: `/ontology/graphs/neo4j/{recordId}`

Response:

```json
{
  "nodes": [],
  "edges": []
}
```

### Query Node Detail in Neo4j Graph

- Method: `GET`
- Path: `/ontology/graphs/neo4j/{recordId}/nodes/{nodeId}`

Response:

```json
{
  "node": {
    "id": "n-1",
    "level": "L2",
    "labels": ["Function"],
    "name": "Mission Planner",
    "attributes": {},
    "chunkId": "chunk-1"
  },
  "incomingEdges": [],
  "outgoingEdges": []
}
```

### Export GraphXR Data

- Method: `GET`
- Path: `/ontology/graphs/graphxr/{recordId}/export`

Response:

```json
{
  "recordId": "record-123",
  "nodes": [],
  "edges": []
}
```

## Tool APIs

### RAG Search

- Method: `POST`
- Path: `/ontology/rag/search`

Request:

```json
{
  "query": "mission planning",
  "topK": 6
}
```

Response:

```json
{
  "chunks": [
    {
      "id": "chunk-1",
      "text": "Mission planning module ...",
      "metadata": {}
    }
  ]
}
```

### Index Chunks

- Method: `POST`
- Path: `/ontology/chunks/index`

Request:

```json
{
  "chunks": [
    {
      "id": "chunk-1",
      "text": "Mission planning module ...",
      "metadata": {}
    }
  ]
}
```

Response:

- `200 OK`
- Empty body

### Arbitrator Query

- Method: `POST`
- Path: `/ontology/arbitrator/query`

Request:

```json
{
  "template": "TRACE",
  "params": {
    "l3Id": "l3-001"
  }
}
```

Response:

```json
{
  "nodes": [],
  "edges": []
}
```

Known templates:

- `L3_CONNECTS`
- `TRACE`

Other template values currently return the full in-memory graph.

### Physics Check

- Method: `POST`
- Path: `/ontology/arbitrator/physics-check`

Request:

```json
{
  "constraints": {
    "unit": "A",
    "value": 1.5
  }
}
```

Response:

```json
{
  "passed": true,
  "issues": []
}
```

## Review APIs

### Pending Review List

- Method: `POST`
- Path: `/review/pending`

Response:

```json
{
  "items": [],
  "message": "暂无评审数据"
}
```

### Diff Result

- Method: `POST`
- Path: `/review/diff`

Response:

```json
{
  "diff": [],
  "message": "暂无差分数据"
}
```

## Quality API

### Consistency Check

- Method: `POST`
- Path: `/quality/check`

Response:

```json
{
  "passed": true,
  "issues": []
}
```

## Shared Types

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

### Chunk

```json
{
  "id": "chunk-1",
  "text": "Mission planning module ...",
  "metadata": {}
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

### GraphResponse

```json
{
  "nodes": [],
  "edges": []
}
```

## Frontend Integration Notes

- Do not call the old endpoints `/ontology/extract` or `/ontology/extract/sse`. The current backend uses task APIs under `/ontology/extractions/*`.
- The frontend should treat extraction as an async workflow, not a single blocking request.
- On success, prefer reading graph data from the `final.response` object first.
- Use `recordId` as the stable id for history, refresh, and Neo4j graph generation.
- A `404` during extraction usually means the frontend is still pointing to the old extraction routes.
