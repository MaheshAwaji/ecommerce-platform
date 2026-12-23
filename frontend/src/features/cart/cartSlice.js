import { createSlice, createAsyncThunk } from '@reduxjs/toolkit';
import { cartApi } from '../../api/cartApi';

export const fetchCart = createAsyncThunk('cart/fetch', async (_, { rejectWithValue }) => {
  try {
    const { data } = await cartApi.get();
    return data.data;
  } catch (err) {
    return rejectWithValue(err.response?.data?.message || 'Failed to load cart');
  }
});

export const updateCartItemQuantity = createAsyncThunk(
  'cart/updateQuantity',
  async ({ productId, quantity }, { rejectWithValue }) => {
    try {
      const { data } = await cartApi.updateQuantity(productId, quantity);
      return data.data;
    } catch (err) {
      return rejectWithValue(err.response?.data?.message || 'Failed to update quantity');
    }
  }
);

export const removeCartItem = createAsyncThunk(
  'cart/removeItem',
  async (productId, { rejectWithValue }) => {
    try {
      const { data } = await cartApi.removeItem(productId);
      return data.data;
    } catch (err) {
      return rejectWithValue(err.response?.data?.message || 'Failed to remove item');
    }
  }
);

const cartSlice = createSlice({
  name: 'cart',
  initialState: {
    items: [],
    grandTotal: 0,
    status: 'idle',
    error: null,
    mutatingProductId: null,
  },
  reducers: {
    resetCartLocally: (state) => {
      state.items = [];
      state.grandTotal = 0;
    },
  },
  extraReducers: (builder) => {
    builder
      .addCase(fetchCart.pending, (state) => {
        state.status = 'loading';
        state.error = null;
      })
      .addCase(fetchCart.fulfilled, (state, action) => {
        state.status = 'succeeded';
        state.items = action.payload.items;
        state.grandTotal = action.payload.grandTotal;
      })
      .addCase(fetchCart.rejected, (state, action) => {
        state.status = 'failed';
        state.error = action.payload;
      })
      .addCase(updateCartItemQuantity.pending, (state, action) => {
        state.mutatingProductId = action.meta.arg.productId;
      })
      .addCase(updateCartItemQuantity.fulfilled, (state, action) => {
        state.mutatingProductId = null;
        state.items = action.payload.items;
        state.grandTotal = action.payload.grandTotal;
      })
      .addCase(updateCartItemQuantity.rejected, (state, action) => {
        state.mutatingProductId = null;
        state.error = action.payload;
      })
      .addCase(removeCartItem.pending, (state, action) => {
        state.mutatingProductId = action.meta.arg;
      })
      .addCase(removeCartItem.fulfilled, (state, action) => {
        state.mutatingProductId = null;
        state.items = action.payload.items;
        state.grandTotal = action.payload.grandTotal;
      })
      .addCase(removeCartItem.rejected, (state, action) => {
        state.mutatingProductId = null;
        state.error = action.payload;
      });
  },
});

export const { resetCartLocally } = cartSlice.actions;
export default cartSlice.reducer;