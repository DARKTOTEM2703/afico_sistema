/**
 * useLoans Hook
 * Manages loan data fetching and operations
 * Best Practice: Data fetching with React Query pattern
 */

'use client';

import { useState, useEffect, useCallback } from 'react';
import { loanService } from '@/lib/services/loan.service';
import type { LoanResponse, AmortizationScheduleResponse } from '@/lib/types/api.types';

interface UseLoansOptions {
  clientId?: string;
  autoFetch?: boolean;
}

export function useLoans(options: UseLoansOptions = {}) {
  const [loans, setLoans] = useState<LoanResponse[]>([]);
  const [isLoading, setIsLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const fetchLoans = useCallback(async () => {
    setIsLoading(true);
    setError(null);

    try {
      if (options.clientId) {
        const data = await loanService.getClientLoans(options.clientId);
        setLoans(data);
      } else {
        const data = await loanService.getAllLoans();
        setLoans(data);
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to fetch loans');
    } finally {
      setIsLoading(false);
    }
  }, [options.clientId]);

  useEffect(() => {
    if (options.autoFetch !== false) {
      fetchLoans();
    }
  }, [fetchLoans, options.autoFetch]);

  return {
    loans,
    isLoading,
    error,
    refetch: fetchLoans,
  };
}

export function useLoan(loanId: string | null) {
  const [loan, setLoan] = useState<LoanResponse | null>(null);
  const [schedule, setSchedule] = useState<AmortizationScheduleResponse | null>(null);
  const [isLoading, setIsLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const fetchLoan = useCallback(async () => {
    if (!loanId) return;

    setIsLoading(true);
    setError(null);

    try {
      const [loanData, scheduleData] = await Promise.all([
        loanService.getLoanById(loanId),
        loanService.getAmortizationSchedule(loanId),
      ]);

      setLoan(loanData);
      setSchedule(scheduleData);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to fetch loan');
    } finally {
      setIsLoading(false);
    }
  }, [loanId]);

  useEffect(() => {
    fetchLoan();
  }, [fetchLoan]);

  return {
    loan,
    schedule,
    isLoading,
    error,
    refetch: fetchLoan,
  };
}

export default useLoans;
