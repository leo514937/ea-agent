import React, { useEffect, useState } from 'react';
import { ontologyService } from '../api/ontologyService';
import type { ExtractionRecordSummary } from '../types/ontology';
import { 
  RefreshCw, 
  Database, 
  ExternalLink, 
  CheckCircle2, 
  Clock, 
  AlertCircle,
} from 'lucide-react';
import { format } from 'date-fns';
import { clsx } from 'clsx';
import { toast } from 'react-hot-toast';

const RecordsPage: React.FC = () => {
  const [records, setRecords] = useState<ExtractionRecordSummary[]>([]);
  const [loading, setLoading] = useState(true);

  const fetchRecords = async () => {
    setLoading(true);
    try {
      const data = await ontologyService.listExtractionRecords();
      setRecords(data.sort((a, b) => b.createdAt - a.createdAt));
    } catch (error) {
      console.error('Failed to fetch records', error);
      toast.error('获取记录列表失败');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    fetchRecords();
  }, []);

  const handleRefresh = async (recordId: string) => {
    try {
      await ontologyService.refreshRecord(recordId);
      toast.success('刷新成功');
      fetchRecords();
    } catch (error) {
      toast.error('刷新失败');
    }
  };

  const handleGenerateNeo4j = async (recordId: string) => {
    try {
      await ontologyService.generateNeo4jGraph(recordId);
      toast.success('Neo4j 图谱生成中...');
    } catch (error: any) {
      if (error.response?.data?.message?.includes('Property values can only be of primitive types')) {
        toast.error('生成失败: 属性值类型不兼容 (包含嵌套对象)');
      } else {
        toast.error('生成失败: ' + (error.message || '未知错误'));
      }
    }
  };

  const statusMap = {
    COMPLETED: { icon: CheckCircle2, color: 'text-green-500', bg: 'bg-green-50', label: '已完成' },
    RUNNING: { icon: Clock, color: 'text-blue-500', bg: 'bg-blue-50', label: '运行中' },
    FAILED: { icon: AlertCircle, color: 'text-red-500', bg: 'bg-red-50', label: '失败' },
    PENDING: { icon: Clock, color: 'text-slate-400', bg: 'bg-slate-50', label: '等待中' },
    CANCELLED: { icon: AlertCircle, color: 'text-slate-400', bg: 'bg-slate-50', label: '已取消' },
  };

  return (
    <div className="p-8 max-w-7xl mx-auto h-full overflow-y-auto">
      <div className="flex items-center justify-between mb-8">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">提取记录管理</h1>
          <p className="text-slate-500 mt-1">查看并管理所有的本体抽取任务</p>
        </div>
        <button 
          onClick={fetchRecords} 
          disabled={loading}
          className="flex items-center gap-2 px-4 py-2 bg-white border border-slate-200 rounded-lg text-sm font-medium hover:bg-slate-50 transition-colors"
        >
          <RefreshCw size={16} className={clsx(loading && 'animate-spin')} />
          刷新列表
        </button>
      </div>

      <div className="bg-white border border-slate-200 rounded-xl overflow-hidden shadow-sm">
        <table className="w-full text-left">
          <thead>
            <tr className="bg-slate-50 border-b border-slate-200">
              <th className="px-6 py-4 text-xs font-semibold text-slate-500 uppercase">记录 ID / 时间</th>
              <th className="px-6 py-4 text-xs font-semibold text-slate-500 uppercase">状态</th>
              <th className="px-6 py-4 text-xs font-semibold text-slate-500 uppercase">统计 (Node/Edge)</th>
              <th className="px-6 py-4 text-xs font-semibold text-slate-500 uppercase text-right">操作</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-100">
            {records.map((record) => {
              const status = statusMap[record.status] || statusMap.PENDING;
              return (
                <tr key={record.recordId} className="hover:bg-slate-50/50 transition-colors">
                  <td className="px-6 py-4">
                    <div className="flex flex-col">
                      <span className="text-sm font-mono text-slate-600 truncate max-w-[200px]" title={record.recordId}>
                        {record.recordId}
                      </span>
                      <span className="text-xs text-slate-400 mt-1">
                        {format(record.createdAt, 'yyyy-MM-dd HH:mm:ss')}
                      </span>
                    </div>
                  </td>
                  <td className="px-6 py-4">
                    <div className={clsx('inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full text-xs font-medium', status.bg, status.color)}>
                      <status.icon size={12} />
                      {status.label}
                    </div>
                  </td>
                  <td className="px-6 py-4">
                    <div className="flex gap-4 text-xs text-slate-600">
                      <div className="flex items-center gap-1.5">
                        <div className="w-1.5 h-1.5 rounded-full bg-blue-400"></div>
                        <span>节点: {record.nodeCount}</span>
                      </div>
                      <div className="flex items-center gap-1.5">
                        <div className="w-1.5 h-1.5 rounded-full bg-amber-400"></div>
                        <span>关系: {record.edgeCount}</span>
                      </div>
                    </div>
                  </td>
                  <td className="px-6 py-4 text-right">
                    <div className="flex items-center justify-end gap-2">
                      <button 
                        onClick={() => handleRefresh(record.recordId)}
                        className="p-2 text-slate-400 hover:text-blue-600 hover:bg-blue-50 rounded-lg transition-all"
                        title="刷新数据"
                      >
                        <RefreshCw size={16} />
                      </button>
                      <button 
                        onClick={() => handleGenerateNeo4j(record.recordId)}
                        className="p-2 text-slate-400 hover:text-green-600 hover:bg-green-50 rounded-lg transition-all"
                        title="同步至 Neo4j"
                      >
                        <Database size={16} />
                      </button>
                      <button 
                        onClick={() => window.location.href = `/explorer?recordId=${record.recordId}`}
                        className="p-2 text-slate-400 hover:text-indigo-600 hover:bg-indigo-50 rounded-lg transition-all"
                        title="查看图谱"
                      >
                        <ExternalLink size={16} />
                      </button>
                    </div>
                  </td>
                </tr>
              );
            })}
            {records.length === 0 && !loading && (
              <tr>
                <td colSpan={4} className="px-6 py-20 text-center text-slate-400 text-sm">
                  暂无记录
                </td>
              </tr>
            )}
          </tbody>
        </table>
      </div>
    </div>
  );
};

export default RecordsPage;
