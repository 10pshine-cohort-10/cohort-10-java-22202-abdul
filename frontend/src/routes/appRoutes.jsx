import HomePage from '../pages/HomePage';
import Register from '../pages/auth/Register';
import Login from '../pages/auth/Login';
import ProtectedRoute from './ProtectedRoute';
import GuestRoute from './GuestRoute';

/**
 * Single extension point for the app's pages.
 * Add a new feature by appending an entry here; App and Navbar read from this list,
 * so approved files never need to change.
 * navLabel is optional - entries without it are not shown in the Navbar.
 */
export const appRoutes = [
  {
    path: '/',
    element: (
      <ProtectedRoute>
        <HomePage />
      </ProtectedRoute>
    ),
    navLabel: 'Home',
  },
  {
    path: '/register',
    element: (
      <GuestRoute>
        <Register />
      </GuestRoute>
    ),
    navLabel: 'Register',
  },
  {
    path: '/login',
    element: (
      <GuestRoute>
        <Login />
      </GuestRoute>
    ),
    navLabel: 'Login',
  },
];
