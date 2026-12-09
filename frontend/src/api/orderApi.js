import axiosClient from './axiosClient';

export const getMyOrders = async () => {
  const { data } = await axiosClient.get('/orders');
  return data;
};

export const getOrderDetails = async (orderId) => {
  const { data } = await axiosClient.get(`/orders/${orderId}`);
  return data;
};

export const cancelOrder = async (orderId) => {
  await axiosClient.post(`/orders/${orderId}/cancel`);
};
