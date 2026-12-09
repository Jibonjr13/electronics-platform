
import axiosClient from './axiosClient';

export const getAdminDashboardSummary = async () => {
  const { data } = await axiosClient.get('/admin/dashboard/summary');
  return data;
};

export const getAdminRecentOrders = async (size = 10) => {
  const { data } = await axiosClient.get(
    '/admin/dashboard/recent-orders',
    { params: { size } },
  );

  return data;
};

export const getAdminTopSellingProducts = async (size = 10) => {
  const { data } = await axiosClient.get(
    '/admin/dashboard/top-selling-products',
    { params: { size } },
  );

  return data;
};

export const getAdminLowStockProducts = async (page = 0, size = 20) => {
  const { data } = await axiosClient.get(
    '/admin/dashboard/low-stock-products',
    { params: { page, size } },
  );

  return data;
};
