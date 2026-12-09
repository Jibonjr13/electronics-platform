
import axiosClient from './axiosClient';

export async function getSpecificationOptions(attributeId) {
  const { data } = await axiosClient.get(
    `/specification-options/attribute/${attributeId}`,
  );
  return data;
}

export async function createSpecificationOption(payload) {
  const { data } = await axiosClient.post(
    '/specification-options',
    payload,
  );
  return data;
}

export async function updateSpecificationOption(id, payload) {
  const { data } = await axiosClient.put(
    `/specification-options/${id}`,
    payload,
  );
  return data;
}
