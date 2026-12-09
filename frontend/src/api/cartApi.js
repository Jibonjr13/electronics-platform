
import axiosClient from './axiosClient';

export const getCart = async () => {
  const { data } = await axiosClient.get('/cart');
  return data;
};

export const addCartItem = async ({ productId, quantity }) => {
  const { data } = await axiosClient.post('/cart/items', {
    productId,
    quantity,
  });

  return data;
};

export const updateCartItemQuantity = async ({ productId, quantity }) => {
  const { data } = await axiosClient.patch(
    `/cart/items/${productId}`,
    { quantity },
  );

  return data;
};

export const removeCartItem = async (productId) => {
  const { data } = await axiosClient.delete(`/cart/items/${productId}`);
  return data;
};

export const clearCart = async () => {
  const { data } = await axiosClient.delete('/cart/items');
  return data;
};
