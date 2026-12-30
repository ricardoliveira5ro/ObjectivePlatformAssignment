export function monthToDates(month: string, from?: string, to?: string) {
  const [year, monthNumber] = month.split('-').map(Number);
  const lastDayNumber = new Date(year, monthNumber, 0).getDate();

  const firstDay = `${month}-01`;
  const lastDay = `${month}-${lastDayNumber}`;

  return {
    from: from && from > firstDay ? from : firstDay,
    to: to && to < lastDay ? to : lastDay
  };
}
