import api from './axiosInstance';

export const productApi = {
  search: (params) => api.get('/products', { params }),
  getById: (id) => api.get(`/products/${id}`),
  create: (data) => api.post('/products', data),
  update: (id, data) => api.put(`/products/${id}`, data),
  delete: (id) => api.delete(`/products/${id}`),
};

export const categoryApi = {
  getTree: () => api.get('/categories/tree'),
  getById: (id) => api.get(`/categories/${id}`),
};