
import axiosClient from './axiosClient';

export const getAddresses = async () => {
  const { data } = await axiosClient.get('/addresses');
  return data;
};

export const createAddress = async (address) => {
  const { data } = await axiosClient.post('/addresses', address);
  return data;
};

export const updateAddress = async ({ id, address }) => {
  const { data } = await axiosClient.put(`/addresses/${id}`, address);
  return data;
};

export const setDefaultAddress = async (id) => {
  const { data } = await axiosClient.patch(`/addresses/${id}/default`);
  return data;
};

export const deleteAddress = async (id) => {
  await axiosClient.delete(`/addresses/${id}`);
};
