
import axiosClient from './axiosClient';

export const getAdminOrders = async (
  page = 0,
  size = 20,
  filters = {},
) => {
  const params = {
    page,
    size,
  };

  if (filters.search?.trim()) {
    params.search = filters.search.trim();
  }

  if (filters.status) {
    params.status = filters.status;
  }

  if (filters.fromDate) {
    params.fromDate = filters.fromDate;
  }

  if (filters.toDate) {
    params.toDate = filters.toDate;
  }

  if (filters.sort) {
    params.sort = filters.sort;
  }

  const { data } = await axiosClient.get('/admin/orders', {
    params,
  });

  return data;
};

export const getAdminOrderDetails = async (orderId) => {
  const { data } = await axiosClient.get(`/admin/orders/${orderId}`);
  return data;
};

export const updateAdminOrderStatus = async (orderId, payload) => {
  await axiosClient.patch(`/admin/orders/${orderId}/status`, payload);
};
