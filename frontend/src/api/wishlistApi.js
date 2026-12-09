
import axiosClient from './axiosClient';

export const getWishlist = async () => {
  const { data } = await axiosClient.get('/wishlist');
  return data;
};

export const addToWishlist = async (productId) => {
  const { data } = await axiosClient.post(`/wishlist/${productId}`);
  return data;
};

export const removeFromWishlist = async (productId) => {
  const { data } = await axiosClient.delete(`/wishlist/${productId}`);
  return data;
};
