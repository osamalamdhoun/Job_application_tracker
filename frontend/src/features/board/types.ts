export type Status = 'APPLIED' | 'INTERVIEW' | 'OFFER' | 'REJECTED';
export interface Application { id: string; companyId: string; company: string; title: string; status: Status; position: number; version: number; location?: string | null; jobUrl?: string | null; notes?: string | null }
export interface Company { id: string; name: string }
export interface ApplicationInput { companyId: string; title: string; status: Status; position: number }
export interface MoveInput { status: Status; position: number; version: number }
export const statuses: Status[] = ['APPLIED', 'INTERVIEW', 'OFFER', 'REJECTED'];
export const statusLabels: Record<Status,string> = { APPLIED:'Applied', INTERVIEW:'Interview', OFFER:'Offer', REJECTED:'Rejected' };
