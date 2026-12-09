
import axiosClient from './axiosClient';

export const getAdminUsers = async ({
  keyword,
  status,
  role,
  page = 0,
  size = 20,
} = {}) => {
  const { data } = await axiosClient.get('/admin/users', {
    params: {
      keyword: keyword?.trim() || undefined,
      status: status || undefined,
      role: role || undefined,
      page,
      size,
    },
  });

  return data;
};

export const getAdminUserDetails = async (userId) => {
  const { data } = await axiosClient.get(`/admin/users/${userId}`);
  return data;
};

export const grantAdminUserRole = async (userId, payload) => {
  await axiosClient.post(`/admin/users/${userId}/roles`, payload);
};

export const revokeAdminUserRole = async (userId, roleName, reason) => {
  await axiosClient.delete(
    `/admin/users/${userId}/roles/${encodeURIComponent(roleName)}`,
    {
      params: { reason },
    },
  );
};

export const updateAdminUserStatus = async (userId, payload) => {
  await axiosClient.patch(`/admin/users/${userId}/status`, payload);
};

export const getAdminUserAuditLogs = async (
  userId,
  page = 0,
  size = 20,
) => {
  const { data } = await axiosClient.get(
    `/admin/users/${userId}/audit-logs`,
    {
      params: { page, size },
    },
  );

  return data;
};

export const getAdminAuditLogs = async (page = 0, size = 20) => {
  const { data } = await axiosClient.get('/admin/user-audit-logs', {
    params: { page, size },
  });

  return data;
};
