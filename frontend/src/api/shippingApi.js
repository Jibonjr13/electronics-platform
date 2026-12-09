import axiosClient from './axiosClient';

export const getShippingMethods = async () => {
  const { data } = await axiosClient.get('/shipping-methods');
  return data;
};

export const getAdminShippingMethods = async () => {
  const { data } = await axiosClient.get('/shipping-methods/admin');
  return data;
};

export const createShippingMethod = async (payload) => {
  const { data } = await axiosClient.post('/shipping-methods', payload);
  return data;
};

export const updateShippingMethod = async (id, payload) => {
  const { data } = await axiosClient.put(
    `/shipping-methods/${id}`,
    payload,
  );
  return data;
};
