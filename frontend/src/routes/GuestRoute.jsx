import { Navigate, useLocation } from 'react-router-dom';
import Loading from '../components/common/Loading';
import useAuth from '../hooks/useAuth';

export default function GuestRoute({ children, redirectTo = '/' }) {
  const { isAuthenticated, isRestoring } = useAuth();
  const location = useLocation();

  if (isRestoring) {
    return (
      <div className="d-flex justify-content-center py-5">
        <Loading text="Checking your session..." />
      </div>
    );
  }

  if (isAuthenticated) {
    const from = location.state?.from;
    const fromPath =
      from && typeof from.pathname === 'string'
        ? `${from.pathname}${from.search ?? ''}${from.hash ?? ''}`
        : '';
    const isGuestPath = fromPath.startsWith('/login') || fromPath.startsWith('/register');
    return <Navigate to={!isGuestPath && fromPath ? fromPath : redirectTo} replace />;
  }

  return children;
}
