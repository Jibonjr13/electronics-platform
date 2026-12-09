
import axiosClient from './axiosClient';

export async function getCategorySpecifications(categoryId) {
  const { data } = await axiosClient.get(
    `/category-specifications/category/${categoryId}`,
  );
  return data;
}

export async function getCategorySpecification(id) {
  const { data } = await axiosClient.get(
    `/category-specifications/${id}`,
  );
  return data;
}

export async function createCategorySpecification(payload) {
  const { data } = await axiosClient.post(
    '/category-specifications',
    payload,
  );
  return data;
}

export async function updateCategorySpecification(id, payload) {
  const { data } = await axiosClient.put(
    `/category-specifications/${id}`,
    payload,
  );
  return data;
}

export async function deleteCategorySpecification(id) {
  await axiosClient.delete(`/category-specifications/${id}`);
}
