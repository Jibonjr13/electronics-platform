import axiosClient from './axiosClient';

export const getPublicUserProfileByUsername = (username) =>
  axiosClient.get(`/users/public/username/${encodeURIComponent(username)}`);
