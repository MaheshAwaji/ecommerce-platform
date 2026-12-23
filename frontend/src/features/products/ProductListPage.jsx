import { useEffect, useState } from 'react';
import { useDispatch, useSelector } from 'react-redux';
import { useSearchParams } from 'react-router-dom';
import { searchProducts } from './productSlice';
import ProductCard from '../../components/ProductCard';
import LoadingSpinner from '../../components/LoadingSpinner';

export default function ProductListPage() {
  const dispatch = useDispatch();
  const { items, pageInfo, listStatus, listError } = useSelector((state) => state.products);

  const [searchParams, setSearchParams] = useSearchParams();
  const keyword = searchParams.get('keyword') || '';
  const page = parseInt(searchParams.get('page') || '0', 10);

  const [keywordInput, setKeywordInput] = useState(keyword);

  useEffect(() => {
    dispatch(searchProducts({ keyword: keyword || undefined, page, size: 12, sort: 'createdAt,desc' }));
  }, [dispatch, keyword, page]);

  const handleSearch = (e) => {
    e.preventDefault();
    setSearchParams({ keyword: keywordInput, page: '0' });
  };

  const goToPage = (newPage) => {
    setSearchParams({ keyword, page: String(newPage) });
    window.scrollTo({ top: 0, behavior: 'smooth' });
  };

  return (
    <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-8">
      <form onSubmit={handleSearch} className="mb-8 flex gap-2 max-w-xl">
        <input
          type="text"
          value={keywordInput}
          onChange={(e) => setKeywordInput(e.target.value)}
          placeholder="Search products..."
          className="flex-1 px-4 py-2 border border-gray-300 rounded-md focus:outline-none focus:ring-2 focus:ring-blue-500"
        />
        <button type="submit" className="px-6 py-2 bg-blue-600 text-white rounded-md hover:bg-blue-700">
          Search
        </button>
      </form>

      {listStatus === 'loading' && <LoadingSpinner />}

      {listStatus === 'failed' && (
        <div className="text-red-600 bg-red-50 p-4 rounded-md">{listError}</div>
      )}

      {listStatus === 'succeeded' && items.length === 0 && (
        <p className="text-gray-500 text-center py-16">No products found.</p>
      )}

      {listStatus === 'succeeded' && items.length > 0 && (
        <>
          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-4 gap-6">
            {items.map((product) => (
              <ProductCard key={product.id} product={product} />
            ))}
          </div>

          <div className="flex justify-center items-center gap-4 mt-10">
            <button
              onClick={() => goToPage(page - 1)}
              disabled={page === 0}
              className="px-4 py-2 border border-gray-300 rounded-md disabled:opacity-40 disabled:cursor-not-allowed"
            >
              Previous
            </button>
            <span className="text-sm text-gray-600">
              Page {page + 1} of {pageInfo.totalPages}
            </span>
            <button
              onClick={() => goToPage(page + 1)}
              disabled={page + 1 >= pageInfo.totalPages}
              className="px-4 py-2 border border-gray-300 rounded-md disabled:opacity-40 disabled:cursor-not-allowed"
            >
              Next
            </button>
          </div>
        </>
      )}
    </div>
  );
}