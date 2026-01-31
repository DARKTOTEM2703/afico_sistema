/**
 * MagicLinkLogin Component Tests
 * SRS v2.2: RF-07 (Magic Link authentication UI)
 */

import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MagicLinkLogin } from '@/components/auth/MagicLinkLogin';
import { AuthContext } from '@/lib/contexts/AuthContext';
import type { AuthState } from '@/lib/types/auth.types';

// Mock auth context
const mockSendMagicLink = jest.fn();

const mockAuthContext = {
  state: {
    user: null,
    token: null,
    isAuthenticated: false,
    isLoading: false,
    error: null,
  } as AuthState,
  sendMagicLink: mockSendMagicLink,
  verifyMagicLink: jest.fn(),
  logout: jest.fn(),
  refreshAuth: jest.fn(),
};

const renderWithAuth = (component: React.ReactElement) => {
  return render(
    <AuthContext.Provider value={mockAuthContext}>
      {component}
    </AuthContext.Provider>
  );
};

describe('MagicLinkLogin', () => {
  beforeEach(() => {
    jest.clearAllMocks();
  });

  it('should render login form', () => {
    renderWithAuth(<MagicLinkLogin />);

    expect(screen.getByText('Iniciar Sesión')).toBeInTheDocument();
    expect(screen.getByLabelText(/correo electrónico/i)).toBeInTheDocument();
    expect(screen.getByLabelText(/tipo de usuario/i)).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /enviar enlace mágico/i })).toBeInTheDocument();
  });

  it('should handle form submission', async () => {
    const user = userEvent.setup();
    mockSendMagicLink.mockResolvedValue({});

    renderWithAuth(<MagicLinkLogin />);

    const emailInput = screen.getByLabelText(/correo electrónico/i);
    const submitButton = screen.getByRole('button', { name: /enviar enlace mágico/i });

    await user.type(emailInput, 'test@example.com');
    await user.click(submitButton);

    await waitFor(() => {
      expect(mockSendMagicLink).toHaveBeenCalledWith('test@example.com', 'CLIENT');
    });
  });

  it('should show success message after sending link', async () => {
    const user = userEvent.setup();
    mockSendMagicLink.mockResolvedValue({});

    renderWithAuth(<MagicLinkLogin />);

    const emailInput = screen.getByLabelText(/correo electrónico/i);
    const submitButton = screen.getByRole('button', { name: /enviar enlace mágico/i });

    await user.type(emailInput, 'test@example.com');
    await user.click(submitButton);

    await waitFor(() => {
      expect(screen.getByText(/revisa tu correo/i)).toBeInTheDocument();
    });
  });

  it('should disable submit button when email is empty', () => {
    renderWithAuth(<MagicLinkLogin />);

    const submitButton = screen.getByRole('button', { name: /enviar enlace mágico/i });

    expect(submitButton).toBeDisabled();
  });

  it('should enable submit button when email is filled', async () => {
    const user = userEvent.setup();
    renderWithAuth(<MagicLinkLogin />);

    const emailInput = screen.getByLabelText(/correo electrónico/i);
    const submitButton = screen.getByRole('button', { name: /enviar enlace mágico/i });

    await user.type(emailInput, 'test@example.com');

    expect(submitButton).not.toBeDisabled();
  });

  it('should show error message on failure', async () => {
    const user = userEvent.setup();
    mockSendMagicLink.mockRejectedValue(new Error('Failed to send email'));

    const errorContext = {
      ...mockAuthContext,
      state: {
        ...mockAuthContext.state,
        error: 'Failed to send email',
      },
    };

    render(
      <AuthContext.Provider value={errorContext}>
        <MagicLinkLogin />
      </AuthContext.Provider>
    );

    const emailInput = screen.getByLabelText(/correo electrónico/i);
    const submitButton = screen.getByRole('button', { name: /enviar enlace mágico/i });

    await user.type(emailInput, 'test@example.com');
    await user.click(submitButton);

    await waitFor(() => {
      expect(screen.getByText(/failed to send email/i)).toBeInTheDocument();
    });
  });

  it('should change user type selection', async () => {
    const user = userEvent.setup();
    renderWithAuth(<MagicLinkLogin />);

    const select = screen.getByLabelText(/tipo de usuario/i);

    await user.selectOptions(select, 'COLLECTOR');

    expect((screen.getByRole('option', { name: /cobrador/i }) as HTMLOptionElement).selected).toBe(true);
  });
});
