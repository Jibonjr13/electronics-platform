import axiosClient from './axiosClient';

export const uploadMarketplaceChatImage = async (conversationId, file) => {
  const formData = new FormData();
  formData.append('file', file);
  const { data } = await axiosClient.post(`/marketplace/conversations/${conversationId}/images`, formData, {
    headers: { 'Content-Type': 'multipart/form-data' },
  });
  return data;
};

// Chat images are private: they need the Authorization header, so they are fetched as a blob.
export const fetchMarketplaceChatImage = async (url) => {
  const { data } = await axiosClient.get(url.replace(/^\/api/, ''), { responseType: 'blob' });
  return data;
};

export const uploadMarketplaceImage = async (file) => {
  const formData = new FormData();
  formData.append('file', file);
  const { data } = await axiosClient.post('/marketplace/images', formData, {
    headers: { 'Content-Type': 'multipart/form-data' },
  });
  return data;
};

export const getMarketplaceCategories = async () => {
  const { data } = await axiosClient.get('/marketplace/categories');
  return data;
};

export const getMarketplaceFeed = async (params = {}) => {
  const { data } = await axiosClient.get('/marketplace/feed', { params });
  return data;
};

export const getMarketplaceListing = async (listingId) => {
  const { data } = await axiosClient.get(`/marketplace/listings/${listingId}`);
  return data;
};

export const createMarketplaceListing = async (payload) => {
  const { data } = await axiosClient.post('/marketplace/listings', payload);
  return data;
};

export const updateMarketplaceListing = async (listingId, payload) => {
  const { data } = await axiosClient.put(`/marketplace/listings/${listingId}`, payload);
  return data;
};

export const updateMarketplaceListingStatus = async (listingId, status) => {
  const { data } = await axiosClient.patch(`/marketplace/listings/${listingId}/status`, { status });
  return data;
};

export const deleteMarketplaceListing = async (listingId) => {
  await axiosClient.delete(`/marketplace/listings/${listingId}`);
};

export const getMyMarketplaceListings = async () => {
  const { data } = await axiosClient.get('/marketplace/my-listings');
  return data;
};

export const getSavedMarketplaceListings = async () => {
  const { data } = await axiosClient.get('/marketplace/saved');
  return data;
};

export const saveMarketplaceListing = async (listingId) => {
  await axiosClient.post(`/marketplace/saved/${listingId}`);
};

export const unsaveMarketplaceListing = async (listingId) => {
  await axiosClient.delete(`/marketplace/saved/${listingId}`);
};

export const startMarketplaceConversation = async (listingId) => {
  const { data } = await axiosClient.post('/marketplace/conversations', { listingId });
  return data;
};
export const getMarketplaceConversations = async () => {
  const { data } = await axiosClient.get('/marketplace/conversations');
  return data;
};
export const getMarketplaceMessages = async (conversationId) => {
  const { data } = await axiosClient.get(`/marketplace/conversations/${conversationId}`);
  return data;
};
export const sendMarketplaceMessage = async (conversationId, payload) => {
  const { data } = await axiosClient.post(`/marketplace/conversations/${conversationId}/messages`, payload);
  return data;
};
export const recordMarketplaceActivity = async (payload) => {
  await axiosClient.post('/marketplace/activity', payload);
};
export const renewMarketplaceListing = async (listingId) => {
  const { data } = await axiosClient.post(`/marketplace/listings/${listingId}/renew`);
  return data;
};
export const getMarketplaceListingInsights = async (listingId) => {
  const { data } = await axiosClient.get(`/marketplace/listings/${listingId}/insights`);
  return data;
};
export const placeMarketplaceOrder = async (listingId, note = '') => {
  const { data } = await axiosClient.post('/marketplace/orders', { listingId, note });
  return data;
};
export const getMarketplacePurchases = async () => {
  const { data } = await axiosClient.get('/marketplace/orders/purchases');
  return data;
};
export const getMarketplaceSellerOrders = async () => {
  const { data } = await axiosClient.get('/marketplace/orders/selling');
  return data;
};
export const updateMarketplaceOrder = async (id, status, note = '') => {
  const { data } = await axiosClient.patch(`/marketplace/orders/${id}`, { status, note });
  return data;
};
export const reportMarketplaceListing = async (listingId, reason, details = '') => {
  await axiosClient.post('/marketplace/reports', { listingId, reason, details });
};
export const reviewMarketplaceSeller = async (listingId, rating, comment = '') => {
  await axiosClient.post(`/marketplace/listings/${listingId}/reviews`, { rating, comment });
};
export const getMarketplaceSellerProfile = async (username) => {
  const { data } = await axiosClient.get(`/marketplace/sellers/${encodeURIComponent(username)}`);
  return data;
};
export const blockMarketplaceUser = async (userId) => axiosClient.post(`/marketplace/blocks/${userId}`);
export const reportMarketplaceUser = async (reportedUserId, reason, details = '') => axiosClient.post('/marketplace/reports', { reportedUserId, reason, details });
export const marketplaceHeartbeat = async () => axiosClient.post('/marketplace/presence/heartbeat');
export const setMarketplaceTyping = async (conversationId, active) => axiosClient.post(`/marketplace/conversations/${conversationId}/typing`, { active });
export const getMarketplacePresence = async (conversationId) => (await axiosClient.get(`/marketplace/conversations/${conversationId}/presence`)).data;
export const editMarketplaceMessage = async (conversationId, messageId, body) => {
  const { data } = await axiosClient.put(`/marketplace/conversations/${conversationId}/messages/${messageId}`, { body });
  return data;
};
export const deleteMarketplaceMessage = async (conversationId, messageId, everyone = false) => {
  await axiosClient.delete(`/marketplace/conversations/${conversationId}/messages/${messageId}`, { params: { everyone } });
};
export const deleteMarketplaceConversation = async (conversationId) => {
  await axiosClient.delete(`/marketplace/conversations/${conversationId}`);
};
export const getMarketplaceConversationMedia = async (conversationId) => {
  const { data } = await axiosClient.get(`/marketplace/conversations/${conversationId}/media`);
  return data;
};
export const getMarketplaceMessagePermission = async () => {
  const { data } = await axiosClient.get('/marketplace/message-permission');
  return data;
};
export const setMarketplaceMessagePermission = async (allowMessages) => {
  await axiosClient.put('/marketplace/message-permission', { allowMessages });
};

export const setMarketplaceConversationMuted = async (conversationId, muted) => {
  await axiosClient.patch(`/marketplace/conversations/${conversationId}/mute`, { muted });
};

export const getBlockedMarketplaceUsers = async () => {
  const { data } = await axiosClient.get('/marketplace/blocks');
  return data;
};

// Checks whether the current user has blocked the given user.
// Reuses GET /marketplace/blocks, which is already exposed by the backend.
export const getMarketplaceUserBlockStatus = async (userId) => {
  const blockedUsers = await getBlockedMarketplaceUsers();
  const users = Array.isArray(blockedUsers) ? blockedUsers : (blockedUsers?.users || blockedUsers?.content || []);
  return {
    blocked: users.some((user) => Number(user.id ?? user.user_id ?? user.userId) === Number(userId)),
  };
};
export const unblockMarketplaceUser = async (userId) => {
  await axiosClient.delete(`/marketplace/blocks/${userId}`);
};
