export type OntologyLevel = 'L0' | 'L1' | 'L2' | 'L3';

export interface OntologyNode {
  id: string;
  level: OntologyLevel;
  labels: string[];
  name: string;
  attributes: Record<string, any>;
  chunkId?: string;
}

export interface OntologyEdge {
  id: string;
  type: string;
  fromId: string;
  toId: string;
  properties: Record<string, any>;
}

export interface Chunk {
  id: string;
  text: string;
  metadata: Record<string, any>;
}

export interface GraphResponse {
  nodes: OntologyNode[];
  edges: OntologyEdge[];
}

export interface ExtractionRequest {
  content: string;
  documentId?: string;
  params?: Record<string, any>;
}

export interface ExtractionResponse {
  nodes: OntologyNode[];
  edges: OntologyEdge[];
  arbitration: Record<string, any>;
  raw: Record<string, any>;
}

export interface ExtractionTaskStartResponse {
  taskId: string;
  recordId: string;
}

export interface ExtractionStreamFinalEvent {
  taskId: string;
  recordId: string;
  response: ExtractionResponse;
  layers: Record<string, OntologyNode[]>;
  interLevelEdges: OntologyEdge[];
  intraLevelEdges: OntologyEdge[];
}

export interface ExtractionRecordSummary {
  recordId: string;
  taskId: string;
  parentRecordId?: string | null;
  documentId?: string | null;
  status: 'PENDING' | 'RUNNING' | 'COMPLETED' | 'FAILED' | 'CANCELLED';
  createdAt: number;
  updatedAt: number;
  nodeCount: number;
  edgeCount: number;
  errorMessage?: string | null;
}

export interface ExtractionRecord extends ExtractionRecordSummary {
  content: string;
  params: Record<string, any>;
  stageResults: Record<string, any>;
  nodes: OntologyNode[];
  edges: OntologyEdge[];
  arbitration: Record<string, any>;
  raw: Record<string, any>;
  layers: Record<string, OntologyNode[]>;
  interLevelEdges: OntologyEdge[];
  intraLevelEdges: OntologyEdge[];
}

export interface RagSearchRequest {
  query: string;
  topK?: number;
}

export interface RagSearchResponse {
  chunks: Chunk[];
}

export interface ChunkIndexRequest {
  chunks: Chunk[];
}

export interface ArbitratorQueryRequest {
  template: 'L3_CONNECTS' | 'TRACE' | string;
  params?: Record<string, any>;
}

export interface PhysicsCheckRequest {
  constraints: Record<string, any>;
}

export interface PhysicsCheckResponse {
  passed: boolean;
  issues: string[];
}

export interface ReviewPendingResponse {
  items: any[];
  message: string;
}

export interface ReviewDiffResponse {
  diff: any[];
  message: string;
}

export interface QualityCheckResponse {
  passed: boolean;
  issues: string[];
}

export interface ExtractionStageInfo {
  stage: string;
  status: 'PENDING' | 'RUNNING' | 'COMPLETED' | 'FAILED';
  message: string;
  progress: number; // 0-100
}

export interface Neo4jNodeDetailRequest {
  recordId: string;
  nodeId: string;
}

export interface RefreshRecordResponse {
  recordId: string;
  status: string;
}

export interface Neo4jGraphResponse extends GraphResponse {
  recordId: string;
}

export interface Neo4jNodeDetailsResponse {
  node: OntologyNode;
  incomingEdges: OntologyEdge[];
  outgoingEdges: OntologyEdge[];
}
