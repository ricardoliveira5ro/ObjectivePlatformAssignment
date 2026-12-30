import { monthToDates } from './month-to-dates';

describe('monthToDates', () => {
  it('should return the first and last day of the month', () => {
    expect(monthToDates('2023-04')).toEqual({ from: '2023-04-01', to: '2023-04-30' });
    expect(monthToDates('2023-12')).toEqual({ from: '2023-12-01', to: '2023-12-31' });
  });

  it('should know the leap years', () => {
    expect(monthToDates('2023-02').to).toBe('2023-02-28');
    expect(monthToDates('2024-02').to).toBe('2024-02-29');
  });

  it('should not go outside the filter dates', () => {
    expect(monthToDates('2023-03', '2023-03-10', '2023-05-05')).toEqual({ from: '2023-03-10', to: '2023-03-31' });
    expect(monthToDates('2023-05', '2023-03-10', '2023-05-05')).toEqual({ from: '2023-05-01', to: '2023-05-05' });
  });
});
