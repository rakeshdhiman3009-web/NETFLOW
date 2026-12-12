import React from "react";
import { Navigate, Outlet } from "react-router-dom";
import { useAuth } from "../contexts/AuthContext";

export default function ProtectedRoute({ children }) {
  const { loggedIn } = useAuth();

  if (!loggedIn) {
    return <Navigate to="/login" replace />;
  }

  return children ? children : <Outlet />;
}

export function StaffRoute({ children }) {
  const { currentUser, authLoading } = useAuth();
  if (authLoading) return null;
  if (!currentUser || currentUser.role === "Student") return <Navigate to="/" replace />;
  return children;
}

export function AdminRoute({ children }) {
  const { currentUser, authLoading } = useAuth();
  if (authLoading) return null;
  if (!currentUser || currentUser.role !== "Administrator") return <Navigate to="/" replace />;
  return children;
}

export { ProtectedRoute };
