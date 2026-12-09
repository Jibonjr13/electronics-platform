
import axiosClient from './axiosClient';

export const createOrderRefund = async (
  orderId,
  refundData,
  idempotencyKey,
) => {
  const response = await axiosClient.post(
    `/admin/orders/${orderId}/refunds`,
    refundData,
    {
      headers: {
        'Idempotency-Key': idempotencyKey,
      },
    },
  );

  return response.data;
};

export const reconcileRefund = async (refundTranId) => {
  const response = await axiosClient.post(
    `/admin/refunds/${encodeURIComponent(refundTranId)}/reconcile`,
  );

  return response.data;
};
