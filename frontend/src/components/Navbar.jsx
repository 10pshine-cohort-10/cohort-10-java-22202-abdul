import { Link, NavLink } from 'react-router-dom';
import { appRoutes } from '../routes/appRoutes';

const navItems = appRoutes.filter((route) => route.navLabel);

export default function Navbar() {
  return (
    <nav className="navbar navbar-expand-lg navbar-dark bg-dark">
      <div className="container">
        <Link className="navbar-brand" to="/">
          Contact Manager
        </Link>
        <div className="navbar-nav">
          {navItems.map((route) => (
            <NavLink
              key={route.path}
              to={route.path}
              end={route.path === '/'}
              className={({ isActive }) => `nav-link${isActive ? ' active' : ''}`}
            >
              {route.navLabel}
            </NavLink>
          ))}
        </div>
      </div>
    </nav>
  );
}
