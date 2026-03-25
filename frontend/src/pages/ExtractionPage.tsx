import React, { useState, useEffect } from 'react';
import ReactFlow, {
  Background,
  Controls,
  MiniMap,
  useNodesState,
  useEdgesState,
  addEdge,
} from 'reactflow';
import type { Connection, Edge } from 'reactflow';
import 'reactflow/dist/style.css';
import { Play, Eraser, Loader2 } from 'lucide-react';
import { useOntologyExtraction } from '../hooks/useOntologyExtraction';
import { clsx } from 'clsx';

const ExtractionPage: React.FC = () => {
  const [content, setContent] = useState('');
  const {
    nodes: initialNodes,
    edges: initialEdges,
    logs,
    isExtracting,
    startExtraction,
    clear,
  } = useOntologyExtraction();

  const [nodes, setNodes, onNodesChange] = useNodesState([]);
  const [edges, setEdges, onEdgesChange] = useEdgesState([]);

  useEffect(() => {
    setNodes(initialNodes);
    setEdges(initialEdges);
  }, [initialNodes, initialEdges, setNodes, setEdges]);

  const onConnect = (params: Connection | Edge) => setEdges((eds) => addEdge(params, eds));

  const handleExtract = () => {
    if (!content.trim()) return;
    startExtraction({ content });
  };

  return (
    <div className="flex flex-col h-full bg-white">
      <div className="h-14 border-b border-slate-100 flex items-center justify-between px-6 bg-white shrink-0">
        <div className="flex items-center gap-4">
          <span className="text-sm font-medium text-slate-700">内容建模</span>
          <div className="h-4 w-[1px] bg-slate-100"></div>
          <p className="text-xs text-slate-400">输入非结构化文本，自动提取本体节点与关系</p>
        </div>

        <div className="flex items-center gap-2">
          <button
            onClick={clear}
            className="flex items-center gap-2 px-3 py-1.5 text-xs text-slate-500 hover:text-slate-800 transition-colors"
          >
            <Eraser size={14} />
            清空
          </button>
          <button
            onClick={handleExtract}
            disabled={isExtracting || !content.trim()}
            className={clsx(
              'flex items-center gap-2 px-4 py-1.5 text-xs font-medium rounded-lg transition-all',
              isExtracting
                ? 'bg-slate-50 text-slate-400 cursor-not-allowed'
                : 'bg-blue-600 text-white hover:bg-blue-700 shadow-sm hover:shadow-md'
            )}
          >
            {isExtracting ? <Loader2 size={14} className="animate-spin" /> : <Play size={14} />}
            开始提取
          </button>
        </div>
      </div>

      <div className="flex-1 flex min-h-0">
        <div className="w-[450px] border-r border-slate-100 flex flex-col bg-[#fafafa]">
          <div className="flex-1 p-6 flex flex-col">
            <div className="flex items-center justify-between mb-3">
              <span className="text-xs font-semibold text-slate-500 uppercase tracking-wider">原始文本内容</span>
              <span className="text-[10px] text-slate-400">{content.length} 字符</span>
            </div>
            <textarea
              value={content}
              onChange={(e) => setContent(e.target.value)}
              placeholder="请粘贴或输入需要提取本体的文本内容..."
              className="flex-1 w-full bg-white border border-slate-100 rounded-xl p-4 text-sm leading-relaxed resize-none outline-none focus:ring-2 focus:ring-blue-100 focus:border-blue-300 transition-all shadow-sm"
            />
          </div>

          <div className="h-64 border-t border-slate-100 bg-white p-4 overflow-hidden flex flex-col">
            <div className="flex items-center justify-between mb-2">
              <span className="text-xs font-semibold text-slate-500 uppercase tracking-wider">执行状态 & 日志</span>
              {isExtracting && (
                <div className="flex items-center gap-2">
                  <div className="w-24 h-1.5 bg-slate-100 rounded-full overflow-hidden">
                    <div 
                      className="h-full bg-blue-500 transition-all duration-500" 
                      style={{ width: `${Math.min(100, (logs.length * 5))}%` }}
                    ></div>
                  </div>
                  <span className="text-[10px] font-mono text-blue-600">{Math.min(99, logs.length * 5)}%</span>
                </div>
              )}
            </div>
            <div className="flex-1 overflow-y-auto font-mono text-[10px] space-y-1 text-slate-500 bg-slate-50/50 p-2 rounded-lg">
              {logs.length === 0 ? (
                <p className="text-slate-300 italic">等待任务启动...</p>
              ) : (
                logs.map((log, idx) => (
                  <div key={idx} className="flex gap-2">
                    <span className="text-blue-400 shrink-0 select-none">›</span>
                    <span className={clsx(log.includes('ERROR') && 'text-red-500', log.includes('completed') && 'text-green-600 font-bold')}>
                      {log}
                    </span>
                  </div>
                ))
              )}
            </div>
          </div>
        </div>

        <div className="flex-1 relative bg-white overflow-hidden">
          <div className="absolute top-4 left-4 z-10">
            <div className="bg-white/80 backdrop-blur-sm border border-slate-100 px-3 py-1.5 rounded-full shadow-sm text-[10px] font-medium text-slate-600">
              可视化本体图谱 ({nodes.length} 节点)
            </div>
          </div>
          <ReactFlow
            nodes={nodes}
            edges={edges}
            onNodesChange={onNodesChange}
            onEdgesChange={onEdgesChange}
            onConnect={onConnect}
            fitView
          >
            <Background color="#f1f5f9" gap={20} />
            <Controls showInteractive={false} className="bg-white border-slate-100" />
            <MiniMap
              nodeStrokeColor="#cbd5e1"
              nodeColor="#f8fafc"
              className="bg-white border border-slate-100 rounded-lg shadow-sm"
            />
          </ReactFlow>
        </div>
      </div>
    </div>
  );
};

export default ExtractionPage;
