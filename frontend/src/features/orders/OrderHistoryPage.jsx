import { useEffect } from 'react';
import { useDispatch, useSelector } from 'react-redux';
import { useSearchParams } from 'react-router-dom';
import { fetchOrderHistory, cancelOrder } from './orderSlice';
import LoadingSpinner from '../../components/LoadingSpinner';

const STATUS_STYLES = {
  PLACED: 'bg-yellow-100 text-yellow-800',
  CONFIRMED: 'bg-blue-100 text-blue-800',
  SHIPPED: 'bg-purple-100 text-purple-800',
  DELIVERED: 'bg-green-100 text-green-800',
  CANCELLED: 'bg-gray-100 text-gray-600',
};

const CANCELLABLE_STATUSES = ['PLACED', 'CONFIRMED'];

export default function OrderHistoryPage() {
  const dispatch = useDispatch();
  const { user } = useSelector((state) => state.auth);
  const { items, pageInfo, status, error, cancellingOrderId } = useSelector((state) => state.orders);

  const [searchParams, setSearchParams] = useSearchParams();
  const page = parseInt(searchParams.get('page') || '0', 10);

  useEffect(() => {
    if (user?.id) {
      dispatch(fetchOrderHistory({ userId: user.id, page }));
    }
  }, [dispatch, user, page]);

  const goToPage = (newPage) => {
    setSearchParams({ page: String(newPage) });
  };

  const handleCancel = (orderId) => {
    if (window.confirm('Cancel this order?')) {
      dispatch(cancelOrder(orderId));
    }
  };

  if (status === 'loading') return <LoadingSpinner />;
  if (status === 'failed') return <div className="max-w-4xl mx-auto p-8 text-red-600">{error}</div>;

  if (items.length === 0) {
    return (
      <div className="max-w-3xl mx-auto px-4 py-16 text-center text-gray-500">
        You haven't placed any orders yet.
      </div>
    );
  }

  return (
    <div className="max-w-4xl mx-auto px-4 sm:px-6 lg:px-8 py-8">
      <h1 className="text-2xl font-bold mb-6">My Orders</h1>

      <div className="space-y-4">
        {items.map((order) => (
          <div key={order.id} className="border border-gray-200 rounded-lg p-5">
            <div className="flex flex-wrap justify-between items-start gap-2 mb-3">
              <div>
                <p className="text-sm text-gray-500">Order #{order.id}</p>
                <p className="text-sm text-gray-500">
                  {new Date(order.createdAt).toLocaleDateString(undefined, {
                    year: 'numeric', month: 'short', day: 'numeric',
                  })}
                </p>
              </div>
              <span className={`px-3 py-1 rounded-full text-xs font-medium ${STATUS_STYLES[order.status]}`}>
                {order.status}
              </span>
            </div>

            <div className="divide-y divide-gray-100">
              {order.items.map((item) => (
                <div key={item.productId} className="flex justify-between py-2 text-sm">
                  <span>{item.productName} × {item.quantity}</span>
                  <span className="text-gray-600">${item.lineTotal}</span>
                </div>
              ))}
            </div>

            <div className="flex justify-between items-center mt-3 pt-3 border-t border-gray-100">
              <span className="font-bold">Total: ${order.totalAmount}</span>
              {CANCELLABLE_STATUSES.includes(order.status) && (
                <button
                  onClick={() => handleCancel(order.id)}
                  disabled={cancellingOrderId === order.id}
                  className="text-sm text-red-600 hover:text-red-800 disabled:opacity-50 font-medium"
                >
                  {cancellingOrderId === order.id ? 'Cancelling...' : 'Cancel Order'}
                </button>
              )}
            </div>
          </div>
        ))}
      </div>

      {pageInfo.totalPages > 1 && (
        <div className="flex justify-center items-center gap-4 mt-8">
          <button onClick={() => goToPage(page - 1)} disabled={page === 0} className="px-4 py-2 border border-gray-300 rounded-md disabled:opacity-40">
            Previous
          </button>
          <span className="text-sm text-gray-600">Page {page + 1} of {pageInfo.totalPages}</span>
          <button onClick={() => goToPage(page + 1)} disabled={page + 1 >= pageInfo.totalPages} className="px-4 py-2 border border-gray-300 rounded-md disabled:opacity-40">
            Next
          </button>
        </div>
      )}
    </div>
  );
}