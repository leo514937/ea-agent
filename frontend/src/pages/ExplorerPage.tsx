import React, { useCallback, useEffect, useMemo, useState } from 'react';
import ReactFlow, {
  Background,
  Controls,
  MiniMap,
  useNodesState,
  useEdgesState,
  addEdge,
  Panel,
} from 'reactflow';
import type { Connection, Edge, Node } from 'reactflow';
import 'reactflow/dist/style.css';
import { Search, RefreshCw, Info, ExternalLink, Database } from 'lucide-react';
import { useSearchParams } from 'react-router-dom';
import { ontologyService } from '../api/ontologyService';
import { getLevelStyle } from '../hooks/useOntologyStyles';
import NodeDrawer from '../components/NodeDrawer';
import type { ExtractionRecord, OntologyNode } from '../types/ontology';

const ExplorerPage: React.FC = () => {
  const [nodes, setNodes, onNodesChange] = useNodesState([]);
  const [edges, setEdges, onEdgesChange] = useEdgesState([]);
  const [loading, setLoading] = useState(false);
  const [selectedNode, setSelectedNode] = useState<OntologyNode | null>(null);
  const [searchQuery, setSearchQuery] = useState('');
  const [activeRecord, setActiveRecord] = useState<ExtractionRecord | null>(null);
  const [emptyMessage, setEmptyMessage] = useState('');
  const [searchParams] = useSearchParams();
  const recordIdParam = searchParams.get('recordId');

  const fetchLatestGraph = useCallback(async () => {
    setLoading(true);
    setEmptyMessage('');
    try {
      let targetRecordId = recordIdParam;

      if (!targetRecordId) {
        const records = await ontologyService.listExtractionRecords();
        const latestCompleted = [...records]
          .filter((record) => record.status === 'COMPLETED')
          .sort((a, b) => b.updatedAt - a.updatedAt)[0];

        if (!latestCompleted) {
          setActiveRecord(null);
          setNodes([]);
          setEdges([]);
          setEmptyMessage('暂无已完成的提取记录，请先在提取页面运行一次抽取。');
          return;
        }
        targetRecordId = latestCompleted.recordId;
      }

      const record = await ontologyService.getExtractionRecord(targetRecordId);
      setActiveRecord(record);

      const rfNodes: Node[] = record.nodes.map((node, index) => {
        const style = getLevelStyle(node.level);
        return {
          id: node.id,
          data: { label: node.name, ...node },
          position: {
            x: 500 * Math.cos((2 * Math.PI * index) / Math.max(1, record.nodes.length)) + 600,
            y: 500 * Math.sin((2 * Math.PI * index) / Math.max(1, record.nodes.length)) + 400,
          },
          style: {
            backgroundColor: style.bg,
            color: style.text,
            borderColor: style.border,
            fontSize: '10px',
            fontWeight: 'bold',
            borderRadius: '8px',
            padding: '8px 12px',
            minWidth: '100px',
            textAlign: 'center',
          },
        };
      });

      const rfEdges: Edge[] = record.edges.map((edge) => ({
        id: edge.id,
        source: edge.fromId,
        target: edge.toId,
        label: edge.type,
        style: { stroke: '#cbd5e1' },
      }));

      setNodes(rfNodes);
      setEdges(rfEdges);
    } catch (error) {
      console.error('Failed to fetch graph', error);
      setActiveRecord(null);
      setNodes([]);
      setEdges([]);
      setEmptyMessage('图谱加载失败，请确认后端服务已启动。');
    } finally {
      setLoading(false);
    }
  }, [setEdges, setNodes]);

  useEffect(() => {
    fetchLatestGraph();
  }, [fetchLatestGraph]);

  const onConnect = (params: Connection | Edge) => setEdges((eds) => addEdge(params, eds));

  const onNodeClick = async (_: React.MouseEvent, node: Node) => {
    if (!activeRecord) return;
    try {
      const detail = await ontologyService.getNeo4jNodeDetail(activeRecord.recordId, node.id);
      setSelectedNode(detail.node ?? (node.data as OntologyNode));
    } catch (error) {
      console.warn('Failed to fetch node detail from Neo4j, falling back to local data', error);
      setSelectedNode(node.data as OntologyNode);
    }
  };

  const filteredNodes = useMemo(
    () => nodes.filter((node) => {
      const label = String(node.data.label || '').toLowerCase();
      const id = node.id.toLowerCase();
      const q = searchQuery.toLowerCase();
      return label.includes(q) || id.includes(q);
    }),
    [nodes, searchQuery]
  );

  return (
    <div className="flex h-full bg-white relative">
      <div className="w-80 border-r border-slate-100 flex flex-col bg-slate-50/30">
        <div className="p-4 border-b border-slate-100 bg-white">
          <div className="relative mb-4">
            <Search size={16} className="absolute left-3 top-1/2 -translate-y-1/2 text-slate-400" />
            <input
              type="text"
              placeholder="搜索实体..."
              value={searchQuery}
              onChange={(e) => setSearchQuery(e.target.value)}
              className="w-full bg-white border border-slate-100 rounded-lg pl-9 pr-3 py-2 text-xs outline-none focus:ring-1 focus:ring-blue-100 shadow-sm transition-all"
            />
          </div>
          <div className="flex items-center justify-between text-[11px] text-slate-500 font-medium">
            <span>结果 {filteredNodes.length}</span>
            <button onClick={fetchLatestGraph} className="hover:text-blue-600 flex items-center gap-1 transition-colors">
              <RefreshCw size={12} className={loading ? 'animate-spin' : ''} />
              刷新
            </button>
          </div>
          {activeRecord && (
            <p className="mt-3 text-[10px] text-slate-400 break-all">当前记录: {activeRecord.recordId}</p>
          )}
        </div>

        <div className="flex-1 overflow-y-auto p-2 space-y-1">
          {filteredNodes.map((node) => (
            <button
              key={node.id}
              onClick={() => setSelectedNode(node.data as OntologyNode)}
              className="w-full text-left px-3 py-2.5 rounded-lg hover:bg-white hover:shadow-sm border border-transparent hover:border-slate-100 transition-all flex flex-col gap-1 group"
            >
              <div className="flex items-center justify-between">
                <span className="text-sm font-semibold text-slate-700">{String(node.data.label)}</span>
              </div>
              <div className="flex items-center gap-2">
                <span className="text-[10px] text-slate-400 font-mono tracking-tighter">{node.id}</span>
                <span className="px-1.5 py-0.5 rounded bg-slate-100 text-[8px] font-bold text-slate-500">{String((node.data as OntologyNode).level)}</span>
              </div>
            </button>
          ))}
          {!loading && filteredNodes.length === 0 && (
            <div className="px-3 py-10 text-xs text-slate-300 text-center">{emptyMessage || '没有匹配的节点。'}</div>
          )}
        </div>
      </div>

      <div className="flex-1 relative bg-white overflow-hidden">
        <ReactFlow
          nodes={nodes}
          edges={edges}
          onNodesChange={onNodesChange}
          onEdgesChange={onEdgesChange}
          onConnect={onConnect}
          onNodeClick={onNodeClick}
          fitView
        >
          <Background color="#f8fafc" gap={20} />
          <Controls showInteractive={false} className="bg-white border-slate-100" />
          <MiniMap
            nodeStrokeColor="#e2e8f0"
            nodeColor="#f8fafc"
            className="bg-white border border-slate-100 rounded-lg shadow-sm"
          />
          <Panel position="top-right">
            <div className="flex flex-col gap-2">
              <div className="bg-white/90 backdrop-blur shadow-sm border border-slate-100 px-4 py-2 rounded-xl flex items-center gap-2">
                <div className="w-2 h-2 rounded-full bg-green-500 animate-pulse"></div>
                <span className="text-xs font-medium text-slate-700 uppercase tracking-widest">Record Graph</span>
              </div>
              <a 
                href="http://localhost:7474" 
                target="_blank" 
                rel="noreferrer"
                className="bg-slate-900/90 backdrop-blur text-white shadow-lg border border-slate-700 px-4 py-2 rounded-xl flex items-center gap-2 hover:bg-slate-800 transition-all group"
              >
                <Database size={12} className="text-blue-400" />
                <span className="text-[10px] font-bold uppercase">Neo4j Browser</span>
                <ExternalLink size={10} className="text-slate-500 group-hover:text-white" />
              </a>
            </div>
          </Panel>
        </ReactFlow>
      </div>

      <NodeDrawer node={selectedNode} onClose={() => setSelectedNode(null)} />

      {!selectedNode && nodes.length > 0 && (
        <div className="absolute bottom-10 right-10 z-10 pointer-events-none animate-bounce">
          <div className="bg-slate-800 text-white text-[10px] font-medium px-4 py-2 rounded-full shadow-2xl flex items-center gap-2">
            <Info size={12} />
            点击节点查看属性
          </div>
        </div>
      )}
    </div>
  );
};

export default ExplorerPage;
