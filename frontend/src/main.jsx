import React from 'react';
import ReactDOM from 'react-dom/client';
import 'bootstrap/dist/css/bootstrap.min.css';
import './index.css';
import './styles/design-system.css';

const root = ReactDOM.createRoot(document.getElementById('root'));

async function start() {
  try {
    const { default: App } = await import('./App');
    root.render(
      <React.StrictMode>
        <App />
      </React.StrictMode>,
    );
  } catch (error) {
    console.error(error);
    root.render(
      <React.StrictMode>
        <div role="alert" className="container py-5">
          <h1 className="h4">Configuration error</h1>
          <p>
            The application could not start because its API configuration is invalid.
            Set <code>VITE_API_BASE_URL</code> to <code>/api</code> or to an absolute
            http(s) origin whose path is <code>/api</code> (for example,{' '}
            <code>http://localhost:8080/api</code>).
          </p>
        </div>
      </React.StrictMode>,
    );
  }
}

start();
