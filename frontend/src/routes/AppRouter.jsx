import { BrowserRouter, Routes, Route } from 'react-router-dom';
import { lazy, Suspense } from 'react';
import ProtectedRoute from './ProtectedRoute';
import Navbar from '../components/Navbar';
import LoadingSpinner from '../components/LoadingSpinner';

const LoginPage = lazy(() => import('../features/auth/LoginPage'));
const RegisterPage = lazy(() => import('../features/auth/RegisterPage'));
const ProductListPage = lazy(() => import('../features/products/ProductListPage'));
const ProductDetailPage = lazy(() => import('../features/products/ProductDetailPage'));
const CartPage = lazy(() => import('../features/cart/CartPage'));
const OrderHistoryPage = lazy(() => import('../features/orders/OrderHistoryPage'));

export default function AppRouter() {
  return (
    <BrowserRouter>
      <Navbar />
      <Suspense fallback={<LoadingSpinner />}>
        <Routes>
          <Route path="/" element={<ProductListPage />} />
          <Route path="/login" element={<LoginPage />} />
          <Route path="/register" element={<RegisterPage />} />
          <Route path="/products/:id" element={<ProductDetailPage />} />

          <Route element={<ProtectedRoute />}>
            <Route path="/cart" element={<CartPage />} />
            <Route path="/orders" element={<OrderHistoryPage />} />
          </Route>
        </Routes>
      </Suspense>
    </BrowserRouter>
  );
}