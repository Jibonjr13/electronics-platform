
import { lazy, Suspense, useEffect } from 'react';

import { QueryClient, QueryClientProvider } from '@tanstack/react-query';

import {
  BrowserRouter,
  Link,
  Route,
  Routes,
  useLocation,
} from 'react-router-dom';

import Navbar from './components/layout/Navbar';
import Footer from './components/layout/Footer';
import AuthFooter from './components/layout/AuthFooter';
import ShoppingChatbot from './components/chatbot/ShoppingChatbot';
import { FeedbackProvider } from './components/feedback/FeedbackProvider';

import { AuthProvider } from './context/AuthContext';
import ProtectedRoute from './components/auth/ProtectedRoute';
import { useAuth } from './context/useAuth';

// Public pages
const HomePage = lazy(() => import('./pages/home/HomePage'));
const ProductsPage = lazy(() => import('./pages/products/ProductsPage'));
const MarketplacePage = lazy(() => import('./pages/marketplace/MarketplacePage'));
const ProductDetailsPage = lazy(
  () => import('./pages/products/ProductDetailsPage')
);

// Authentication pages
const LoginPage = lazy(() => import('./pages/auth/LoginPage'));
const RegisterPage = lazy(() => import('./pages/auth/RegisterPage'));
const ForgotPasswordPage = lazy(
  () => import('./pages/auth/ForgotPasswordPage')
);
const ResetPasswordPage = lazy(
  () => import('./pages/auth/ResetPasswordPage')
);
const VerifyEmailPage = lazy(
  () => import('./pages/auth/VerifyEmailPage')
);

// Legal pages
const TermsOfServicePage = lazy(
  () => import('./pages/legal/TermsOfServicePage')
);
const PrivacyPolicyPage = lazy(
  () => import('./pages/legal/PrivacyPolicyPage')
);

// Customer pages
const AccountPage = lazy(() => import('./pages/account/AccountPage'));

const PublicUserProfilePage = lazy(
  () => import('./pages/profile/PublicUserProfilePage')
);

const CustomerVouchersPage = lazy(
  () => import('./pages/account/CustomerVouchersPage')
);

const NotificationsPage = lazy(
  () => import('./pages/notifications/NotificationsPage')
);

const TechnicianRefundInvestigationsPage = lazy(
  () => import('./pages/technician/TechnicianRefundInvestigationsPage')
);

const CartPage = lazy(() => import('./pages/cart/CartPage'));
const WishlistPage = lazy(() => import('./pages/wishlist/WishlistPage'));
const CheckoutPage = lazy(() => import('./pages/checkout/CheckoutPage'));

const MyOrdersPage = lazy(() => import('./pages/orders/MyOrdersPage'));
const OrderDetailsPage = lazy(
  () => import('./pages/orders/OrderDetailsPage')
);

// Admin pages
const AdminLayout = lazy(() => import('./pages/admin/AdminLayout'));

const AdminDashboardPage = lazy(
  () => import('./pages/admin/AdminDashboardPage')
);

const AdminProductsPage = lazy(
  () => import('./pages/admin/AdminProductsPage')
);

const AdminProductImagesPage = lazy(
  () => import('./pages/admin/AdminProductImagesPage')
);

const AdminBrandsPage = lazy(
  () => import('./pages/admin/AdminBrandsPage')
);

const AdminCategoriesPage = lazy(
  () => import('./pages/admin/AdminCategoriesPage')
);

const AdminSpecificationsPage = lazy(
  () => import('./pages/admin/AdminSpecificationsPage')
);

const AdminOrdersPage = lazy(
  () => import('./pages/admin/AdminOrdersPage')
);

const AdminOrderDetailsPage = lazy(
  () => import('./pages/admin/AdminOrderDetailsPage')
);

const AdminShippingMethodsPage = lazy(
  () => import('./pages/admin/AdminShippingMethodsPage')
);

const AdminRefundInvestigationsPage = lazy(
  () => import('./pages/admin/AdminRefundInvestigationsPage')
);

const AdminUsersPage = lazy(
  () => import('./pages/admin/AdminUsersPage')
);

const AdminAccountDeletionRequestsPage = lazy(
  () => import('./pages/admin/AdminAccountDeletionRequestsPage')
);

const AdminProductDiscountsPage = lazy(
  () => import('./pages/admin/AdminProductDiscountsPage')
);

const AdminCouponsPage = lazy(
  () => import('./pages/admin/AdminCouponsPage')
);

const AdminEmiOffersPage = lazy(
  () => import('./pages/admin/AdminEmiOffersPage')
);

const AdminHomepagePage = lazy(
  () => import('./pages/admin/AdminHomepagePage')
);

const AdminChatbotTicketsPage = lazy(
  () => import('./pages/admin/AdminChatbotTicketsPage')
);
const AdminMarketplaceReportsPage = lazy(() => import('./pages/admin/AdminMarketplaceReportsPage'));

const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      staleTime: 60 * 1000,
      retry: 1,
      refetchOnWindowFocus: false,
    },
  },
});

function PageLoader() {
  return (
    <div className="flex min-h-[50vh] items-center justify-center">
      <div
        className="h-10 w-10 animate-spin rounded-full border-4 border-gray-200 border-t-brand-orange"
        role="status"
        aria-label="Loading page"
      />
    </div>
  );
}

function NotFoundPage() {
  return (
    <div className="mx-auto max-w-360 px-4 py-24 text-center">
      <h1 className="text-3xl font-bold text-brand-dark">
        Page not found
      </h1>

      <p className="mt-2 text-brand-muted">
        The page you are looking for does not exist.
      </p>

      <Link
        to="/"
        className="mt-5 inline-block rounded-lg bg-brand-orange px-5 py-3 text-sm font-semibold text-white hover:bg-brand-orange-dark"
      >
        Back to home
      </Link>
    </div>
  );
}

function AppRoutes() {
  const location = useLocation();
  const { user } = useAuth();

  useEffect(() => {
    const root = document.documentElement;

    const preference = String(
      user?.themePreference || 'SYSTEM'
    ).toUpperCase();

    const media = window.matchMedia?.(
      '(prefers-color-scheme: dark)'
    );

    const applyTheme = () => {
      const dark =
        preference === 'DARK' ||
        (preference === 'SYSTEM' && Boolean(media?.matches));

      root.classList.toggle('dark', dark);
      root.dataset.theme = preference.toLowerCase();
    };

    applyTheme();

    if (preference !== 'SYSTEM' || !media) {
      return undefined;
    }

    media.addEventListener?.('change', applyTheme);

    return () => media.removeEventListener?.('change', applyTheme);
  }, [user?.themePreference]);

  const isAdminRoute = location.pathname.startsWith('/admin');
  const isPublicProfileRoute = /^\/users\/[^/]+$/.test(location.pathname);

  const isAccountArea =
    location.pathname === '/account' ||
    location.pathname.startsWith('/account/') ||
    location.pathname === '/notifications' ||
    location.pathname.startsWith('/marketplace');

  // Authentication pages use a compact legal footer.
  const isAuthRoute = [
    '/login',
    '/register',
    '/forgot-password',
    '/reset-password',
    '/verify-email',
  ].includes(location.pathname);

  return (
    <div className="min-h-screen bg-white">
      {!isAdminRoute && <Navbar />}

      <main>
        <Suspense fallback={<PageLoader />}>
          <Routes>
            {/* Public Routes */}
            <Route path="/" element={<HomePage />} />

            <Route path="/products" element={<ProductsPage />} />

            <Route path="/marketplace" element={<MarketplacePage />} />
            <Route path="/marketplace/listing/:listingId" element={<MarketplacePage />} />

            <Route
              path="/products/:id"
              element={<ProductDetailsPage />}
            />

            {/* Public User Profile */}
            <Route
              path="/users/:username"
              element={<PublicUserProfilePage />}
            />

            {/* Authentication Routes */}
            <Route path="/login" element={<LoginPage />} />

            <Route path="/register" element={<RegisterPage />} />

            <Route
              path="/forgot-password"
              element={<ForgotPasswordPage />}
            />

            <Route
              path="/reset-password"
              element={<ResetPasswordPage />}
            />

            <Route
              path="/verify-email"
              element={<VerifyEmailPage />}
            />

            {/* Legal Routes */}
            <Route
              path="/terms"
              element={<TermsOfServicePage />}
            />

            <Route
              path="/privacy"
              element={<PrivacyPolicyPage />}
            />

            {/* Customer Routes */}
            <Route
              path="/account"
              element={
                <ProtectedRoute>
                  <AccountPage />
                </ProtectedRoute>
              }
            />

            <Route
              path="/notifications"
              element={
                <ProtectedRoute>
                  <NotificationsPage />
                </ProtectedRoute>
              }
            />

            <Route
              path="/technician/refund-investigations"
              element={
                <ProtectedRoute roles="TECHNICIAN">
                  <TechnicianRefundInvestigationsPage />
                </ProtectedRoute>
              }
            />

            <Route
              path="/account/vouchers"
              element={
                <ProtectedRoute roles="CUSTOMER">
                  <CustomerVouchersPage />
                </ProtectedRoute>
              }
            />

            <Route
              path="/account/orders"
              element={
                <ProtectedRoute roles="CUSTOMER">
                  <MyOrdersPage />
                </ProtectedRoute>
              }
            />

            <Route
              path="/account/orders/:orderId"
              element={
                <ProtectedRoute roles="CUSTOMER">
                  <OrderDetailsPage />
                </ProtectedRoute>
              }
            />

            <Route
              path="/cart"
              element={
                <ProtectedRoute roles="CUSTOMER">
                  <CartPage />
                </ProtectedRoute>
              }
            />

            <Route
              path="/wishlist"
              element={
                <ProtectedRoute roles="CUSTOMER">
                  <WishlistPage />
                </ProtectedRoute>
              }
            />

            <Route
              path="/checkout"
              element={
                <ProtectedRoute roles="CUSTOMER">
                  <CheckoutPage />
                </ProtectedRoute>
              }
            />

            {/* Admin Routes */}
            <Route
              path="/admin"
              element={
                <ProtectedRoute roles="ADMIN">
                  <AdminLayout />
                </ProtectedRoute>
              }
            >
              <Route index element={<AdminDashboardPage />} />

              <Route
                path="homepage"
                element={<AdminHomepagePage />}
              />

              <Route
                path="chatbot-support"
                element={<AdminChatbotTicketsPage />}
              />

              <Route path="marketplace-reports" element={<AdminMarketplaceReportsPage />} />

              <Route
                path="products"
                element={<AdminProductsPage />}
              />

              <Route
                path="product-images"
                element={<AdminProductImagesPage />}
              />

              <Route
                path="product-discounts"
                element={<AdminProductDiscountsPage />}
              />

              <Route
                path="coupons"
                element={<AdminCouponsPage />}
              />

              <Route
                path="emi-offers"
                element={<AdminEmiOffersPage />}
              />

              <Route
                path="brands"
                element={<AdminBrandsPage />}
              />

              <Route
                path="categories"
                element={<AdminCategoriesPage />}
              />

              <Route
                path="specifications"
                element={<AdminSpecificationsPage />}
              />

              <Route
                path="orders"
                element={<AdminOrdersPage />}
              />

              <Route
                path="orders/:orderId"
                element={<AdminOrderDetailsPage />}
              />

              <Route
                path="shipping"
                element={<AdminShippingMethodsPage />}
              />

              <Route
                path="refund-investigations"
                element={<AdminRefundInvestigationsPage />}
              />

              <Route
                path="users"
                element={<AdminUsersPage />}
              />

              <Route
                path="account-deletion-requests"
                element={<AdminAccountDeletionRequestsPage />}
              />
            </Route>

            {/* 404 Route */}
            <Route path="*" element={<NotFoundPage />} />
          </Routes>
        </Suspense>
      </main>

      {/* Main website footer */}
      {!isAdminRoute && !isAccountArea && !isAuthRoute && !isPublicProfileRoute && (
        <Footer />
      )}

      {/* Compact footer for authentication pages */}
      {isAuthRoute && <AuthFooter />}

      {/* Shopping chatbot */}
      {!isAdminRoute && <ShoppingChatbot />}
    </div>
  );
}

function App() {
  return (
    <QueryClientProvider client={queryClient}>
      <FeedbackProvider>
        <AuthProvider>
          <BrowserRouter>
            <AppRoutes />
          </BrowserRouter>
        </AuthProvider>
      </FeedbackProvider>
    </QueryClientProvider>
  );
}

export default App;
