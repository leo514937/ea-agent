import { BrowserRouter, Routes, Route, Navigate } from 'react-router-dom';
import MainLayout from './layout/MainLayout';
import ExtractionPage from './pages/ExtractionPage';
import ExplorerPage from './pages/ExplorerPage';
import RecordsPage from './pages/RecordsPage'; // New
import ReviewPage from './pages/ReviewPage';
import QualityPage from './pages/QualityPage';

function App() {
  return (
    <BrowserRouter>
      <Routes>
        <Route path="/" element={<MainLayout />}>
          <Route index element={<Navigate to="/extraction" replace />} />
          <Route path="extraction" element={<ExtractionPage />} />
          <Route path="records" element={<RecordsPage />} />
          <Route path="explorer" element={<ExplorerPage />} />
          <Route path="review" element={<ReviewPage />} />
          <Route path="quality" element={<QualityPage />} />
        </Route>
      </Routes>
    </BrowserRouter>
  );
}

export default App;
