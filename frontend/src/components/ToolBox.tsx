import React, { useState } from 'react';
import {
  ChevronRight,
  ChevronLeft,
  Search,
  Database,
  ShieldCheck,
  Send,
  Loader2,
  X,
} from 'lucide-react';
import { clsx } from 'clsx';
import { ontologyService } from '../api/ontologyService';

const ToolBox: React.FC = () => {
  const [isOpen, setIsOpen] = useState(false);
  const [activeTab, setActiveTab] = useState<'rag' | 'cypher' | 'physics'>('rag');
  const [query, setQuery] = useState('');
  const [loading, setLoading] = useState(false);
  const [results, setResults] = useState<any>(null);

  const handleAction = async () => {
    if (!query.trim()) return;
    setLoading(true);
    setResults(null);
    try {
      if (activeTab === 'rag') {
        const res = await ontologyService.ragSearch({ query });
        setResults(res);
      } else if (activeTab === 'cypher') {
        const res = await ontologyService.arbitratorQuery({
          template: 'CUSTOM_CYPHER',
          params: { cypher: query },
        });
        setResults(res);
      }
    } catch (e) {
      console.error(e);
      setResults({ error: '请求执行失败，请检查后端服务。' });
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="fixed right-0 top-16 bottom-0 z-40 pointer-events-none">
      <div
        className={clsx(
          'h-full w-80 bg-white border-l border-slate-100 shadow-2xl transition-all duration-300 ease-in-out pointer-events-auto relative',
          isOpen ? 'translate-x-0' : 'translate-x-full'
        )}
      >
        <div className="absolute left-0 top-1/2 -translate-x-full -translate-y-1/2">
          <button
            onClick={() => setIsOpen(!isOpen)}
            className="p-2 bg-white border border-slate-100 border-r-0 rounded-l-xl shadow-[-4px_0_12px_rgba(0,0,0,0.05)] text-slate-400 hover:text-blue-600 transition-all hover:pl-3"
          >
            {isOpen ? <ChevronRight size={20} /> : <ChevronLeft size={20} />}
          </button>
        </div>

        <div className="flex border-b border-slate-50">
          <button
            onClick={() => setActiveTab('rag')}
            className={clsx(
              'flex-1 py-4 text-[10px] font-bold uppercase tracking-widest transition-all border-b-2',
              activeTab === 'rag' ? 'border-blue-500 text-blue-600' : 'border-transparent text-slate-400 hover:text-slate-600'
            )}
          >
            RAG 检索
          </button>
          <button
            onClick={() => setActiveTab('cypher')}
            className={clsx(
              'flex-1 py-4 text-[10px] font-bold uppercase tracking-widest transition-all border-b-2',
              activeTab === 'cypher' ? 'border-blue-500 text-blue-600' : 'border-transparent text-slate-400 hover:text-slate-600'
            )}
          >
            Cypher
          </button>
          <button
            onClick={() => setActiveTab('physics')}
            className={clsx(
              'flex-1 py-4 text-[10px] font-bold uppercase tracking-widest transition-all border-b-2',
              activeTab === 'physics' ? 'border-blue-500 text-blue-600' : 'border-transparent text-slate-400 hover:text-slate-600'
            )}
          >
            质检提示
          </button>
        </div>

        <div className="flex-1 overflow-y-auto p-5 space-y-4">
          <div className="relative">
            <textarea
              value={query}
              onChange={(e) => setQuery(e.target.value)}
              placeholder={
                activeTab === 'rag'
                  ? '输入语义检索词...'
                  : activeTab === 'cypher'
                    ? '输入 Cypher 语句...'
                    : '输入质检指令...'
              }
              className="w-full bg-slate-50 border border-slate-100 rounded-xl p-3 text-xs min-h-[100px] resize-none focus:ring-2 focus:ring-blue-100 outline-none transition-all"
            />
            <button
              onClick={handleAction}
              disabled={loading || !query.trim()}
              className="absolute bottom-3 right-3 p-1.5 bg-blue-600 text-white rounded-lg hover:bg-blue-700 disabled:bg-slate-200 transition-colors"
            >
              {loading ? <Loader2 size={14} className="animate-spin" /> : <Send size={14} />}
            </button>
          </div>

          <div className="space-y-3">
            <div className="flex items-center justify-between">
              <span className="text-[10px] font-bold text-slate-400 uppercase tracking-widest">执行结果</span>
              {results && (
                <button onClick={() => setResults(null)} className="text-slate-300 hover:text-slate-500">
                  <X size={12} />
                </button>
              )}
            </div>

            <div className="bg-slate-50 rounded-xl p-4 min-h-[200px] border border-slate-100">
              {results ? (
                <pre className="text-[10px] font-mono text-slate-600 whitespace-pre-wrap leading-relaxed">
                  {JSON.stringify(results, null, 2)}
                </pre>
              ) : (
                <div className="flex flex-col items-center justify-center h-48 text-slate-300 gap-2">
                  {activeTab === 'rag' ? <Search size={24} className="opacity-20" /> : <Database size={24} className="opacity-20" />}
                  <p className="text-[10px]">等待操作执行...</p>
                </div>
              )}
            </div>
          </div>
        </div>

        <div className="p-4 border-t border-slate-50 flex items-center justify-between">
          <div className="flex items-center gap-2">
            <div className="w-1.5 h-1.5 rounded-full bg-emerald-500 animate-pulse"></div>
            <span className="text-[10px] font-bold text-slate-500 uppercase tracking-tighter">API Connected</span>
          </div>
          <ShieldCheck size={14} className="text-slate-300" />
        </div>
      </div>
    </div>
  );
};

export default ToolBox;
