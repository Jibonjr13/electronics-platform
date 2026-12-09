
import axiosClient from './axiosClient';

export const getAdminProducts = async () => {
  const { data } = await axiosClient.get('/products/admin');
  return data;
};

export const getAdminProductById = async (productId) => {
  const { data } = await axiosClient.get(
    `/products/admin/${productId}`,
  );

  return data;
};

export const createAdminProduct = async (payload) => {
  const { data } = await axiosClient.post('/products', payload);
  return data;
};

export const updateAdminProduct = async (productId, payload) => {
  const { data } = await axiosClient.put(
    `/products/${productId}`,
    payload,
  );

  return data;
};

export const patchAdminProduct = async (productId, payload) => {
  const { data } = await axiosClient.patch(
    `/products/${productId}`,
    payload,
  );

  return data;
};

export const deactivateAdminProduct = async (productId) => {
  await axiosClient.delete(`/products/${productId}`);
};
