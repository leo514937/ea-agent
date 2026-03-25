import api from './axios';
import type {
  ExtractionRequest,
  ExtractionTaskStartResponse,
  ExtractionStreamFinalEvent,
  ExtractionRecord,
  ExtractionRecordSummary,
  RagSearchRequest,
  RagSearchResponse,
  ChunkIndexRequest,
  ArbitratorQueryRequest,
  GraphResponse,
  PhysicsCheckRequest,
  PhysicsCheckResponse,
  ReviewPendingResponse,
  QualityCheckResponse,
  RefreshRecordResponse,
  Neo4jGraphResponse,
  Neo4jNodeDetailsResponse,
} from '../types/ontology';

export const ontologyService = {
  extractSse: async (
    data: ExtractionRequest,
    callbacks: {
      onTaskStart?: (task: ExtractionTaskStartResponse) => void;
      onMessage?: (msg: string) => void;
      onFinal?: (payload: ExtractionStreamFinalEvent) => void;
      onError?: (error: Error) => void;
    }
  ) => {
    try {
      const startResponse = await api.post<ExtractionTaskStartResponse>('/ontology/extractions/start', data);
      const task = startResponse.data;
      callbacks.onTaskStart?.(task);

      const response = await fetch(`${api.defaults.baseURL}/ontology/extractions/${task.taskId}/stream`);
      if (!response.ok) {
        throw new Error(`HTTP error! status: ${response.status}`);
      }

      const reader = response.body?.getReader();
      if (!reader) {
        throw new Error('No reader available');
      }

      const decoder = new TextDecoder();
      let buffer = '';
      let currentEvent = 'message';
      let dataLines: string[] = [];
      let terminalEventReceived = false;

      const flushEvent = () => {
        const payload = dataLines.join('\n');
        if (!payload) {
          currentEvent = 'message';
          dataLines = [];
          return;
        }

        if (currentEvent === 'message') {
          callbacks.onMessage?.(payload);
        } else if (currentEvent === 'final') {
          terminalEventReceived = true;
          try {
            callbacks.onFinal?.(JSON.parse(payload) as ExtractionStreamFinalEvent);
          } catch (error) {
            callbacks.onError?.(error instanceof Error ? error : new Error('Failed to parse final payload'));
          }
        } else if (currentEvent === 'error') {
          terminalEventReceived = true;
          try {
            const parsed = JSON.parse(payload) as { message?: string };
            callbacks.onError?.(new Error(parsed.message || payload));
          } catch {
            callbacks.onError?.(new Error(payload));
          }
        } else {
          callbacks.onMessage?.(`[${currentEvent}] ${payload}`);
        }

        currentEvent = 'message';
        dataLines = [];
      };

      const processBuffer = (flushTail: boolean) => {
        const normalized = buffer.replace(/\r\n/g, '\n');
        const lines = normalized.split('\n');
        buffer = flushTail ? '' : (lines.pop() ?? '');

        for (const line of lines) {
          if (line.startsWith('event:')) {
            currentEvent = line.slice(6).trim() || 'message';
          } else if (line.startsWith('data:')) {
            dataLines.push(line.slice(5).trim());
          } else if (line.trim() === '') {
            flushEvent();
          }
        }
      };

      while (true) {
        const { value, done } = await reader.read();
        if (done) {
          break;
        }
        buffer += decoder.decode(value, { stream: true });
        processBuffer(false);
      }

      buffer += decoder.decode();
      processBuffer(true);
      flushEvent();

      if (!terminalEventReceived) {
        callbacks.onError?.(new Error('SSE stream closed before terminal event'));
      }
    } catch (error) {
      callbacks.onError?.(error instanceof Error ? error : new Error('SSE request failed'));
    }
  },

  listExtractionRecords: async (): Promise<ExtractionRecordSummary[]> => {
    const response = await api.get<ExtractionRecordSummary[]>('/ontology/extractions/records');
    return response.data;
  },

  getExtractionRecord: async (recordId: string): Promise<ExtractionRecord> => {
    const response = await api.get<ExtractionRecord>(`/ontology/extractions/records/${recordId}`);
    return response.data;
  },

  ragSearch: async (data: RagSearchRequest): Promise<RagSearchResponse> => {
    const response = await api.post<RagSearchResponse>('/ontology/rag/search', data);
    return response.data;
  },

  indexChunks: async (data: ChunkIndexRequest): Promise<void> => {
    await api.post('/ontology/chunks/index', data);
  },

  arbitratorQuery: async (data: ArbitratorQueryRequest): Promise<GraphResponse> => {
    const response = await api.post<GraphResponse>('/ontology/arbitrator/query', data);
    return response.data;
  },

  physicsCheck: async (data: PhysicsCheckRequest): Promise<PhysicsCheckResponse> => {
    const response = await api.post<PhysicsCheckResponse>('/ontology/arbitrator/physics-check', data);
    return response.data;
  },

  getPendingReviews: async (): Promise<ReviewPendingResponse> => {
    const response = await api.post<ReviewPendingResponse>('/review/pending');
    return response.data;
  },

  consistencyCheck: async (): Promise<QualityCheckResponse> => {
    const response = await api.post<QualityCheckResponse>('/quality/check');
    return response.data;
  },

  refreshRecord: async (recordId: string): Promise<RefreshRecordResponse> => {
    const response = await api.post<RefreshRecordResponse>(`/ontology/extractions/${recordId}/refresh`);
    return response.data;
  },

  generateNeo4jGraph: async (recordId: string): Promise<void> => {
    await api.post('/ontology/graphs/neo4j/generate', { recordId });
  },

  getNeo4jGraph: async (recordId: string): Promise<Neo4jGraphResponse> => {
    const response = await api.get<Neo4jGraphResponse>(`/ontology/graphs/neo4j/${recordId}`);
    return response.data;
  },

  getNeo4jNodeDetail: async (recordId: string, nodeId: string): Promise<Neo4jNodeDetailsResponse> => {
    const response = await api.get<Neo4jNodeDetailsResponse>(`/ontology/graphs/neo4j/${recordId}/nodes/${nodeId}`);
    return response.data;
  },
};
