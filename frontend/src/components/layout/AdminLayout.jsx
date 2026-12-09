
import { LayoutDashboard, Store, LogOut, Menu, X } from 'lucide-react';
import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';

import { useAuth } from '../../context/useAuth';

function AdminLayout({ children }) {
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);
  const [loggingOut, setLoggingOut] = useState(false);

  const { user, logout } = useAuth();
  const navigate = useNavigate();

  const handleLogout = async () => {
    setLoggingOut(true);

    try {
      await logout();
    } catch {
      // AuthContext clears the local session.
    } finally {
      navigate('/login', { replace: true });
      setLoggingOut(false);
    }
  };

  const initials = (user?.name || user?.email || 'A')
    .trim()
    .split(/\s+/)
    .slice(0, 2)
    .map((part) => part.charAt(0).toUpperCase())
    .join('');

  return (
    <div className="min-h-screen bg-brand-background">
      {mobileMenuOpen && (
        <button
          type="button"
          aria-label="Close navigation menu"
          onClick={() => setMobileMenuOpen(false)}
          className="fixed inset-0 z-40 bg-black/40 lg:hidden"
        />
      )}

      <aside
        className={`fixed inset-y-0 left-0 z-50 flex w-72 flex-col border-r border-brand-border bg-white transition-transform duration-200 lg:translate-x-0 ${
          mobileMenuOpen ? 'translate-x-0' : '-translate-x-full'
        }`}
      >
        <div className="flex h-20 items-center justify-between border-b border-brand-border px-6">
          <Link to="/admin" className="text-xl font-black tracking-tight text-brand-dark">
            ELNIKOLA<span className="text-brand-orange">.</span>
          </Link>

          <button
            type="button"
            aria-label="Close navigation"
            onClick={() => setMobileMenuOpen(false)}
            className="rounded-lg p-2 text-brand-muted hover:bg-brand-surface lg:hidden"
          >
            <X size={20} />
          </button>
        </div>

        <div className="px-5 py-6">
          <p className="mb-3 px-3 text-[11px] font-bold uppercase tracking-widest text-brand-muted">
            Workspace
          </p>

          <Link
            to="/admin"
            onClick={() => setMobileMenuOpen(false)}
            className="flex items-center gap-3 rounded-lg bg-orange-50 px-3 py-3 text-sm font-semibold text-brand-orange"
          >
            <LayoutDashboard size={19} />
            Dashboard
          </Link>
        </div>

        <div className="mt-auto border-t border-brand-border p-5">
          <div className="mb-4 flex items-center gap-3">
            <div className="flex size-10 shrink-0 items-center justify-center rounded-full bg-brand-orange text-sm font-bold text-white">
              {initials}
            </div>

            <div className="min-w-0">
              <p className="truncate text-sm font-semibold text-brand-dark">
                {user?.name || 'Administrator'}
              </p>
              <p className="truncate text-xs text-brand-muted">
                {user?.email}
              </p>
            </div>
          </div>

          <Link
            to="/"
            className="mb-2 flex w-full items-center gap-3 rounded-lg px-3 py-2.5 text-sm font-medium text-brand-dark transition hover:bg-brand-surface"
          >
            <Store size={18} />
            Visit Store
          </Link>

          <button
            type="button"
            onClick={handleLogout}
            disabled={loggingOut}
            className="flex w-full items-center gap-3 rounded-lg px-3 py-2.5 text-sm font-medium text-red-600 transition hover:bg-red-50 disabled:opacity-50"
          >
            <LogOut size={18} />
            {loggingOut ? 'Signing out...' : 'Sign out'}
          </button>
        </div>
      </aside>

      <div className="min-h-screen lg:pl-72">
        <header className="sticky top-0 z-30 flex h-20 items-center justify-between border-b border-brand-border bg-white/95 px-4 backdrop-blur sm:px-7 lg:px-9">
          <div className="flex items-center gap-3">
            <button
              type="button"
              aria-label="Open navigation"
              onClick={() => setMobileMenuOpen(true)}
              className="rounded-lg p-2 text-brand-dark hover:bg-brand-surface lg:hidden"
            >
              <Menu size={22} />
            </button>

            <div>
              <p className="text-xs font-medium text-brand-muted">
                ELNIKOLA Platform
              </p>
              <h1 className="text-lg font-bold text-brand-dark">
                Administration
              </h1>
            </div>
          </div>

          <span className="rounded-full border border-brand-border bg-brand-surface px-3 py-1.5 text-xs font-semibold text-brand-dark">
            Administrator
          </span>
        </header>

        <main className="mx-auto max-w-400 px-4 py-7 sm:px-7 lg:px-9 lg:py-9">
          {children}
        </main>
      </div>
    </div>
  );
}

export default AdminLayout;
