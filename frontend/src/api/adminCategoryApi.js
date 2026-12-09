import axiosClient from './axiosClient';

export async function getAdminCategories() {
  const { data } = await axiosClient.get('/categories');
  return Array.isArray(data) ? data : [];
}

export async function getAdminCategoryById(id) {
  const { data } = await axiosClient.get(`/categories/${id}`);
  return data;
}

export async function createCategory(payload) {
  const { data } = await axiosClient.post('/categories', payload);
  return data;
}

export async function updateCategory(id, payload) {
  const { data } = await axiosClient.put(`/categories/${id}`, payload);
  return data;
}

export async function deleteCategory(id) {
  await axiosClient.delete(`/categories/${id}`);
}
