import api from './axiosInstance';

export const orderApi = {
  place: (items) => api.post('/orders', { items }),
  getById: (id) => api.get(`/orders/${id}`),
  getHistory: (userId, page = 0, size = 10) =>
    api.get(`/orders/user/${userId}`, { params: { page, size } }),
  cancel: (id) => api.post(`/orders/${id}/cancel`),
};

export const paymentApi = {
  process: (orderId, paymentMethod) => api.post(`/payments/${orderId}`, { paymentMethod }),
};