import axiosClient from './axiosClient';

export const getCustomerShipment = async (orderId) => {
  const { data } = await axiosClient.get(`/orders/${orderId}/shipment`);
  return data;
};

export const getShipmentTrackingHistory = async (orderId) => {
  const { data } = await axiosClient.get(
    `/orders/${orderId}/shipment/tracking`,
  );
  return data;
};

export const getAdminOrderShipment = async (orderId) => {
  const { data } = await axiosClient.get(
    `/admin/orders/${orderId}/shipment`,
  );
  return data;
};

export const createOrderShipment = async (orderId, payload) => {
  const { data } = await axiosClient.post(
    `/admin/orders/${orderId}/shipment`,
    payload,
  );
  return data;
};

export const updateOrderShipmentStatus = async (orderId, payload) => {
  const { data } = await axiosClient.patch(
    `/admin/orders/${orderId}/shipment/status`,
    payload,
  );
  return data;
};
