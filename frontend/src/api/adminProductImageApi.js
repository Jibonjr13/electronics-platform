
import axiosClient from './axiosClient';

export async function getAdminProductImages(productId) {
  const { data } = await axiosClient.get(
    `/products/admin/${productId}/images`,
  );

  return Array.isArray(data) ? data : [];
}

export async function createProductImage(productId, payload) {
  const { data } = await axiosClient.post(
    `/products/${productId}/images`,
    payload,
  );

  return data;
}

export async function updateProductImage(productId, imageId, payload) {
  const { data } = await axiosClient.put(
    `/products/${productId}/images/${imageId}`,
    payload,
  );

  return data;
}

export async function setPrimaryProductImage(productId, imageId) {
  const { data } = await axiosClient.post(
    `/products/${productId}/images/${imageId}/primary`,
  );

  return data;
}

export async function reorderProductImages(productId, imageIds) {
  const { data } = await axiosClient.put(
    `/products/${productId}/images/reorder`,
    imageIds,
  );

  return data;
}

export async function deleteProductImage(productId, imageId) {
  await axiosClient.delete(
    `/products/${productId}/images/${imageId}`,
  );
}
