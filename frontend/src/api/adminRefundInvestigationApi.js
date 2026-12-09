
import axiosClient from './axiosClient';

export const getRefundInvestigations = async (params = {}) => {
  const response = await axiosClient.get(
    '/admin/refund-investigations',
    { params },
  );

  return response.data;
};

export const createRefundInvestigation = async (
  refundTranId,
  reason,
) => {
  const response = await axiosClient.post(
    `/admin/refund-investigations/${encodeURIComponent(refundTranId)}`,
    { reason },
  );

  return response.data;
};

export const updateRefundInvestigationStatus = async (
  investigationId,
  status,
) => {
  const response = await axiosClient.patch(
    `/admin/refund-investigations/${investigationId}/status`,
    { status },
  );

  return response.data;
};

export const addRefundInvestigationNote = async (
  investigationId,
  note,
) => {
  const response = await axiosClient.post(
    `/admin/refund-investigations/${investigationId}/notes`,
    { note },
  );

  return response.data;
};

export const getRefundInvestigationEvents = async (
  investigationId,
) => {
  const response = await axiosClient.get(
    `/admin/refund-investigations/${investigationId}/events`,
  );

  return response.data;
};


export const assignRefundInvestigationTechnician = async (investigationId, technicianId) => {
  const response = await axiosClient.patch(`/admin/refund-investigations/${investigationId}/assignee`, { technicianId });
  return response.data;
};
