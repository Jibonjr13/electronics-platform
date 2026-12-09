import axiosClient from './axiosClient';
import { getApiErrorMessage } from '../utils/apiErrorMessage';

export const registerUser = async (payload) => {
  const response = await axiosClient.post('/users/register', payload);
  return response.data;
};

export const requestPasswordReset = async (email) => {
  const response = await axiosClient.post('/users/forgot-password', {
    email,
  });

  return response.data;
};

export const resetPassword = async ({ token, newPassword }) => {
  await axiosClient.post('/users/reset-password', {
    token,
    newPassword,
  });
};

export const verifyEmail = async (email, otp) => {
  const response = await axiosClient.post('/users/verify-email', {
    email,
    otp,
  });

  return response.data;
};

export const resendVerificationOtp = async (email) => {
  const response = await axiosClient.post(
    '/users/resend-verification-otp',
    { email },
  );

  return response.data;
};

export function getAuthErrorMessage(error, fallback) {
  return getApiErrorMessage(error, fallback || 'We could not sign you in. Please try again.');
}


export const getGoogleLinkStatus = async () => {
  const response = await axiosClient.get('/auth/google/status');
  return response.data;
};

export const linkGoogleAccount = async ({
  idToken,
  currentPassword,
}) => {
  await axiosClient.post('/auth/google/link', {
    idToken,
    currentPassword,
  });
};
