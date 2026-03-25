import React, { useState } from 'react';
import {
  ShieldCheck,
  Activity,
  AlertTriangle,
  CheckCircle2,
  Zap,
  FileWarning,
  Search,
  Filter,
} from 'lucide-react';
import { ontologyService } from '../api/ontologyService';
import type { QualityCheckResponse } from '../types/ontology';
import { clsx } from 'clsx';

const QualityPage: React.FC = () => {
  const [result, setResult] = useState<QualityCheckResponse | null>(null);
  const [checking, setChecking] = useState(false);
  const [score, setScore] = useState(100);

  const startCheck = async () => {
    setChecking(true);
    setResult(null);
    try {
      const data = await ontologyService.consistencyCheck();
      setResult(data);
      if (data.passed) {
        setScore(100);
      } else {
        setScore(Math.max(60, 100 - (data.issues?.length || 0) * 8));
      }
    } catch (e) {
      console.error(e);
    } finally {
      setChecking(false);
    }
  };

  return (
    <div className="h-full flex flex-col bg-[#fafafa]">
      <div className="h-16 border-b border-slate-100 flex items-center justify-between px-8 bg-white shrink-0">
        <div className="flex items-center gap-3">
          <div className="p-2 bg-emerald-50 text-emerald-600 rounded-xl">
            <ShieldCheck size={20} />
          </div>
          <div>
            <h2 className="text-lg font-bold text-slate-800 tracking-tight">质检与评测</h2>
            <p className="text-xs text-slate-400">系统性的一致性校验与物理规则审核</p>
          </div>
        </div>
        <button
          onClick={startCheck}
          disabled={checking}
          className={clsx(
            'flex items-center gap-2 px-6 py-2 rounded-xl text-xs font-bold transition-all shadow-sm',
            checking
              ? 'bg-slate-50 text-slate-300 cursor-not-allowed'
              : 'bg-emerald-600 text-white hover:bg-emerald-700 shadow-emerald-100'
          )}
        >
          {checking ? <Activity size={16} className="animate-spin" /> : <Zap size={16} />}
          {checking ? '校验中...' : '立即扫描'}
        </button>
      </div>

      <div className="p-8 grid grid-cols-12 gap-6 max-w-7xl mx-auto w-full">
        <div className="col-span-4 bg-white border border-slate-100 p-8 rounded-3xl shadow-sm flex flex-col items-center justify-center relative overflow-hidden group">
          <div className="relative">
            <svg className="w-32 h-32 transform -rotate-90">
              <circle
                cx="64"
                cy="64"
                r="60"
                stroke="currentColor"
                strokeWidth="8"
                fill="transparent"
                className="text-slate-50"
              />
              <circle
                cx="64"
                cy="64"
                r="60"
                stroke="currentColor"
                strokeWidth="8"
                fill="transparent"
                strokeDasharray={377}
                strokeDashoffset={377 * (1 - score / 100)}
                className={clsx(
                  'transition-all duration-1000 ease-out',
                  score > 90 ? 'text-emerald-500' : score > 70 ? 'text-amber-500' : 'text-rose-500'
                )}
              />
            </svg>
            <div className="absolute flex flex-col items-center justify-center inset-0">
              <span className="text-3xl font-bold text-slate-800">{score}</span>
              <span className="text-[10px] font-bold text-slate-400 uppercase tracking-widest">分</span>
            </div>
          </div>
          <p className="mt-6 text-sm font-semibold text-slate-600">本体一致性得分</p>
        </div>

        <div className="col-span-8 grid grid-cols-2 gap-6">
          <div className="bg-white border border-slate-100 p-6 rounded-3xl shadow-sm flex items-start gap-4">
            <div className="p-3 bg-blue-50 text-blue-600 rounded-2xl">
              <Activity size={24} />
            </div>
            <div>
              <p className="text-[10px] font-bold text-slate-400 uppercase tracking-widest mb-1">活跃节点</p>
              <p className="text-2xl font-bold text-slate-800">1,204</p>
            </div>
          </div>
          <div className="bg-white border border-slate-100 p-6 rounded-3xl shadow-sm flex items-start gap-4">
            <div className="p-3 bg-amber-50 text-amber-600 rounded-2xl">
              <AlertTriangle size={24} />
            </div>
            <div>
              <p className="text-[10px] font-bold text-slate-400 uppercase tracking-widest mb-1">潜在冲突</p>
              <p className="text-2xl font-bold text-slate-800">{result?.issues?.length || 0}</p>
            </div>
          </div>
        </div>

        <div className="col-span-12 mt-4">
          <div className="bg-white border border-slate-100 rounded-3xl shadow-sm min-h-[400px] flex flex-col overflow-hidden">
            <div className="p-6 border-b border-slate-50 flex items-center justify-between">
              <h4 className="text-xs font-bold text-slate-500 uppercase tracking-widest">扫描结果详情</h4>
              <div className="flex items-center gap-2">
                <button className="p-2 text-slate-400 hover:text-slate-600 transition-colors">
                  <Filter size={16} />
                </button>
                <div className="h-4 w-[1px] bg-slate-100"></div>
                <button className="p-2 text-slate-400 hover:text-slate-600 transition-colors">
                  <Search size={16} />
                </button>
              </div>
            </div>

            <div className="flex-1 overflow-y-auto">
              {checking ? (
                <div className="p-10 space-y-4">
                  {Array.from({ length: 4 }).map((_, i) => (
                    <div key={i} className="h-12 bg-slate-50 rounded-xl animate-pulse"></div>
                  ))}
                </div>
              ) : !result ? (
                <div className="flex flex-col items-center justify-center py-24 text-slate-300">
                  <FileWarning size={48} className="opacity-10 mb-4" />
                  <p className="text-sm">点击“立即扫描”启动质量评估</p>
                </div>
              ) : result.passed ? (
                <div className="flex flex-col items-center justify-center py-24 text-emerald-500">
                  <CheckCircle2 size={48} className="mb-4" />
                  <p className="text-sm font-bold">太好了，未发现逻辑一致性问题。</p>
                </div>
              ) : (
                <div className="divide-y divide-slate-50">
                  {result.issues?.map((issue, idx) => (
                    <div key={idx} className="p-6 flex items-start gap-4 hover:bg-slate-50/50 transition-colors cursor-pointer group">
                      <div className="mt-1 p-1 bg-rose-50 text-rose-500 rounded-lg">
                        <AlertTriangle size={16} />
                      </div>
                      <div className="flex-1">
                        <p className="text-sm font-semibold text-slate-800">{issue}</p>
                      </div>
                    </div>
                  ))}
                </div>
              )}
            </div>
          </div>
        </div>
      </div>
    </div>
  );
};

export default QualityPage;
