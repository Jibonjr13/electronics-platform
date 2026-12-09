import axiosClient from './axiosClient';

export async function getAdminBrands() {
  const { data } = await axiosClient.get('/brands');
  return Array.isArray(data) ? data : [];
}

export async function getAdminBrandById(id) {
  const { data } = await axiosClient.get(`/brands/${id}`);
  return data;
}

export async function createBrand(payload) {
  const { data } = await axiosClient.post('/brands', payload);
  return data;
}

export async function updateBrand(id, payload) {
  const { data } = await axiosClient.put(`/brands/${id}`, payload);
  return data;
}

export async function deleteBrand(id) {
  await axiosClient.delete(`/brands/${id}`);
}
