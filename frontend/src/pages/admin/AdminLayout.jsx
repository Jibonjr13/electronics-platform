import { useState } from 'react';
import {
  Activity,
  Boxes,
  Percent,
  TicketPercent,
  CreditCard,
  FolderTree,
  Images,
  LayoutDashboard,
  Megaphone,
  Flag,
  Bot,
  LogOut,
  Menu,
  Package,
  ShieldAlert,
  SlidersHorizontal,
  ShoppingBag,
  Store,
  Truck,
  Users,
  UserX,
  X,
} from 'lucide-react';
import {
  Link,
  NavLink,
  Outlet,
  useNavigate,
} from 'react-router-dom';
import { useAuth } from '../../context/useAuth';

const navigation = [
  {
    title: 'STOREFRONT',
    items: [
      { label: 'Homepage Management', path: '/admin/homepage', icon: Megaphone },
      { label: 'Chatbot Support', path: '/admin/chatbot-support', icon: Bot },
      { label: 'Marketplace Reports', path: '/admin/marketplace-reports', icon: Flag },
    ],
  },
  {
    title: 'OVERVIEW',
    items: [
      {
        label: 'Dashboard',
        path: '/admin',
        icon: LayoutDashboard,
        end: true,
      },
    ],
  },
  {
    title: 'CATALOG',
    items: [
      {
        label: 'Products',
        path: '/admin/products',
        icon: Package,
      },
      {
        label: 'Product Images',
        path: '/admin/product-images',
        icon: Images,
      },
      {
        label: 'Product Discounts',
        path: '/admin/product-discounts',
        icon: Percent,
      },
      {
        label: 'Coupons & Vouchers',
        path: '/admin/coupons',
        icon: TicketPercent,
      },
      {
        label: 'Issuer EMI Offers',
        path: '/admin/emi-offers',
        icon: CreditCard,
      },
      {
        label: 'Brands',
        path: '/admin/brands',
        icon: Store,
      },
      {
        label: 'Categories',
        path: '/admin/categories',
        icon: FolderTree,
      },
      {
        label: 'Specifications',
        path: '/admin/specifications',
        icon: SlidersHorizontal,
      },
    ],
  },
  {
    title: 'OPERATIONS',
    items: [
      {
        label: 'Orders',
        path: '/admin/orders',
        icon: ShoppingBag,
      },
      {
        label: 'Shipping',
        path: '/admin/shipping',
        icon: Truck,
      },
      {
        label: 'Refund Investigations',
        path: '/admin/refund-investigations',
        icon: ShieldAlert,
      },
    ],
  },
  {
    title: 'MANAGEMENT',
    items: [
      {
        label: 'Users',
        path: '/admin/users',
        icon: Users,
      },
      {
        label: 'Deletion Requests',
        path: '/admin/account-deletion-requests',
        icon: UserX,
      },
    ],
  },
];

function AdminLayout() {
  const [sidebarOpen, setSidebarOpen] = useState(false);
  const [loggingOut, setLoggingOut] = useState(false);

  const navigate = useNavigate();
  const { user, logout } = useAuth();

  const handleLogout = async () => {
    if (loggingOut) return;

    setLoggingOut(true);

    try {
      await logout();
    } catch {
      // Authentication context handles local session cleanup.
    } finally {
      navigate('/login', { replace: true });
    }
  };

  const displayName =
    user?.name ||
    user?.fullName ||
    user?.email?.split('@')[0] ||
    'Administrator';

  const initial = displayName.charAt(0).toUpperCase();

  return (
    <div className="min-h-screen bg-[#F5F6FA] text-[#182238]">
      {/* Mobile overlay */}
      {sidebarOpen && (
        <button
          type="button"
          aria-label="Close navigation"
          onClick={() => setSidebarOpen(false)}
          className="fixed inset-0 z-40 bg-slate-950/40 backdrop-blur-[2px] lg:hidden"
        />
      )}

      {/* Sidebar */}
      <aside
        className={`fixed inset-y-0 left-0 z-50 flex w-68 flex-col border-r border-[#DDE2EA] bg-[#EAEDF3] transition-transform duration-300 lg:translate-x-0 ${
          sidebarOpen ? 'translate-x-0' : '-translate-x-full'
        }`}
      >
        {/* Brand */}
        <div className="flex h-19 items-center justify-between border-b border-[#DDE2EA] px-6">
          <Link
            to="/admin"
            onClick={() => setSidebarOpen(false)}
            className="flex items-center gap-3"
          >
            <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-[#E87525] text-white shadow-sm">
              <Boxes size={22} strokeWidth={2.2} />
            </div>

            <div>
              <h1 className="text-[17px] font-bold tracking-tight text-[#182238]">
                ELNIKOLA
              </h1>
              <p className="mt-0.5 text-[11px] font-semibold uppercase tracking-[0.15em] text-[#778195]">
                Administration
              </p>
            </div>
          </Link>

          <button
            type="button"
            onClick={() => setSidebarOpen(false)}
            aria-label="Close sidebar"
            className="rounded-lg p-2 text-[#647087] transition hover:bg-white hover:text-[#182238] lg:hidden"
          >
            <X size={20} />
          </button>
        </div>

        {/* Navigation */}
        <nav className="flex-1 space-y-7 overflow-y-auto px-4 py-6">
          {navigation.map((section) => (
            <div key={section.title}>
              <p className="mb-3 px-3 text-[10px] font-bold tracking-[0.16em] text-[#8992A2]">
                {section.title}
              </p>

              <div className="space-y-1">
                {section.items.map((item) => {
                  const Icon = item.icon;

                  return (
                    <NavLink
                      key={item.path}
                      to={item.path}
                      end={item.end}
                      onClick={() => setSidebarOpen(false)}
                      className={({ isActive }) =>
                        `group flex items-center gap-3 rounded-xl px-3 py-2.5 text-[13px] font-medium transition-all duration-200 ${
                          isActive
                            ? 'bg-white text-[#E87525] shadow-sm ring-1 ring-[#E87525]/10'
                            : 'text-[#596579] hover:bg-white/70 hover:text-[#182238]'
                        }`
                      }
                    >
                      {({ isActive }) => (
                        <>
                          <Icon
                            size={18}
                            strokeWidth={isActive ? 2.3 : 1.9}
                            className={
                              isActive
                                ? 'text-[#E87525]'
                                : 'text-[#8993A4] group-hover:text-[#596579]'
                            }
                          />

                          <span className="flex-1">{item.label}</span>

                          {isActive && (
                            <span className="h-1.5 w-1.5 rounded-full bg-[#E87525]" />
                          )}
                        </>
                      )}
                    </NavLink>
                  );
                })}
              </div>
            </div>
          ))}
        </nav>

        {/* Sidebar footer */}
        <div className="border-t border-[#DDE2EA] p-4">
          <Link
            to="/"
            className="mb-2 flex items-center gap-3 rounded-xl px-3 py-2.5 text-[13px] font-medium text-[#596579] transition hover:bg-white/70 hover:text-[#182238]"
          >
            <Activity size={18} />
            <span>Visit Storefront</span>
          </Link>

          <button
            type="button"
            onClick={handleLogout}
            disabled={loggingOut}
            className="flex w-full items-center gap-3 rounded-xl px-3 py-2.5 text-[13px] font-medium text-[#B54747] transition hover:bg-red-50 disabled:cursor-not-allowed disabled:opacity-60"
          >
            <LogOut size={18} />
            <span>{loggingOut ? 'Signing out...' : 'Sign out'}</span>
          </button>

          <div className="mt-4 flex items-center gap-2 px-3 text-[10px] text-[#8992A2]">
            <span className="h-1.5 w-1.5 rounded-full bg-emerald-500" />
            <span>Administration Panel</span>
          </div>
        </div>
      </aside>

      {/* Main area */}
      <div className="min-h-screen lg:pl-68">
        {/* Header */}
        <header className="sticky top-0 z-30 flex h-19 items-center justify-between border-b border-[#E7EAF0] bg-white/95 px-4 backdrop-blur-md sm:px-6 lg:px-9">
          <div className="flex min-w-0 items-center gap-3">
            <button
              type="button"
              aria-label="Open navigation"
              aria-expanded={sidebarOpen}
              onClick={() => setSidebarOpen(true)}
              className="rounded-xl border border-[#E7EAF0] p-2 text-[#596579] transition hover:bg-[#F5F6FA] lg:hidden"
            >
              <Menu size={20} />
            </button>

            <div className="min-w-0">
              <p className="text-[11px] font-medium text-[#929BAB]">
                ELNIKOLA Platform
              </p>
              <h2 className="truncate text-[15px] font-bold text-[#182238] sm:text-[16px]">
                Administration
              </h2>
            </div>
          </div>

          <div className="flex items-center gap-3 sm:gap-4">
            <div className="hidden text-right sm:block">
              <p className="text-[13px] font-semibold text-[#182238]">
                {displayName}
              </p>
              <p className="mt-0.5 text-[11px] text-[#929BAB]">
                Administrator
              </p>
            </div>

            <div className="flex h-10 w-10 items-center justify-center rounded-full border border-[#F5C9A8] bg-[#FFF1E7] text-sm font-bold text-[#D96820]">
              {initial}
            </div>
          </div>
        </header>

        {/* Page content */}
        <main className="min-h-[calc(100vh-76px)] px-4 py-6 sm:px-6 sm:py-8 lg:px-9">
          <div className="mx-auto w-full max-w-[1600px]">
            <Outlet />
          </div>
        </main>

        <footer className="border-t border-[#E7EAF0] bg-white px-6 py-4 text-center text-[11px] text-[#929BAB]">
          ELNIKOLA Platform Administration
        </footer>
      </div>
    </div>
  );
}

export default AdminLayout;
