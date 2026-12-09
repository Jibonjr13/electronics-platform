import { useQuery } from '@tanstack/react-query';
import {
  Activity,
  AlertCircle,
  ArrowRight,
  Boxes,
  CheckCircle2,
  Clock3,
  CreditCard,
  Package,
  RefreshCw,
  ShoppingCart,
  Truck,
  Users,
  XCircle,
} from 'lucide-react';
import { Link } from 'react-router-dom';

import {
  getAdminDashboardSummary,
  getAdminRecentOrders,
  getAdminTopSellingProducts,
  getAdminLowStockProducts,
} from '../../api/adminDashboardApi';

const currencyFormatter = new Intl.NumberFormat('en-BD', {
  style: 'currency',
  currency: 'BDT',
  maximumFractionDigits: 2,
});

const numberFormatter = new Intl.NumberFormat('en-BD');

function formatCurrency(value) {
  return currencyFormatter.format(Number(value ?? 0));
}

function formatNumber(value) {
  return numberFormatter.format(Number(value ?? 0));
}

function formatDate(value) {
  if (!value) return '—';

  const date = new Date(value);

  if (Number.isNaN(date.getTime())) return '—';

  return new Intl.DateTimeFormat('en-BD', {
    day: '2-digit',
    month: 'short',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  }).format(date);
}

function getStatusStyle(status) {
  const styles = {
    PENDING: 'bg-amber-50 text-amber-700 ring-amber-100',
    CONFIRMED: 'bg-blue-50 text-blue-700 ring-blue-100',
    PROCESSING: 'bg-violet-50 text-violet-700 ring-violet-100',
    SHIPPED: 'bg-indigo-50 text-indigo-700 ring-indigo-100',
    DELIVERED: 'bg-emerald-50 text-emerald-700 ring-emerald-100',
    CANCELLED: 'bg-red-50 text-red-700 ring-red-100',
  };

  return styles[status] || 'bg-gray-100 text-gray-600 ring-gray-200';
}

function SectionError({ onRetry }) {
  return (
    <div className="flex flex-col items-center justify-center gap-3 px-5 py-12 text-center">
      <div className="flex size-11 items-center justify-center rounded-full bg-red-50">
        <AlertCircle size={22} className="text-red-500" />
      </div>

      <div>
        <p className="text-sm font-semibold text-[#182238]">
          Unable to load this information
        </p>
        <p className="mt-1 text-xs text-[#929BAB]">
          Something went wrong while retrieving the data.
        </p>
      </div>

      <button
        type="button"
        onClick={onRetry}
        className="inline-flex items-center gap-2 rounded-lg px-3 py-2 text-sm font-semibold text-[#E87525] transition hover:bg-orange-50"
      >
        <RefreshCw size={15} />
        Try again
      </button>
    </div>
  );
}

function LoadingRows({ count = 4 }) {
  return (
    <div className="space-y-4 p-5">
      {Array.from({ length: count }).map((_, index) => (
        <div
          key={index}
          className="h-11 animate-pulse rounded-lg bg-[#F1F3F7]"
        />
      ))}
    </div>
  );
}

function SectionHeading({ title, description, action }) {
  return (
    <div className="flex items-center justify-between gap-3 border-b border-[#EDF0F4] px-5 py-4 sm:px-6">
      <div className="min-w-0">
        <h2 className="text-[14px] font-bold text-[#182238]">
          {title}
        </h2>
        <p className="mt-1 text-xs text-[#929BAB]">
          {description}
        </p>
      </div>

      {action}
    </div>
  );
}

function StatCard({ title, value, icon: Icon, description, accent, iconColor }) {
  return (
    <div className="group rounded-2xl border border-[#E8EBF1] bg-white p-5 shadow-[0_2px_8px_rgba(24,34,56,0.025)] transition duration-200 hover:-translate-y-0.5 hover:shadow-[0_8px_24px_rgba(24,34,56,0.07)]">
      <div className="flex items-start justify-between gap-3">
        <div className="min-w-0">
          <p className="text-[12px] font-medium text-[#8992A2]">
            {title}
          </p>

          <p className="mt-3 wrap-break-word text-[25px] font-bold tracking-tight text-[#182238] sm:text-[28px]">
            {value}
          </p>

          <p className="mt-2 text-[11px] leading-5 text-[#929BAB]">
            {description}
          </p>
        </div>

        <div className={`flex size-11 shrink-0 items-center justify-center rounded-xl ${accent}`}>
          <Icon size={21} className={iconColor} strokeWidth={1.9} />
        </div>
      </div>
    </div>
  );
}

function SummarySection({ data, isLoading, isError, onRetry }) {
  if (isLoading) {
    return (
      <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
        {Array.from({ length: 4 }).map((_, index) => (
          <div
            key={index}
            className="h-33 animate-pulse rounded-2xl bg-white"
          />
        ))}
      </div>
    );
  }

  if (isError || !data) {
    return (
      <div className="rounded-2xl border border-[#E8EBF1] bg-white">
        <SectionError onRetry={onRetry} />
      </div>
    );
  }

  const stats = [
    {
      title: 'Total orders',
      value: formatNumber(data.totalOrders),
      description: 'All recorded orders',
      icon: ShoppingCart,
      accent: 'bg-orange-50',
      iconColor: 'text-[#E87525]',
    },
    {
      title: 'Total customers',
      value: formatNumber(data.totalCustomers),
      description: 'Registered customers',
      icon: Users,
      accent: 'bg-blue-50',
      iconColor: 'text-blue-600',
    },
    {
      title: 'Active products',
      value: formatNumber(data.activeProducts),
      description: 'Currently active products',
      icon: Boxes,
      accent: 'bg-violet-50',
      iconColor: 'text-violet-600',
    },
    {
      title: 'Net payments received',
      value: formatCurrency(data.netPaymentsReceived),
      description: 'Net received payment amount',
      icon: CreditCard,
      accent: 'bg-emerald-50',
      iconColor: 'text-emerald-600',
    },
  ];

  return (
    <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
      {stats.map((stat) => (
        <StatCard key={stat.title} {...stat} />
      ))}
    </div>
  );
}

function OrderStatusOverview({ data }) {
  const statuses = [
    { label: 'Pending', value: data.pendingOrders, color: '#F59E0B' },
    { label: 'Confirmed', value: data.confirmedOrders, color: '#3B82F6' },
    { label: 'Processing', value: data.processingOrders, color: '#8B5CF6' },
    { label: 'Shipped', value: data.shippedOrders, color: '#6366F1' },
    { label: 'Delivered', value: data.deliveredOrders, color: '#10B981' },
    { label: 'Cancelled', value: data.cancelledOrders, color: '#EF4444' },
  ];

  const total = Number(data.totalOrders || 0);

  let currentAngle = 0;

  const gradientSegments = statuses
    .map((status) => {
      const value = Math.max(0, Number(status.value || 0));
      const percentage = total > 0 ? (value / total) * 100 : 0;

      if (percentage <= 0) return null;

      const start = currentAngle;
      currentAngle += percentage * 3.6;

      return `${status.color} ${start}deg ${currentAngle}deg`;
    })
    .filter(Boolean);

  const donutBackground =
    total > 0 && gradientSegments.length
      ? `conic-gradient(${gradientSegments.join(', ')})`
      : '#EDF0F4';

  return (
    <section className="h-full overflow-hidden rounded-2xl border border-[#E8EBF1] bg-white">
      <SectionHeading
        title="Order status overview"
        description="Current distribution of all orders"
      />

      <div className="grid items-center gap-7 p-5 sm:grid-cols-[minmax(180px,0.9fr)_1.1fr] sm:p-6">
        <div className="flex justify-center">
          <div className="relative flex size-47.5 items-center justify-center rounded-full sm:size-52.5">
            <div
              className="absolute inset-0 rounded-full"
              style={{ background: donutBackground }}
            />

            <div className="absolute inset-4.25 flex flex-col items-center justify-center rounded-full bg-white shadow-[0_0_0_1px_rgba(24,34,56,0.04)]">
              <span className="text-[11px] font-medium text-[#929BAB]">
                Total orders
              </span>
              <span className="mt-1 text-[32px] font-bold tracking-tight text-[#182238]">
                {formatNumber(total)}
              </span>
              <span className="mt-0.5 text-[10px] text-[#929BAB]">
                All statuses
              </span>
            </div>
          </div>
        </div>

        <div className="grid grid-cols-2 gap-x-4 gap-y-5">
          {statuses.map((status) => {
            const value = Number(status.value || 0);
            const percentage = total > 0 ? (value / total) * 100 : 0;

            return (
              <div key={status.label} className="min-w-0">
                <div className="flex items-center gap-2">
                  <span
                    className="size-2.5 shrink-0 rounded-full"
                    style={{ backgroundColor: status.color }}
                  />
                  <span className="truncate text-[11px] font-medium text-[#8992A2]">
                    {status.label}
                  </span>
                </div>

                <div className="mt-1.5 flex items-baseline gap-2">
                  <span className="text-[19px] font-bold text-[#182238]">
                    {formatNumber(value)}
                  </span>
                  <span className="text-[10px] text-[#929BAB]">
                    {percentage.toFixed(1)}%
                  </span>
                </div>
              </div>
            );
          })}
        </div>
      </div>
    </section>
  );
}

function OrderQuickOverview({ data }) {
  const items = [
    {
      label: 'Pending orders',
      value: data.pendingOrders,
      icon: Clock3,
      color: 'text-amber-600',
      background: 'bg-amber-50',
    },
    {
      label: 'Processing orders',
      value: data.processingOrders,
      icon: Activity,
      color: 'text-violet-600',
      background: 'bg-violet-50',
    },
    {
      label: 'Shipped orders',
      value: data.shippedOrders,
      icon: Truck,
      color: 'text-indigo-600',
      background: 'bg-indigo-50',
    },
    {
      label: 'Completed orders',
      value: data.deliveredOrders,
      icon: CheckCircle2,
      color: 'text-emerald-600',
      background: 'bg-emerald-50',
    },
    {
      label: 'Cancelled orders',
      value: data.cancelledOrders,
      icon: XCircle,
      color: 'text-red-600',
      background: 'bg-red-50',
    },
  ];

  return (
    <section className="overflow-hidden rounded-2xl border border-[#E8EBF1] bg-white">
      <SectionHeading
        title="Order quick overview"
        description="A quick look at order activity"
        action={
          <Link
            to="/admin/orders"
            className="text-xs font-semibold text-[#E87525] hover:text-[#C85D19]"
          >
            Manage
          </Link>
        }
      />

      <div className="divide-y divide-[#EDF0F4] px-5 sm:px-6">
        {items.map((item) => {
          const Icon = item.icon;

          return (
            <div
              key={item.label}
              className="flex items-center justify-between gap-3 py-3.5"
            >
              <div className="flex min-w-0 items-center gap-3">
                <div className={`flex size-9 shrink-0 items-center justify-center rounded-xl ${item.background}`}>
                  <Icon size={17} className={item.color} />
                </div>

                <span className="truncate text-[12px] font-medium text-[#596579]">
                  {item.label}
                </span>
              </div>

              <span className="text-[16px] font-bold text-[#182238]">
                {formatNumber(item.value)}
              </span>
            </div>
          );
        })}
      </div>

      <div className="border-t border-[#EDF0F4] bg-[#FAFBFC] px-5 py-3.5 sm:px-6">
        <div className="flex items-center justify-between">
          <span className="text-xs font-medium text-[#8992A2]">
            All orders
          </span>
          <span className="text-sm font-bold text-[#182238]">
            {formatNumber(data.totalOrders)}
          </span>
        </div>
      </div>
    </section>
  );
}

function RecentOrdersSection({ data, isLoading, isError, onRetry }) {
  return (
    <section className="overflow-hidden rounded-2xl border border-[#E8EBF1] bg-white">
      <SectionHeading
        title="Recent orders"
        description="Latest customer orders"
        action={
          <Link
            to="/admin/orders"
            className="inline-flex shrink-0 items-center gap-1.5 rounded-lg px-3 py-2 text-xs font-semibold text-[#E87525] transition hover:bg-orange-50"
          >
            View all
            <ArrowRight size={15} />
          </Link>
        }
      />

      {isLoading ? (
        <LoadingRows />
      ) : isError ? (
        <SectionError onRetry={onRetry} />
      ) : !data?.length ? (
        <div className="px-5 py-14 text-center">
          <div className="mx-auto flex size-11 items-center justify-center rounded-full bg-[#F1F3F7]">
            <ShoppingCart size={20} className="text-[#929BAB]" />
          </div>
          <p className="mt-3 text-sm font-medium text-[#596579]">
            No orders have been placed yet.
          </p>
        </div>
      ) : (
        <div className="overflow-x-auto">
          <table className="w-full min-w-190 text-left text-sm">
            <thead className="bg-[#F8F9FB] text-[11px] text-[#8992A2]">
              <tr>
                <th className="px-6 py-3.5 font-semibold">Order</th>
                <th className="px-6 py-3.5 font-semibold">Customer</th>
                <th className="px-6 py-3.5 font-semibold">Date</th>
                <th className="px-6 py-3.5 font-semibold">Amount</th>
                <th className="px-6 py-3.5 font-semibold">Status</th>
              </tr>
            </thead>

            <tbody className="divide-y divide-[#EDF0F4]">
              {data.map((order) => (
                <tr
                  key={order.id}
                  className="transition hover:bg-[#FAFBFC]"
                >
                  <td className="whitespace-nowrap px-6 py-4">
                    <span className="font-semibold text-[#182238]">
                      {order.orderNumber}
                    </span>
                  </td>

                  <td className="px-6 py-4">
                    <p className="font-medium text-[#182238]">
                      {order.customerName}
                    </p>
                    <p className="mt-1 text-[11px] text-[#929BAB]">
                      {order.customerEmail}
                    </p>
                  </td>

                  <td className="whitespace-nowrap px-6 py-4 text-xs text-[#778195]">
                    {formatDate(order.createdAt)}
                  </td>

                  <td className="whitespace-nowrap px-6 py-4 font-semibold text-[#182238]">
                    {formatCurrency(order.totalAmount)}
                  </td>

                  <td className="px-6 py-4">
                    <span
                      className={`inline-flex whitespace-nowrap rounded-full px-2.5 py-1 text-[10px] font-semibold ring-1 ring-inset ${getStatusStyle(order.status)}`}
                    >
                      {order.status?.replaceAll('_', ' ')}
                    </span>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </section>
  );
}

function TopProductsSection({ data, isLoading, isError, onRetry }) {
  const maxSold = Math.max(
    1,
    ...(data || []).map((product) =>
      Number(product.totalQuantitySold || 0)
    )
  );

  return (
    <section className="overflow-hidden rounded-2xl border border-[#E8EBF1] bg-white">
      <SectionHeading
        title="Top-selling products"
        description="Best-selling products by quantity"
      />

      {isLoading ? (
        <LoadingRows />
      ) : isError ? (
        <SectionError onRetry={onRetry} />
      ) : !data?.length ? (
        <div className="px-5 py-12 text-center text-sm text-[#8992A2]">
          No sales data available yet.
        </div>
      ) : (
        <div className="divide-y divide-[#EDF0F4]">
          {data.map((product, index) => {
            const sold = Number(product.totalQuantitySold || 0);
            const percentage = (sold / maxSold) * 100;

            return (
              <div
                key={product.productId}
                className="flex items-center gap-3 px-5 py-4 sm:px-6"
              >
                <span
                  className={`flex size-9 shrink-0 items-center justify-center rounded-xl text-xs font-bold ${
                    index === 0
                      ? 'bg-orange-50 text-[#E87525]'
                      : 'bg-[#F1F3F7] text-[#778195]'
                  }`}
                >
                  {String(index + 1).padStart(2, '0')}
                </span>

                <div className="flex size-10 shrink-0 items-center justify-center rounded-xl bg-[#F5F6FA]">
                  <Package size={19} className="text-[#8992A2]" />
                </div>

                <div className="min-w-0 flex-1">
                  <p className="truncate text-[13px] font-semibold text-[#182238]">
                    {product.productName}
                  </p>

                  <p className="mt-1 truncate text-[11px] text-[#929BAB]">
                    SKU: {product.sku}
                  </p>

                  <div className="mt-2 h-1.5 overflow-hidden rounded-full bg-[#F0F2F6]">
                    <div
                      className="h-full rounded-full bg-[#E87525] transition-all duration-500"
                      style={{ width: `${percentage}%` }}
                    />
                  </div>
                </div>

                <div className="shrink-0 text-right">
                  <p className="text-[15px] font-bold text-[#182238]">
                    {formatNumber(sold)}
                  </p>
                  <p className="mt-0.5 text-[10px] text-[#929BAB]">
                    Sold
                  </p>
                </div>
              </div>
            );
          })}
        </div>
      )}
    </section>
  );
}

function LowStockSection({ data, isLoading, isError, onRetry }) {
  return (
    <section className="overflow-hidden rounded-2xl border border-[#E8EBF1] bg-white">
      <SectionHeading
        title="Low-stock products"
        description="Products requiring stock attention"
        action={
          <span className="inline-flex shrink-0 items-center gap-1.5 rounded-full bg-red-50 px-2.5 py-1.5 text-[10px] font-semibold text-red-600">
            <AlertCircle size={12} />
            Needs attention
          </span>
        }
      />

      {isLoading ? (
        <LoadingRows />
      ) : isError ? (
        <SectionError onRetry={onRetry} />
      ) : !data?.length ? (
        <div className="px-5 py-12 text-center text-sm text-[#8992A2]">
          No low-stock products found.
        </div>
      ) : (
        <div className="divide-y divide-[#EDF0F4]">
          {data.map((product) => {
            const stock = Number(product.stockQuantity ?? 0);
            const critical = stock <= 2;

            return (
              <div
                key={product.productId}
                className="flex items-center gap-3 px-5 py-4 sm:px-6"
              >
                <div
                  className={`flex size-10 shrink-0 items-center justify-center rounded-xl ${
                    critical
                      ? 'bg-red-50 text-red-500'
                      : 'bg-amber-50 text-amber-600'
                  }`}
                >
                  <Package size={19} strokeWidth={1.9} />
                </div>

                <div className="min-w-0 flex-1">
                  <p className="truncate text-[13px] font-semibold text-[#182238]">
                    {product.productName}
                  </p>

                  <p className="mt-1 truncate text-[11px] text-[#929BAB]">
                    {product.sku}
                  </p>
                </div>

                <div className="shrink-0 text-right">
                  <p
                    className={`text-[13px] font-bold ${
                      critical ? 'text-red-600' : 'text-amber-600'
                    }`}
                  >
                    {formatNumber(stock)} units
                  </p>

                  <p className="mt-1 text-[10px] text-[#929BAB]">
                    {formatCurrency(product.price)}
                  </p>
                </div>
              </div>
            );
          })}
        </div>
      )}
    </section>
  );
}

function AdminDashboardPage() {
  const summaryQuery = useQuery({
    queryKey: ['admin-dashboard', 'summary'],
    queryFn: getAdminDashboardSummary,
  });

  const recentOrdersQuery = useQuery({
    queryKey: ['admin-dashboard', 'recent-orders'],
    queryFn: () => getAdminRecentOrders(10),
  });

  const topProductsQuery = useQuery({
    queryKey: ['admin-dashboard', 'top-selling-products'],
    queryFn: () => getAdminTopSellingProducts(10),
  });

  const lowStockQuery = useQuery({
    queryKey: ['admin-dashboard', 'low-stock-products'],
    queryFn: () => getAdminLowStockProducts(0, 20),
  });

  const refreshDashboard = () => {
    summaryQuery.refetch();
    recentOrdersQuery.refetch();
    topProductsQuery.refetch();
    lowStockQuery.refetch();
  };

  const isRefreshing =
    summaryQuery.isFetching ||
    recentOrdersQuery.isFetching ||
    topProductsQuery.isFetching ||
    lowStockQuery.isFetching;

  return (
    <div className="space-y-6 sm:space-y-7">
      {/* Page heading */}
      <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-center">
        <div>
          <div className="flex items-center gap-2">
            <span className="size-2 rounded-full bg-[#E87525]" />
            <p className="text-[11px] font-bold uppercase tracking-[0.13em] text-[#E87525]">
              Store overview
            </p>
          </div>

          <h1 className="mt-2 text-[27px] font-bold tracking-tight text-[#182238] sm:text-[32px]">
            Dashboard
          </h1>

          <p className="mt-1.5 text-[13px] text-[#8992A2]">
            Monitor orders, customers, products and store performance.
          </p>
        </div>

        <button
          type="button"
          onClick={refreshDashboard}
          disabled={isRefreshing}
          className="inline-flex items-center justify-center gap-2 self-start rounded-xl border border-[#E3E7EE] bg-white px-4 py-2.5 text-[12px] font-semibold text-[#596579] shadow-sm transition hover:border-[#E87525]/30 hover:bg-orange-50 hover:text-[#E87525] disabled:cursor-not-allowed disabled:opacity-60 sm:self-auto"
        >
          <RefreshCw
            size={15}
            className={isRefreshing ? 'animate-spin' : ''}
          />
          {isRefreshing ? 'Refreshing...' : 'Refresh data'}
        </button>
      </div>

      {/* Main statistics */}
      <SummarySection
        data={summaryQuery.data}
        isLoading={summaryQuery.isLoading}
        isError={summaryQuery.isError}
        onRetry={summaryQuery.refetch}
      />

      {/* Order analytics */}
      {summaryQuery.data && !summaryQuery.isError && (
        <div className="grid items-stretch gap-5 xl:grid-cols-5">
          <div className="xl:col-span-3">
            <OrderStatusOverview data={summaryQuery.data} />
          </div>

          <div className="xl:col-span-2">
            <OrderQuickOverview data={summaryQuery.data} />
          </div>
        </div>
      )}

      {/* Recent orders and product insights */}
      <div className="grid items-start gap-5 2xl:grid-cols-[minmax(0,1.55fr)_minmax(340px,0.85fr)]">
        <RecentOrdersSection
          data={recentOrdersQuery.data}
          isLoading={recentOrdersQuery.isLoading}
          isError={recentOrdersQuery.isError}
          onRetry={recentOrdersQuery.refetch}
        />

        <div className="grid gap-5 md:grid-cols-2 2xl:grid-cols-1">
          <TopProductsSection
            data={topProductsQuery.data}
            isLoading={topProductsQuery.isLoading}
            isError={topProductsQuery.isError}
            onRetry={topProductsQuery.refetch}
          />

          <LowStockSection
            data={lowStockQuery.data}
            isLoading={lowStockQuery.isLoading}
            isError={lowStockQuery.isError}
            onRetry={lowStockQuery.refetch}
          />
        </div>
      </div>
    </div>
  );
}

export default AdminDashboardPage;
