import { Link } from 'react-router-dom';

export default function ProductCard({ product }) {
  const imageUrl = product.imageUrls?.[0] || 'https://placehold.co/400x400?text=No+Image';
  const outOfStock = product.stockQty === 0;

  return (
    <Link
      to={`/products/${product.id}`}
      className="group border border-gray-200 rounded-lg overflow-hidden hover:shadow-md transition-shadow bg-white"
    >
      <div className="aspect-square overflow-hidden bg-gray-100">
        <img
          src={imageUrl}
          alt={product.name}
          className="w-full h-full object-cover group-hover:scale-105 transition-transform duration-200"
        />
      </div>
      <div className="p-4">
        <p className="text-xs text-gray-500 uppercase tracking-wide">{product.categoryName}</p>
        <h3 className="font-medium text-gray-900 mt-1 line-clamp-2">{product.name}</h3>
        <div className="flex items-center justify-between mt-2">
          <span className="text-lg font-bold text-gray-900">${product.price}</span>
          {outOfStock && (
            <span className="text-xs font-medium text-red-600 bg-red-50 px-2 py-1 rounded">
              Out of stock
            </span>
          )}
        </div>
      </div>
    </Link>
  );
}