import { useEffect, useState } from 'react';
import { useParams, useNavigate } from 'react-router-dom';
import { useDispatch, useSelector } from 'react-redux';
import { fetchProductById, clearCurrentProduct } from './productSlice';
import { cartApi } from '../../api/cartApi';
import LoadingSpinner from '../../components/LoadingSpinner';

export default function ProductDetailPage() {
  const { id } = useParams();
  const dispatch = useDispatch();
  const navigate = useNavigate();
  const { currentProduct, detailStatus, detailError } = useSelector((state) => state.products);
  const { isAuthenticated } = useSelector((state) => state.auth);

  const [quantity, setQuantity] = useState(1);
  const [addStatus, setAddStatus] = useState('idle');
  const [addError, setAddError] = useState(null);

  useEffect(() => {
    dispatch(fetchProductById(id));
    return () => dispatch(clearCurrentProduct());
  }, [dispatch, id]);

  const handleAddToCart = async () => {
    if (!isAuthenticated) {
      navigate('/login');
      return;
    }
    setAddStatus('loading');
    setAddError(null);
    try {
      await cartApi.addItem(currentProduct.id, quantity);
      setAddStatus('success');
      setTimeout(() => setAddStatus('idle'), 2000);
    } catch (err) {
      setAddStatus('error');
      setAddError(err.response?.data?.message || 'Failed to add to cart');
    }
  };

  if (detailStatus === 'loading') return <LoadingSpinner />;
  if (detailStatus === 'failed') {
    return <div className="max-w-3xl mx-auto p-8 text-red-600">{detailError}</div>;
  }
  if (!currentProduct) return null;

  const outOfStock = currentProduct.stockQty === 0;
  const images = currentProduct.imageUrls?.length
    ? currentProduct.imageUrls
    : ['https://placehold.co/600x600?text=No+Image'];

  return (
    <div className="max-w-6xl mx-auto px-4 sm:px-6 lg:px-8 py-8">
      <div className="grid grid-cols-1 md:grid-cols-2 gap-10">
        <div className="aspect-square bg-gray-100 rounded-lg overflow-hidden">
          <img src={images[0]} alt={currentProduct.name} className="w-full h-full object-cover" />
        </div>

        <div>
          <p className="text-sm text-gray-500 uppercase tracking-wide">{currentProduct.categoryName}</p>
          <h1 className="text-3xl font-bold text-gray-900 mt-1">{currentProduct.name}</h1>
          <p className="text-2xl font-bold text-blue-600 mt-4">${currentProduct.price}</p>
          <p className="text-gray-600 mt-4 whitespace-pre-line">{currentProduct.description}</p>

          <div className="mt-4">
            {outOfStock ? (
              <span className="text-red-600 font-medium">Out of stock</span>
            ) : (
              <span className="text-green-600 font-medium">{currentProduct.stockQty} in stock</span>
            )}
          </div>

          {!outOfStock && (
            <div className="flex items-center gap-3 mt-6">
              <label className="text-sm font-medium text-gray-700">Quantity</label>
              <input
                type="number"
                min="1"
                max={currentProduct.stockQty}
                value={quantity}
                onChange={(e) => setQuantity(Math.max(1, parseInt(e.target.value, 10) || 1))}
                className="w-20 px-3 py-2 border border-gray-300 rounded-md"
              />
            </div>
          )}

          <button
            onClick={handleAddToCart}
            disabled={outOfStock || addStatus === 'loading'}
            className="mt-6 w-full md:w-auto px-8 py-3 bg-blue-600 text-white rounded-md hover:bg-blue-700 disabled:opacity-50 font-medium"
          >
            {addStatus === 'loading' && 'Adding...'}
            {addStatus === 'success' && 'Added to Cart ✓'}
            {addStatus === 'idle' && (outOfStock ? 'Out of Stock' : 'Add to Cart')}
            {addStatus === 'error' && 'Try Again'}
          </button>

          {addError && <p className="text-red-600 text-sm mt-2">{addError}</p>}
        </div>
      </div>
    </div>
  );
}