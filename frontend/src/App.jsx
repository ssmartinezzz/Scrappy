import { BrandMark } from './components/brand/Brand';
import { useEffect, useState, lazy, Suspense } from 'react';
import { Routes, Route, Navigate, useNavigate } from 'react-router-dom';
import AppLayout, {
  CatalogoPanelRoute,
  PicksPanelRoute,
  MarcasPanelRoute,
  MercadoPanelRoute,
  HistorialPanelRoute,
  OportunidadesPanelRoute,
  OportunidadesBadgePanelRoute,
  FavoritosPanelRoute,
  OutfitsPanelRoute,
  FinanPanelRoute,
  RecomendadosPanelRoute,
  SuplementosPanelRoute,
  PcsPanelRoute,
  CronjobsPanelRoute,
  UsuariosAdminPanelRoute,
} from './components/AppLayout';
import RouteFallback from './components/RouteFallback';
import NotFound from './components/NotFound';
import { CONFIG_DEFAULT } from './lib/scrapeDefaults';
import { EventStreamProvider } from './hooks/EventStreamProvider';
import { useScrapeStatusPolling } from './hooks/useScrapeStatusPolling';
import { readStatus } from './lib/readStatus';
import { AuthProvider, useAuth } from './auth/AuthProvider';
import AuthGate from './auth/AuthGate';
import RequireRole from './auth/RequireRole';
import Login from './pages/Login';

const SplashPanel    = lazy(() => import('./components/SplashPanel'));
const ForgotPassword = lazy(() => import('./pages/ForgotPassword'));
const ResetPassword  = lazy(() => import('./pages/ResetPassword'));
const ApiDocsPanel   = lazy(() => import('./components/ApiDocsPanel'));

function RootGate() {
  const [gate, setGate] = useState('checking');
  const [status, setStatus] = useState(null);

  useEffect(() => {
    void readStatus().then(st => {
      setStatus(st);
      setGate(st?.tieneData ? 'toCatalogo' : 'toSplash');
    });
  }, []);

  if (gate === 'checking') return <RouteFallback/>;
  if (gate === 'toCatalogo') return <Navigate to="/catalogo" state={{ status }} replace/>;
  return <Navigate to="/splash" replace/>;
}

export function SplashRoute() {
  const navigate = useNavigate();
  const { isAdmin } = useAuth();
  const {
    status: scrapeStatus, mensaje: scrapeMsg, progreso, totalProds,
    backendUnreachable, tieneData, runInFlightAtMount, watchRun, markRunning,
  } = useScrapeStatusPolling();
  const [prods] = useState([]);
  const config = CONFIG_DEFAULT;

  useEffect(() => {
    if (runInFlightAtMount) watchRun(() => navigate('/catalogo'));
  }, [runInFlightAtMount, watchRun, navigate]);

  if (!isAdmin) {
    return (
      <div className="fixed inset-0 flex flex-col items-center justify-center gap-3 bg-bg p-6 text-center">
        <BrandMark size={56} className="rounded-[14px]" />
        <h1 className="text-xl font-semibold text-t1">Sin datos todavía</h1>
        <p className="max-w-sm text-sm text-t3">
          Todavía no hay datos — pedile a un administrador que corra un scraping.
        </p>
      </div>
    );
  }

  return (
    <Suspense fallback={<RouteFallback/>}>
    <SplashPanel
      config={config}
      scrapeStatus={scrapeStatus}
      scrapeMsg={scrapeMsg}
      progreso={progreso}
      backendUnreachable={backendUnreachable}
      tieneData={tieneData}
      onScrapeStart={markRunning}
      onWatchRun={done => watchRun(done, { reconcile: true })}
      onGoToApp={() => navigate('/catalogo')}
      prods={prods}
      totalProds={totalProds}
    />
    </Suspense>
  );
}

export default function App() {
  return (
    <AuthProvider>
      <AuthGate>
        <EventStreamProvider>
        <Routes>
          <Route path="/login" element={<Login/>}/>
          <Route path="/forgot-password" element={<Suspense fallback={<RouteFallback/>}><ForgotPassword/></Suspense>}/>
          <Route path="/reset-password" element={<Suspense fallback={<RouteFallback/>}><ResetPassword/></Suspense>}/>
          <Route path="/" element={<RootGate/>}/>
          <Route path="/splash" element={<SplashRoute/>}/>
          <Route path="/apidocs" element={
            <Suspense fallback={<RouteFallback/>}><ApiDocsPanel/></Suspense>
          }/>
          <Route path="/" element={<AppLayout/>}>
            <Route path="catalogo"   element={<CatalogoPanelRoute/>}/>
            <Route path="picks/*"    element={<PicksPanelRoute/>}/>
            <Route path="marcas"     element={<MarcasPanelRoute/>}/>
            <Route path="grupos"     element={<Navigate to="/catalogo" replace/>}/>
            <Route path="tendencias" element={<Navigate to="/analisis/mercado" replace/>}/>
            <Route path="analisis/mercado" element={<MercadoPanelRoute/>}/>
            <Route path="historial/:key" element={<HistorialPanelRoute/>}/>
            <Route path="analisis/oportunidades" element={<OportunidadesPanelRoute/>}/>
            <Route path="analisis/oportunidades/:badge" element={<OportunidadesBadgePanelRoute/>}/>
            <Route path="favoritos"  element={<FavoritosPanelRoute/>}/>
            <Route path="outfits"    element={<OutfitsPanelRoute/>}/>
            <Route path="suplementos" element={<SuplementosPanelRoute/>}/>
            <Route path="pcs"        element={<PcsPanelRoute/>}/>
            <Route path="recomendados" element={<RecomendadosPanelRoute/>}/>
            <Route path="financiacion" element={<FinanPanelRoute/>}/>
            <Route path="cronjobs"   element={<RequireRole role="ADMIN"><CronjobsPanelRoute/></RequireRole>}/>
            <Route path="admin/manage/users" element={<RequireRole role="ADMIN"><UsuariosAdminPanelRoute/></RequireRole>}/>
            <Route path="*" element={<NotFound/>}/>
          </Route>
        </Routes>
        </EventStreamProvider>
      </AuthGate>
    </AuthProvider>
  );
}
