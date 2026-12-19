import { Suspense, lazy } from 'react';
import { BrowserRouter, Outlet, Route, Routes } from 'react-router-dom';
import { AuthProvider } from './context/AuthContext';
import Navbar from './components/Navbar';
import Footer from './components/Footer';
import ScrollManager from './components/ScrollManager';
import ProtectedRoute from './components/ProtectedRoute';
import HomePage from './pages/HomePage';

const MovieDetailPage = lazy(() => import('./pages/MovieDetailPage'));
const BookingPage = lazy(() => import('./pages/BookingPage'));
const CheckoutPage = lazy(() => import('./pages/CheckoutPage'));
const LoginPage = lazy(() => import('./pages/LoginPage'));
const RegisterPage = lazy(() => import('./pages/RegisterPage'));
const ForgotPasswordPage = lazy(() => import('./pages/ForgotPasswordPage'));
const ResetPasswordPage = lazy(() => import('./pages/ResetPasswordPage'));
const ProfilePage = lazy(() => import('./pages/ProfilePage'));
const CinemasPage = lazy(() => import('./pages/CinemasPage'));
const CinemaDetailPage = lazy(() => import('./pages/CinemaDetailPage'));
const MyTicketsPage = lazy(() => import('./pages/MyTicketsPage'));
const VnpayReturnPage = lazy(() => import('./pages/VnpayReturnPage'));
const VnpayMockPage = lazy(() => import('./pages/VnpayMockPage'));
const NotFoundPage = lazy(() => import('./pages/NotFoundPage'));
const AdminApp = lazy(() => import('./admin/AdminApp'));

function PageFallback() {
  return <div className="page-loading"><span className="page-spinner" /></div>;
}

function PublicLayout() {
  return (
    <>
      <Navbar />
      <main className="container">
        <Suspense fallback={<PageFallback />}>
          <Outlet />
        </Suspense>
      </main>
      <Footer />
    </>
  );
}

export default function App() {
  return (
    <AuthProvider>
      <BrowserRouter>
        <ScrollManager />
        <Routes>
          <Route path="/admin/*" element={<ProtectedRoute adminOnly><Suspense fallback={<PageFallback />}><AdminApp /></Suspense></ProtectedRoute>} />
          <Route element={<PublicLayout />}>
            <Route path="/" element={<HomePage />} />
            <Route path="/movies/:id" element={<MovieDetailPage />} />
            <Route path="/cinemas" element={<CinemasPage />} />
            <Route path="/cinemas/:id" element={<CinemaDetailPage />} />
            <Route path="/booking/:showtimeId" element={<ProtectedRoute><BookingPage /></ProtectedRoute>} />
            <Route path="/checkout/:bookingId" element={<ProtectedRoute><CheckoutPage /></ProtectedRoute>} />
            <Route path="/login" element={<LoginPage />} />
            <Route path="/register" element={<RegisterPage />} />
            <Route path="/forgot-password" element={<ForgotPasswordPage />} />
            <Route path="/reset-password" element={<ResetPasswordPage />} />
            <Route path="/profile" element={<ProtectedRoute><ProfilePage /></ProtectedRoute>} />
            <Route path="/tickets" element={<ProtectedRoute><MyTicketsPage /></ProtectedRoute>} />
            <Route path="/payment/vnpay-return" element={<ProtectedRoute><VnpayReturnPage /></ProtectedRoute>} />
            <Route path="/payment/sepay-return" element={<ProtectedRoute><VnpayReturnPage provider="sepay" /></ProtectedRoute>} />
            <Route path="/payment/vnpay-mock" element={<VnpayMockPage />} />
            <Route path="*" element={<NotFoundPage />} />
          </Route>
        </Routes>
      </BrowserRouter>
    </AuthProvider>
  );
}
