import { Navigate, useLocation } from 'react-router-dom';

import { useAuth } from './AuthProvider';
import RouteFallback from '../components/RouteFallback';

const PUBLIC_ROUTES = new Set(['/login', '/forgot-password', '/reset-password', '/apidocs']);

export default function AuthGate({ children }) {
  const { status } = useAuth();
  const location = useLocation();

  if (status === 'booting') return <RouteFallback />;

  if (status === 'anonymous' && !PUBLIC_ROUTES.has(location.pathname)) {
    return <Navigate to="/login" state={{ from: location }} replace />;
  }

  return children;
}
