import axiosClient from './axiosClient';

export const createCheckout = async ({
  addressId,
  paymentMethod,
  shippingMethodId,
  couponCode,
  voucherId,
  emiOfferId,
  emiSelectedInstallment,
  idempotencyKey,
}) => {
  const { data } = await axiosClient.post(
    '/checkout',
    {
      addressId,
      paymentMethod,
      shippingMethodId: shippingMethodId || null,
      couponCode: couponCode || null,
      voucherId: voucherId || null,
      emiOfferId: emiOfferId || null,
      emiSelectedInstallment: emiSelectedInstallment || null,
    },
    {
      headers: {
        'Idempotency-Key': idempotencyKey,
      },
    },
  );

  return data;
};
