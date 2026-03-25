import React, { useEffect, useState } from 'react';
import {
  History,
  GitCompare,
  Clock,
  AlertCircle,
  ExternalLink,
} from 'lucide-react';
import { ontologyService } from '../api/ontologyService';
import type { ReviewPendingResponse } from '../types/ontology';

const ReviewPage: React.FC = () => {
  const [reviews, setReviews] = useState<ReviewPendingResponse | null>(null);
  const [loading, setLoading] = useState(false);

  useEffect(() => {
    const fetchReviews = async () => {
      setLoading(true);
      try {
        const data = await ontologyService.getPendingReviews();
        setReviews(data);
      } catch (e) {
        console.error(e);
      } finally {
        setLoading(false);
      }
    };
    fetchReviews();
  }, []);

  return (
    <div className="h-full flex flex-col bg-white">
      <div className="h-16 border-b border-slate-100 flex items-center justify-between px-8 bg-white shrink-0">
        <div className="flex items-center gap-3">
          <div className="p-2 bg-indigo-50 text-indigo-600 rounded-xl">
            <History size={20} />
          </div>
          <div>
            <h2 className="text-lg font-bold text-slate-800 tracking-tight">演化评审</h2>
            <p className="text-xs text-slate-400">追踪本体版本变迁，评审结构化变更</p>
          </div>
        </div>
      </div>

      <div className="flex-1 flex min-h-0">
        <div className="flex-1 overflow-y-auto p-8 max-w-5xl mx-auto w-full">
          <div className="mb-8 flex items-center justify-between">
            <h3 className="text-xs font-bold text-slate-500 uppercase tracking-widest">待处理评审 ({reviews?.items.length || 0})</h3>
            <button className="text-[10px] font-bold text-indigo-600 hover:text-indigo-700 uppercase flex items-center gap-1 transition-colors">
              <GitCompare size={14} />
              全量 Diff 对比
            </button>
          </div>

          <div className="grid grid-cols-1 gap-4">
            {loading ? (
              Array.from({ length: 3 }).map((_, i) => (
                <div key={i} className="h-32 bg-slate-50 border border-slate-100 rounded-2xl animate-pulse"></div>
              ))
            ) : reviews?.items.length === 0 ? (
              <div className="py-24 flex flex-col items-center justify-center text-slate-300">
                <p className="text-sm font-medium">{reviews?.message || '暂无数据'}</p>
                <p className="text-xs mt-1">当前没有需要评审的变更请求</p>
              </div>
            ) : (
              reviews?.items.map((item: any, idx: number) => (
                <div key={idx} className="bg-white border border-slate-100 p-6 rounded-2xl hover:shadow-lg hover:border-indigo-100 transition-all group flex items-start justify-between cursor-pointer">
                  <div className="space-y-4 flex-1">
                    <div className="flex items-center gap-3">
                      <span className="flex items-center gap-1 px-2 py-0.5 rounded-full bg-indigo-50 text-indigo-600 text-[10px] font-bold border border-indigo-100">
                        <Clock size={12} />
                        PENDING
                      </span>
                      <h4 className="text-base font-semibold text-slate-800">{item.title || '结构化变更'}</h4>
                    </div>
                  </div>
                  <div className="flex items-center gap-3">
                    <button className="p-3 text-slate-400 hover:text-indigo-600 hover:bg-indigo-50 rounded-full transition-all opacity-0 group-hover:opacity-100">
                      <ExternalLink size={18} />
                    </button>
                    <button className="bg-slate-800 text-white px-6 py-2 rounded-xl text-xs font-bold hover:bg-slate-900 transition-colors shadow-sm">
                      开始评审
                    </button>
                  </div>
                </div>
              ))
            )}
          </div>
        </div>

        <div className="w-80 border-l border-slate-50 p-8 space-y-10">
          <section className="p-5 bg-amber-50 rounded-2xl border border-amber-100 space-y-3">
            <div className="flex items-center gap-2 text-amber-600">
              <AlertCircle size={16} />
              <span className="text-xs font-bold uppercase tracking-wider">评审规则</span>
            </div>
            <p className="text-[10px] text-amber-800/70 leading-relaxed">变更必须经过至少两名专家确认，方可同步到正式 L3 图谱。</p>
          </section>
        </div>
      </div>
    </div>
  );
};

export default ReviewPage;
