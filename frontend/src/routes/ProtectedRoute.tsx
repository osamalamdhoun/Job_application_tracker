import { Navigate, Outlet, useLocation } from 'react-router-dom';
import { Spinner } from '../components/ui';
import { useAuth } from '../features/auth/AuthProvider';
export function ProtectedRoute() { const { user, loading } = useAuth(); const location = useLocation(); return loading ? <main className="error-page"><Spinner label="Restoring session" /></main> : user ? <Outlet /> : <Navigate to="/login" replace state={{ from: location.pathname }} />; }
