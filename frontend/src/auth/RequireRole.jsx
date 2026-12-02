import { useAuth } from './AuthProvider';
import AccessDenied from '../pages/AccessDenied';

export default function RequireRole({ role, children }) {
  const { identity } = useAuth();
  const roles = identity?.roles || [];
  if (!roles.includes(role)) return <AccessDenied />;
  return children;
}
