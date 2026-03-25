import React from 'react';
import { NavLink, Outlet } from 'react-router-dom';
import {
  PlusCircle,
  Search as SearchIcon,
  History,
  ShieldCheck,
  Settings,
  Bell,
  Search,
  Database,
} from 'lucide-react';
import ToolBox from '../components/ToolBox';
import { clsx } from 'clsx';
import { Toaster } from 'react-hot-toast';

const MainLayout: React.FC = () => {
  const navItems = [
    { to: '/extraction', icon: PlusCircle, label: '本体提取' },
    { to: '/records', icon: History, label: '提取记录' },
    { to: '/explorer', icon: SearchIcon, label: '图谱探索' },
    { to: '/review', icon: Database, label: '演化评审' },
    { to: '/quality', icon: ShieldCheck, label: '质检评测' },
  ];

  return (
    <div className="flex h-screen bg-white overflow-hidden">
      <Toaster position="top-right" />
      <aside className="w-64 bg-slate-50 border-r border-slate-100 flex flex-col shrink-0">
        <div className="p-8 pb-4">
          <h1 className="text-xl font-bold text-slate-800 tracking-tight">Ontology Factory</h1>
          <p className="text-[10px] font-bold text-slate-400 mt-1 uppercase tracking-widest">Workshop v1.0</p>
        </div>

        <nav className="flex-1 px-3 space-y-1">
          {navItems.map((item) => (
            <NavLink
              key={item.to}
              to={item.to}
              className={({ isActive }) => clsx(
                'flex items-center gap-3 px-4 py-3 rounded-xl text-sm font-medium transition-all group',
                isActive
                  ? 'bg-white text-blue-600 shadow-sm border border-slate-100'
                  : 'text-slate-500 hover:text-slate-800 hover:bg-slate-100/50'
              )}
            >
              <item.icon size={18} className={clsx('transition-colors', 'group-hover:text-blue-500')} />
              {item.label}
            </NavLink>
          ))}
        </nav>

        <div className="p-4 border-t border-slate-100">
          <button className="flex items-center gap-3 w-full px-4 py-3 rounded-xl text-sm font-medium text-slate-500 hover:text-slate-800 hover:bg-slate-100 transition-all">
            <Settings size={18} />
            系统设置
          </button>
        </div>
      </aside>

      <main className="flex-1 flex flex-col min-w-0 main-content-area relative">
        <header className="h-16 border-b border-slate-50 flex items-center justify-between px-8 bg-white shrink-0">
          <div className="relative w-96">
            <Search className="absolute left-3 top-1/2 -translate-y-1/2 text-slate-400" size={16} />
            <input
              type="text"
              placeholder="搜索实体、关系、文本块..."
              className="w-full bg-slate-50 border-none rounded-xl pl-10 pr-4 py-2 text-xs focus:ring-2 focus:ring-slate-100 transition-all outline-none"
            />
          </div>
          <div className="flex items-center gap-4">
            <button className="p-2 hover:bg-slate-50 rounded-lg text-slate-400 transition-colors">
              <Bell size={20} />
            </button>
            <div className="w-8 h-8 rounded-full bg-slate-100 border border-slate-200"></div>
          </div>
        </header>

        <div className="flex-1 overflow-auto relative bg-[#fafafa]">
          <Outlet />
        </div>

        <ToolBox />
      </main>
    </div>
  );
};

export default MainLayout;
