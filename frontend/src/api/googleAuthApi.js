import axiosClient from "./axiosClient";

export const googleLogin = async (idToken) => {
  const response = await axiosClient.post("/auth/google", {
    idToken,
  });

  return response.data;
};
