import Alert from '../components/common/Alert';
import Button from '../components/common/Button';
import useAuth from '../hooks/useAuth';

export default function HomePage() {
  const { logout, logoutError } = useAuth();

  return (
    <main className="container py-5">
      <div className="p-4 bg-white rounded-3 shadow-sm">
        <h1 className="h3 mb-2">Contact Management System</h1>
        <p className="text-muted mb-3">
          You are signed in. Contact features will be added one feature at a time.
        </p>
        {logoutError && (
          <div className="mb-3">
            <Alert variant="error" title="Sign out incomplete">
              {logoutError}
            </Alert>
          </div>
        )}
        <Button variant="outline" onClick={logout}>
          Sign out
        </Button>
      </div>
    </main>
  );
}
