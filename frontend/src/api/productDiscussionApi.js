
import axiosClient from './axiosClient';

export const getProductDiscussion = (productId) =>
  axiosClient.get(`/products/${productId}/discussion`);

export const createDiscussionComment = (productId, payload) =>
  axiosClient.post(`/products/${productId}/discussion`, payload);

export const updateDiscussionComment = (commentId, payload) =>
  axiosClient.patch(
    `/product-discussion-comments/${commentId}`,
    payload,
  );

export const deleteDiscussionComment = (commentId) =>
  axiosClient.delete(`/product-discussion-comments/${commentId}`);

export const likeDiscussionComment = (commentId) =>
  axiosClient.put(`/product-discussion-comments/${commentId}/like`);

export const unlikeDiscussionComment = (commentId) =>
  axiosClient.delete(`/product-discussion-comments/${commentId}/like`);
