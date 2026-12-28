/** Vista previa del préstamo. Interés fijo sobre el capital, igual que LoanMath en el servidor, que es quien decide. */
export function loanQuote(principal: number, rate: number, installments: number) {
  if (!(principal > 0) || !(rate >= 0) || !(installments >= 1)) return null;
  const cents = (value: number) => Math.round((value + Number.EPSILON) * 100) / 100;
  const interest = cents((principal * rate) / 100);
  const total = cents(principal + interest);
  return { interest, total, installment: cents(total / Math.floor(installments)) };
}
