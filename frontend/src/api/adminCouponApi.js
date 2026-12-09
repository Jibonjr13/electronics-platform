import axiosClient from './axiosClient';

export const getAdminCoupons = async () => {
  const { data } = await axiosClient.get('/admin/coupons');
  return data;
};

export const createAdminCoupon = async (payload) => {
  const { data } = await axiosClient.post('/admin/coupons', payload);
  return data;
};

export const updateAdminCoupon = async (id, payload) => {
  const { data } = await axiosClient.put(`/admin/coupons/${id}`, payload);
  return data;
};

export const updateAdminCouponStatus = async (id, status) => {
  const { data } = await axiosClient.patch(`/admin/coupons/${id}/status`, { status });
  return data;
};
