
import axiosClient from './axiosClient';

export const getProductReviews = (productId, page = 0, size = 10) =>
  axiosClient.get(`/products/${productId}/reviews`, {
    params: { page, size },
  });

export const getProductReviewSummary = (productId) =>
  axiosClient.get(`/products/${productId}/reviews/summary`);

export const getMyReviews = (page = 0, size = 50) =>
  axiosClient.get('/users/me/reviews', {
    params: { page, size },
  });

export const submitProductReview = (productId, payload) =>
  axiosClient.post(`/products/${productId}/reviews`, payload);

export const likeProductReview = (reviewId) =>
  axiosClient.put(`/product-reviews/${reviewId}/like`);

export const unlikeProductReview = (reviewId) =>
  axiosClient.delete(`/product-reviews/${reviewId}/like`);

export const deleteProductReview = (reviewId, reason) =>
  axiosClient.delete(`/admin/product-reviews/${reviewId}`, {
    params: { reason },
  });
