import axiosClient from './axiosClient';

export const initiatePayment = async ({
  orderId,
  idempotencyKey,
  emiOfferId = null,
  emiSelectedInstallment = null,
}) => {
  const { data } = await axiosClient.post(
    `/payments/orders/${orderId}/initiate`,
    emiOfferId && emiSelectedInstallment
      ? { emiOfferId, emiSelectedInstallment }
      : {},
    {
      headers: {
        'Idempotency-Key': idempotencyKey,
      },
    },
  );

  return data;
};
