import axiosClient from './axiosClient';

export async function getNotifications({ unread = false, page = 0, size = 20 } = {}) {
  const { data } = await axiosClient.get('/notifications', { params: { unread, page, size } });
  return data;
}

export async function getUnreadNotificationCount() {
  const { data } = await axiosClient.get('/notifications/unread-count');
  return data.count ?? 0;
}

export async function markNotificationRead(id) {
  await axiosClient.put(`/notifications/${id}/read`);
}

export async function markNotificationUnread(id) {
  await axiosClient.put(`/notifications/${id}/unread`);
}

export async function markAllNotificationsRead() {
  await axiosClient.put('/notifications/read-all');
}

export async function deleteNotification(id) {
  await axiosClient.delete(`/notifications/${id}`);
}

export async function getNotificationPreferences() {
  const { data } = await axiosClient.get('/notifications/preferences');
  return data;
}

export async function updateNotificationPreferences(payload) {
  const { data } = await axiosClient.put('/notifications/preferences', payload);
  return data;
}
