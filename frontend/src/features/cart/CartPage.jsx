import { useEffect, useState } from 'react';
import { useDispatch, useSelector } from 'react-redux';
import { useNavigate, Link } from 'react-router-dom';
import { fetchCart, updateCartItemQuantity, removeCartItem, resetCartLocally } from './cartSlice';
import { orderApi, paymentApi } from '../../api/orderApi';
import { cartApi } from '../../api/cartApi';
import LoadingSpinner from '../../components/LoadingSpinner';

export default function CartPage() {
  const dispatch = useDispatch();
  const navigate = useNavigate();
  const { items, grandTotal, status, mutatingProductId } = useSelector((state) => state.cart);

  const [checkoutStatus, setCheckoutStatus] = useState('idle');
  const [checkoutError, setCheckoutError] = useState(null);

  useEffect(() => {
    dispatch(fetchCart());
  }, [dispatch]);

  const handleQuantityChange = (productId, quantity) => {
    if (quantity < 1) return;
    dispatch(updateCartItemQuantity({ productId, quantity }));
  };

  const handleRemove = (productId) => {
    dispatch(removeCartItem(productId));
  };

  const handleCheckout = async () => {
    setCheckoutStatus('placing');
    setCheckoutError(null);

    try {
      const orderItems = items.map((item) => ({
        productId: item.productId,
        quantity: item.quantity,
      }));

      const { data: orderRes } = await orderApi.place(orderItems);
      const order = orderRes.data;

      setCheckoutStatus('paying');
      await paymentApi.process(order.id, 'CARD');

      await cartApi.clear();
      dispatch(resetCartLocally());

      navigate('/orders');
    } catch (err) {
      setCheckoutStatus('error');
      setCheckoutError(err.response?.data?.message || 'Checkout failed. Please try again.');
    }
  };

  if (status === 'loading') return <LoadingSpinner />;

  if (items.length === 0) {
    return (
      <div className="max-w-3xl mx-auto px-4 py-16 text-center">
        <p className="text-gray-500 text-lg">Your cart is empty.</p>
        <Link to="/" className="text-blue-600 font-medium mt-4 inline-block">Continue shopping</Link>
      </div>
    );
  }

  return (
    <div className="max-w-4xl mx-auto px-4 sm:px-6 lg:px-8 py-8">
      <h1 className="text-2xl font-bold mb-6">Your Cart</h1>

      <div className="space-y-4">
        {items.map((item) => (
          <div key={item.productId} className="flex items-center gap-4 border border-gray-200 rounded-lg p-4">
            <div className="flex-1">
              <h3 className="font-medium text-gray-900">{item.productName}</h3>
              <p className="text-gray-500 text-sm">${item.unitPrice} each</p>
            </div>

            <input
              type="number"
              min="1"
              value={item.quantity}
              disabled={mutatingProductId === item.productId}
              onChange={(e) => handleQuantityChange(item.productId, parseInt(e.target.value, 10) || 1)}
              className="w-16 px-2 py-1 border border-gray-300 rounded-md text-center disabled:opacity-50"
            />

            <span className="w-20 text-right font-medium">${item.lineTotal}</span>

            <button
              onClick={() => handleRemove(item.productId)}
              disabled={mutatingProductId === item.productId}
              className="text-red-500 hover:text-red-700 disabled:opacity-50"
              aria-label="Remove item"
            >
              ✕
            </button>
          </div>
        ))}
      </div>

      <div className="mt-8 border-t border-gray-200 pt-6 flex justify-between items-center">
        <span className="text-xl font-bold">Total: ${grandTotal}</span>
        <button
          onClick={handleCheckout}
          disabled={checkoutStatus === 'placing' || checkoutStatus === 'paying'}
          className="px-8 py-3 bg-blue-600 text-white rounded-md hover:bg-blue-700 disabled:opacity-50 font-medium"
        >
          {checkoutStatus === 'placing' && 'Placing order...'}
          {checkoutStatus === 'paying' && 'Processing payment...'}
          {(checkoutStatus === 'idle' || checkoutStatus === 'error') && 'Checkout'}
        </button>
      </div>

      {checkoutError && (
        <div className="mt-4 text-red-600 bg-red-50 p-3 rounded-md">{checkoutError}</div>
      )}
    </div>
  );
}