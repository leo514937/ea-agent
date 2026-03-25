import React from 'react';
import { X, Fingerprint, Tags, FileText, Info } from 'lucide-react';
import type { OntologyNode } from '../types/ontology';
import { clsx } from 'clsx';

interface NodeDrawerProps {
  node: OntologyNode | null;
  onClose: () => void;
}

const NodeDrawer: React.FC<NodeDrawerProps> = ({ node, onClose }) => {
  if (!node) return null;
  const labels = node.labels ?? [];

  return (
    <div
      className={clsx(
        'fixed inset-y-0 right-0 w-[450px] bg-white shadow-2xl z-30 transform transition-transform duration-300 ease-in-out border-l border-slate-100 flex flex-col',
        node ? 'translate-x-0' : 'translate-x-full'
      )}
    >
      <div className="h-16 border-b border-slate-100 flex items-center justify-between px-6 shrink-0">
        <div className="flex items-center gap-2">
          <Info size={18} className="text-blue-500" />
          <h2 className="font-semibold text-slate-800">节点详情</h2>
        </div>
        <button
          onClick={onClose}
          className="p-2 hover:bg-slate-50 rounded-full text-slate-400 transition-colors"
        >
          <X size={20} />
        </button>
      </div>

      <div className="flex-1 overflow-y-auto p-6 space-y-8">
        <section>
          <div className="flex items-center justify-between mb-4">
            <h3 className="text-2xl font-bold text-slate-800 tracking-tight">{node.name}</h3>
            <span
              className={clsx(
                'px-2 py-1 rounded-md text-[10px] font-bold uppercase tracking-wider',
                node.level === 'L3' ? 'bg-amber-50 text-amber-600 border border-amber-100' : 'bg-blue-50 text-blue-600 border border-blue-100'
              )}
            >
              {node.level}
            </span>
          </div>
          <div className="flex flex-wrap gap-2">
            {labels.map((label) => (
              <span key={label} className="inline-flex items-center gap-1 px-2 py-1 rounded-full bg-slate-50 border border-slate-100 text-[10px] text-slate-500">
                <Tags size={10} />
                {label}
              </span>
            ))}
          </div>
        </section>

        <section className="bg-slate-50/50 rounded-xl p-4 border border-slate-100">
          <div className="flex items-center gap-2 text-xs font-semibold text-slate-500 mb-3 uppercase tracking-wider">
            <Fingerprint size={14} />
            标识信息
          </div>
          <div className="space-y-2">
            <div className="flex justify-between items-center text-xs gap-4">
              <span className="text-slate-400">ID</span>
              <code className="text-slate-600 font-mono tracking-tighter break-all text-right">{node.id}</code>
            </div>
            {node.chunkId && (
              <div className="flex justify-between items-center text-xs gap-4">
                <span className="text-slate-400">Chunk</span>
                <code className="text-slate-600 font-mono tracking-tighter break-all text-right">{node.chunkId}</code>
              </div>
            )}
          </div>
        </section>

        <section>
          <div className="flex items-center gap-2 text-xs font-semibold text-slate-500 mb-4 uppercase tracking-wider">
            <FileText size={14} />
            属性
          </div>
          <div className="bg-white border border-slate-100 rounded-xl overflow-hidden shadow-sm">
            <table className="w-full text-xs text-left">
              <thead className="bg-slate-50 border-b border-slate-100">
                <tr>
                  <th className="px-4 py-2 text-slate-400 font-medium">Key</th>
                  <th className="px-4 py-2 text-slate-400 font-medium">Value</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-50">
                {Object.entries(node.attributes ?? {}).length > 0 ? (
                  Object.entries(node.attributes).map(([key, value]) => (
                    <tr key={key}>
                      <td className="px-4 py-2 font-medium text-slate-600">{key}</td>
                      <td className="px-4 py-2 text-slate-500 break-all">{String(value)}</td>
                    </tr>
                  ))
                ) : (
                  <tr>
                    <td colSpan={2} className="px-4 py-8 text-center text-slate-300 italic">无自定义属性</td>
                  </tr>
                )}
              </tbody>
            </table>
          </div>
        </section>
      </div>

      <div className="p-6 border-t border-slate-100 flex gap-3 bg-[#fafafa]">
        <button
          onClick={onClose}
          className="w-full px-6 py-2.5 text-xs font-medium text-slate-500 hover:text-slate-800 border border-slate-200 rounded-lg hover:bg-white transition-all"
        >
          关闭
        </button>
      </div>
    </div>
  );
};

export default NodeDrawer;
