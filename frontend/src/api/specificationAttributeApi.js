
import axiosClient from './axiosClient';

export async function getSpecificationAttributes() {
  const { data } = await axiosClient.get('/specification-attributes');
  return data;
}

export async function getSpecificationAttribute(id) {
  const { data } = await axiosClient.get(
    `/specification-attributes/${id}`,
  );
  return data;
}

export async function createSpecificationAttribute(payload) {
  const { data } = await axiosClient.post(
    '/specification-attributes',
    payload,
  );
  return data;
}

export async function updateSpecificationAttribute(id, payload) {
  const { data } = await axiosClient.put(
    `/specification-attributes/${id}`,
    payload,
  );
  return data;
}

export async function deactivateSpecificationAttribute(id) {
  const { data } = await axiosClient.patch(
    `/specification-attributes/${id}/deactivate`,
  );
  return data;
}
