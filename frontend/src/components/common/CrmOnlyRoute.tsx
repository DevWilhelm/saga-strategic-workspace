import React from 'react';
import { Navigate, Outlet } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext';

export const CRM_NOT_AVAILABLE = 'CRM pages are not available for your account. You have Leave access only.';

/**
 * Wraps every CRM page. Leave-only users (SPEC.md, section 10) are sent to My Leave with a short notice;
 * the server refuses their CRM requests as well.
 */
/** The home page: My Leave for leave-only users (SPEC.md, section 10, D6), the Dashboard for everyone else. */
export const HomeRedirect: React.FC = () => {
  const { user } = useAuth();
  return <Navigate to={user?.crmAccess === false ? '/leave' : '/dashboard'} replace />;
};

export const CrmOnlyRoute: React.FC = () => {
  const { user } = useAuth();
  if (user && user.crmAccess === false) {
    return <Navigate to="/leave" replace state={{ notice: CRM_NOT_AVAILABLE }} />;
  }
  return <Outlet />;
};
