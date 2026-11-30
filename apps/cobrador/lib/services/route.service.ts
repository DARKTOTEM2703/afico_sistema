import apiService from '@/lib/services/api.service';

interface LoanDto {
  id: string;
  loanCode?: string;
  clientId: string;
  balance?: number;
  paymentAmount?: number;
  dueDate?: string;
  status: string;
}

interface ClientDto {
  id: string;
  fullName: string;
  phone?: string;
  address?: string;
  homeLatitude?: number | null;
  homeLongitude?: number | null;
}

export interface ClientStop {
  id: string;
  loanId: string;
  clientName: string;
  address: string;
  phone: string;
  amountToCollect: number;
  status: 'AL_CORRIENTE' | 'ATRASADO' | 'MUY_ATRASADO';
  daysOverdue: number;
  location: { latitude: number; longitude: number } | null;
}

export interface RouteData {
  date: string;
  totalToCollect: number;
  totalClients: number;
  overdueClients: number;
  clients: ClientStop[];
}

const VERY_LATE_DAYS = 7;
const COLLECTABLE_STATUSES = ['ACTIVE', 'OVERDUE'];

function daysSince(dateStr?: string): number {
  if (!dateStr) return 0;
  const diff = Date.now() - new Date(dateStr).getTime();
  return Math.max(0, Math.floor(diff / 86_400_000));
}

export async function fetchDailyRoute(): Promise<RouteData> {
  const [loans, clients] = await Promise.all([
    apiService.get<LoanDto[]>('/loans'),
    apiService.get<ClientDto[]>('/clients'),
  ]);
  const clientById = new Map(clients.map((c) => [String(c.id), c]));

  const stops: ClientStop[] = loans
    .filter((l) => COLLECTABLE_STATUSES.includes(l.status) && (l.balance ?? 0) > 0)
    .map((l) => {
      const client = clientById.get(String(l.clientId));
      const overdue = l.status === 'OVERDUE';
      const daysOverdue = overdue ? daysSince(l.dueDate) : 0;
      const due = l.paymentAmount ?? l.balance ?? 0;
      const hasLocation = client?.homeLatitude != null && client?.homeLongitude != null;
      return {
        id: String(l.clientId),
        loanId: String(l.id),
        clientName: client?.fullName ?? `Cliente ${l.clientId}`,
        address: client?.address ?? 'Sin dirección',
        phone: client?.phone ?? '',
        amountToCollect: Math.min(due, l.balance ?? due),
        status: !overdue ? 'AL_CORRIENTE' : daysOverdue > VERY_LATE_DAYS ? 'MUY_ATRASADO' : 'ATRASADO',
        daysOverdue,
        location: hasLocation
          ? { latitude: client!.homeLatitude as number, longitude: client!.homeLongitude as number }
          : null,
      };
    });

  return {
    date: new Date().toISOString(),
    totalToCollect: stops.reduce((sum, s) => sum + s.amountToCollect, 0),
    totalClients: stops.length,
    overdueClients: stops.filter((s) => s.status !== 'AL_CORRIENTE').length,
    clients: stops,
  };
}
