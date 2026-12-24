export interface SpendImport {
  spendImportId: number;
  fileName: string;
  status: 'RUNNING' | 'DONE' | 'FAILED';
  progress: number;
  rowsRead: number | null;
  rowsValid: number | null;
  rowsInvalid: number | null;
  error: string | null;
  startedAt: string;
  finishedAt: string | null;
}
