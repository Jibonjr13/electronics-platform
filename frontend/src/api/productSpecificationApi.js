
import axiosClient from './axiosClient';

export async function getProductSpecifications(productId) {
  const { data } = await axiosClient.get(
    `/product-specifications/product/${productId}`,
  );
  return data;
}

export async function getProductSpecification(id) {
  const { data } = await axiosClient.get(
    `/product-specifications/${id}`,
  );
  return data;
}

export async function createProductSpecification(payload) {
  const { data } = await axiosClient.post(
    '/product-specifications',
    payload,
  );
  return data;
}

export async function updateProductSpecification(id, payload) {
  const { data } = await axiosClient.put(
    `/product-specifications/${id}`,
    payload,
  );
  return data;
}

export async function deleteProductSpecification(id) {
  await axiosClient.delete(`/product-specifications/${id}`);
}
