import { useState, useCallback } from 'react';
import type { Node, Edge } from 'reactflow';
import { ontologyService } from '../api/ontologyService';
import { getLevelStyle } from './useOntologyStyles';
import type { ExtractionRequest, ExtractionStreamFinalEvent, ExtractionStageInfo } from '../types/ontology';

export function useOntologyExtraction() {
  const [nodes, setNodes] = useState<Node[]>([]);
  const [edges, setEdges] = useState<Edge[]>([]);
  const [logs, setLogs] = useState<string[]>([]);
  const [isExtracting, setIsExtracting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [recordId, setRecordId] = useState<string | null>(null);

  const clear = useCallback(() => {
    setNodes([]);
    setEdges([]);
    setLogs([]);
    setError(null);
    setRecordId(null);
  }, []);

  const [stages] = useState<ExtractionStageInfo[]>([]);

  const applyFinalPayload = (payload: ExtractionStreamFinalEvent) => {
    const response = payload.response;

    const rfNodes: Node[] = response.nodes.map((node, index) => {
      const style = getLevelStyle(node.level);
      return {
        id: node.id,
        data: { label: node.name, ...node },
        position: { x: (index % 5) * 220, y: Math.floor(index / 5) * 120 },
        style: {
          backgroundColor: style.darkBg,
          color: style.darkText,
          borderColor: style.darkBorder,
          fontSize: '10px',
          fontWeight: 'bold',
          borderRadius: '8px',
          padding: '8px 12px',
          minWidth: '100px',
          textAlign: 'center',
        },
      };
    });

    const rfEdges: Edge[] = response.edges.map((edge) => ({
      id: edge.id,
      source: edge.fromId,
      target: edge.toId,
      label: edge.type,
      animated: true,
      style: { stroke: '#94a3b8' },
      labelStyle: { fontSize: '8px', fill: '#64748b' },
    }));

    setRecordId(payload.recordId);
    setNodes(rfNodes);
    setEdges(rfEdges);
    setLogs((prev) => [...prev, 'Extraction completed.']);
  };

  const startExtraction = useCallback(async (request: ExtractionRequest) => {
    setIsExtracting(true);
    clear();

    const normalizedRequest: ExtractionRequest = {
      ...request,
      params: request.params ?? {},
    };

    ontologyService.extractSse(normalizedRequest, {
      onTaskStart: (task) => {
        setRecordId(task.recordId);
        setLogs((prev) => [...prev, `Task created: ${task.taskId}`]);
      },
      onMessage: (msg) => {
        setLogs((prev) => [...prev, msg]);
      },
      onFinal: (payload) => {
        setIsExtracting(false);
        applyFinalPayload(payload);
      },
      onError: (err) => {
        setIsExtracting(false);
        setError(err.message || 'Extraction failed.');
        setLogs((prev) => [...prev, `[ERROR] ${err.message}`]);
      },
    });
  }, [clear]);

  return {
    nodes,
    edges,
    logs,
    isExtracting,
    error,
    recordId,
    stages,
    startExtraction,
    clear,
    setNodes,
    setEdges,
  };
}
