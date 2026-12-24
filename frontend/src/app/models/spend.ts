export interface SpendOptions {
  clients: string[];
  from: string | null;
  to: string | null;
  channels: string[];
}

export interface SpendDetails {
  spendDate: string;
  channel: string;
  campaign: string;
  spend: number;
  impressions: number;
  cpm: number | null;
}

export interface SpendDetailsResponse {
  rows: SpendDetails[];
  page: number;
  size: number;
  totalPages: number;
  totalSize: number;
}

export interface SpendTotals {
  spend: number;
  impressions: number;
  cpm: number | null;
}

export interface SpendMonth {
  month: string;
  spend: number;
  impressions: number;
  cpm: number | null;
}

export interface SpendMonthChannel {
  month: string;
  channel: string;
  spend: number;
  impressions: number;
  cpm: number | null;
}

export interface SpendSummary {
  spendTotals: SpendTotals;
  spendMonths: SpendMonth[];
  spendMonthChannels: SpendMonthChannel[];
}
