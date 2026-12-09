
import { Navigate, Outlet, useLocation } from 'react-router-dom';

import { useAuth } from '../../context/useAuth';

function ProtectedRoute({ children, roles }) {
  const { isAuthenticated, hasRole } = useAuth();
  const location = useLocation();

  if (!isAuthenticated) {
    return (
      <Navigate
        to="/login"
        replace
        state={{ from: location }}
      />
    );
  }

  if (roles && !hasRole(roles)) {
    return (
      <Navigate
        to="/"
        replace
      />
    );
  }

  return children || <Outlet />;
}

export default ProtectedRoute;
