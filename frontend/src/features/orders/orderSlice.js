import { createSlice, createAsyncThunk } from '@reduxjs/toolkit';
import { orderApi } from '../../api/orderApi';

export const fetchOrderHistory = createAsyncThunk(
  'orders/fetchHistory',
  async ({ userId, page = 0 }, { rejectWithValue }) => {
    try {
      const { data } = await orderApi.getHistory(userId, page, 10);
      return data.data;
    } catch (err) {
      return rejectWithValue(err.response?.data?.message || 'Failed to load orders');
    }
  }
);

export const cancelOrder = createAsyncThunk(
  'orders/cancel',
  async (orderId, { rejectWithValue }) => {
    try {
      const { data } = await orderApi.cancel(orderId);
      return data.data;
    } catch (err) {
      return rejectWithValue(err.response?.data?.message || 'Failed to cancel order');
    }
  }
);

const orderSlice = createSlice({
  name: 'orders',
  initialState: {
    items: [],
    pageInfo: { pageNumber: 0, totalPages: 0, totalElements: 0 },
    status: 'idle',
    error: null,
    cancellingOrderId: null,
  },
  reducers: {},
  extraReducers: (builder) => {
    builder
      .addCase(fetchOrderHistory.pending, (state) => {
        state.status = 'loading';
        state.error = null;
      })
      .addCase(fetchOrderHistory.fulfilled, (state, action) => {
        state.status = 'succeeded';
        state.items = action.payload.content;
        state.pageInfo = {
          pageNumber: action.payload.pageNumber,
          totalPages: action.payload.totalPages,
          totalElements: action.payload.totalElements,
        };
      })
      .addCase(fetchOrderHistory.rejected, (state, action) => {
        state.status = 'failed';
        state.error = action.payload;
      })
      .addCase(cancelOrder.pending, (state, action) => {
        state.cancellingOrderId = action.meta.arg;
      })
      .addCase(cancelOrder.fulfilled, (state, action) => {
        state.cancellingOrderId = null;
        const index = state.items.findIndex((o) => o.id === action.payload.id);
        if (index !== -1) state.items[index] = action.payload;
      })
      .addCase(cancelOrder.rejected, (state, action) => {
        state.cancellingOrderId = null;
        state.error = action.payload;
      });
  },
});

export default orderSlice.reducer;