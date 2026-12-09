import axiosClient from './axiosClient';

export const getMyVouchers = async (status) => {
  const { data } = await axiosClient.get('/customer/vouchers', {
    params: status ? { status } : {},
  });
  return data;
};

export const collectVoucher = async (code) => {
  const { data } = await axiosClient.post('/customer/vouchers/collect', { code });
  return data;
};
