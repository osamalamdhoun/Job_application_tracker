import type { Status } from '../board/types';
export type ReminderType='FOLLOW_UP'|'INTERVIEW'|'CUSTOM';
export type ReminderStatus='PENDING'|'SENT'|'DONE'|'CANCELLED';
export interface Reminder { id:string; applicationId:string; dueAt:string; message:string; type:ReminderType; status:ReminderStatus; sentAt:string|null }
export interface ReminderInput { dueAt:string; message:string; type:ReminderType; status?:'PENDING'|'DONE'|'CANCELLED' }
export interface EmailInput { subject:string; from:string; body:string }
export interface Suggestion { detectedType:string; company:string|null; title:string|null; suggestedStatus:Status|null; interviewAt:string|null; interviewLink:string|null; confidence:number; matchedApplicationId:string|null }
export interface ApplySuggestion { applicationId:string; suggestedStatus:Status; interviewAt?:string|null; interviewLink?:string|null }
