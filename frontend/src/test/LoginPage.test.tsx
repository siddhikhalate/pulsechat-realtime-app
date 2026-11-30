import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { AuthProvider } from '../context/AuthContext';
import { LoginPage } from '../pages/LoginPage';
import { authApi } from '../services/api';

vi.mock('../services/api', async () => {
  const actual = await vi.importActual<typeof import('../services/api')>('../services/api');
  return {
    ...actual,
    authApi: {
      login: vi.fn(),
      register: vi.fn(),
      me: vi.fn(),
      logout: vi.fn(),
    },
  };
});

describe('LoginPage', () => {
  beforeEach(() => {
    localStorage.clear();
    vi.clearAllMocks();
  });

  it('logs in via demo button and redirects to chat', async () => {
    vi.mocked(authApi.login).mockResolvedValue({
      accessToken: 'jwt-123',
      tokenType: 'Bearer',
      expiresInMs: 3600000,
      user: { id: 1, username: 'alex', email: 'alex@chatapp.dev', displayName: 'Alex Morgan', online: true },
    });

    const user = userEvent.setup();
    render(
      <AuthProvider>
        <MemoryRouter initialEntries={['/login']}>
          <Routes>
            <Route path="/login" element={<LoginPage />} />
            <Route path="/" element={<div>Chat Workspace</div>} />
          </Routes>
        </MemoryRouter>
      </AuthProvider>
    );

    await user.click(screen.getByRole('button', { name: /Demo: Alex/i }));

    await waitFor(() => {
      expect(authApi.login).toHaveBeenCalledWith('alex', 'Demo@1234');
      expect(screen.getByText('Chat Workspace')).toBeInTheDocument();
    });
  });

  it('displays error banner when login fails', async () => {
    vi.mocked(authApi.login).mockRejectedValue(new Error('Invalid username or password'));

    const user = userEvent.setup();
    render(
      <AuthProvider>
        <MemoryRouter initialEntries={['/login']}>
          <Routes>
            <Route path="/login" element={<LoginPage />} />
          </Routes>
        </MemoryRouter>
      </AuthProvider>
    );

    await user.type(screen.getByLabelText(/Username or Email/i), 'alex');
    await user.type(screen.getByLabelText(/Password/i), 'wrong');
    await user.click(screen.getByRole('button', { name: /Sign In/i }));

    expect(await screen.findByRole('alert')).toHaveTextContent('Invalid username or password');
  });
});
