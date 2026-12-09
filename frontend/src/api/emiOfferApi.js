import axiosClient from './axiosClient';

export const getAdminEmiOffers = async () => {
  const { data } = await axiosClient.get('/admin/emi-offers');
  return data;
};

export const createEmiOffer = async (payload) => {
  const { data } = await axiosClient.post('/admin/emi-offers', payload);
  return data;
};

export const updateEmiOffer = async (id, payload) => {
  const { data } = await axiosClient.put(`/admin/emi-offers/${id}`, payload);
  return data;
};

export const updateEmiOfferStatus = async (id, status) => {
  const { data } = await axiosClient.patch(`/admin/emi-offers/${id}/status`, { status });
  return data;
};

export const previewCheckoutEmiOffers = async (payload) => {
  const { data } = await axiosClient.post('/checkout/emi-offers/preview', payload);
  return data;
};

// Retained for other existing order-detail flows.
export const getEligibleEmiOffers = async (orderId) => {
  const { data } = await axiosClient.get(`/customer/orders/${orderId}/emi-offers`);
  return data;
};
