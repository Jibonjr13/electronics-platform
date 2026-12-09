import axiosClient from './axiosClient';

export const getAssignedRefundInvestigations = async (params = {}) => {
  const { data } = await axiosClient.get('/technician/refund-investigations', { params });
  return data;
};
export const getAssignedRefundInvestigationEvents = async (id) => {
  const { data } = await axiosClient.get(`/technician/refund-investigations/${id}/events`);
  return data;
};
export const startAssignedRefundInvestigation = async (id) => {
  const { data } = await axiosClient.patch(`/technician/refund-investigations/${id}/status`, { status: 'UNDER_REVIEW' });
  return data;
};
export const addAssignedRefundInvestigationNote = async (id, note) => {
  await axiosClient.post(`/technician/refund-investigations/${id}/notes`, { note });
};
