import axiosClient from './axiosClient';

export const getAdminProductDiscounts = async () => {
  const { data } = await axiosClient.get('/admin/product-discounts');
  return data;
};

export const createProductDiscount = async (payload) => {
  const { data } = await axiosClient.post('/admin/product-discounts', payload);
  return data;
};

export const updateProductDiscount = async (id, payload) => {
  const { data } = await axiosClient.put(`/admin/product-discounts/${id}`, payload);
  return data;
};

export const disableProductDiscount = async (id) => {
  const { data } = await axiosClient.patch(`/admin/product-discounts/${id}/disable`);
  return data;
};
