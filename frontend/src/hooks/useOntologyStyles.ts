import type { OntologyLevel } from '../types/ontology';

export const getLevelStyle = (level: OntologyLevel | string) => {
  switch (level) {
    case 'L0':
      return {
        bg: '#eff6ff', // bg-blue-50
        text: '#1e40af', // text-blue-800
        border: '#bfdbfe', // border-blue-200
        darkBg: '#1e3a8a',
        darkText: '#ffffff',
        darkBorder: '#1e40af',
        label: '核心领域 (L0)',
      };
    case 'L1':
      return {
        bg: '#ecfdf5', // bg-emerald-50
        text: '#065f46', // text-emerald-800
        border: '#a7f3d0', // border-emerald-200
        darkBg: '#064e3b',
        darkText: '#ffffff',
        darkBorder: '#065f46',
        label: '概念实体 (L1)',
      };
    case 'L2':
      return {
        bg: '#fffbeb', // bg-amber-50
        text: '#92400e', // text-amber-800
        border: '#fde68a', // border-amber-200
        darkBg: '#78350f',
        darkText: '#ffffff',
        darkBorder: '#92400e',
        label: '属性关系 (L2)',
      };
    case 'L3':
      return {
        bg: '#fff1f2', // bg-rose-50
        text: '#9f1239', // text-rose-800
        border: '#fecdd3', // border-rose-200
        darkBg: '#831843',
        darkText: '#ffffff',
        darkBorder: '#9f1239',
        label: '实例数据 (L3)',
      };
    default:
      return {
        bg: '#f8fafc',
        text: '#475569',
        border: '#e2e8f0',
        darkBg: '#ffffff',
        darkText: '#1e293b',
        darkBorder: '#cbd5e1',
        label: '未知',
      };
  }
};
