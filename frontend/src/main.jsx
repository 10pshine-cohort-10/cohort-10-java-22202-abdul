import React from 'react';
import ReactDOM from 'react-dom/client';
import 'bootstrap/dist/css/bootstrap.min.css';
import './index.css';
import './styles/design-system.css';

const root = ReactDOM.createRoot(document.getElementById('root'));

const isConfigValidationError = (error) =>
  error instanceof Error && error.message.startsWith('VITE_API_BASE_URL');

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
    const content = isConfigValidationError(error) ? (
      <>
        <h1 className="h4">Configuration error</h1>
        <p>
          The application could not start because its API configuration is invalid.
          Set <code>VITE_API_BASE_URL</code> to <code>/api</code> or to an absolute
          http(s) origin whose path is <code>/api</code> (for example,{' '}
          <code>http://localhost:8080/api</code>).
        </p>
      </>
    ) : (
      <>
        <h1 className="h4">Application failed to start</h1>
        <p>An unexpected error occurred while loading the application. Reload the page to try again.</p>
      </>
    );
    root.render(
      <React.StrictMode>
        <div role="alert" className="container py-5">
          {content}
        </div>
      </React.StrictMode>,
    );
  }
}

start();
