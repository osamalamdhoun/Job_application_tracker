import type { ButtonHTMLAttributes, InputHTMLAttributes, SelectHTMLAttributes, ReactNode } from 'react';
import { useEffect } from 'react';

/** Standard button. variant changes its visual emphasis; all native button props are supported. */
export function Button({ variant = 'primary', className = '', ...props }: ButtonHTMLAttributes<HTMLButtonElement> & { variant?: 'primary' | 'secondary' | 'ghost' | 'danger' }) { return <button className={`button button--${variant} ${className}`} {...props} />; }
/** Text input with native input attributes. */
export function Input(props: InputHTMLAttributes<HTMLInputElement>) { return <input className="input" {...props} />; }
/** Select with native select attributes and option children. */
export function Select(props: SelectHTMLAttributes<HTMLSelectElement>) { return <select className="input select" {...props} />; }
/** Associates a label and optional help/error text with a form control by id. */
export function FormField({ label, htmlFor, hint, error, children }: { label: string; htmlFor: string; hint?: string; error?: string; children: ReactNode }) { return <div className="field"><label htmlFor={htmlFor}>{label}</label>{children}{error ? <span className="field-error" role="alert">{error}</span> : hint && <span className="field-hint">{hint}</span>}</div>; }
/** Surface for grouped content. */
export function Card({ children, className = '' }: { children: ReactNode; className?: string }) { return <div className={`card ${className}`}>{children}</div>; }
/** Compact status label. */
export function Badge({ children, tone = 'neutral' }: { children: ReactNode; tone?: 'neutral' | 'success' | 'info' }) { return <span className={`badge badge--${tone}`}>{children}</span>; }
/** Accessible loading indicator with optional label. */
export function Spinner({ label = 'Loading' }: { label?: string }) { return <span className="spinner-wrap" role="status"><span className="spinner" aria-hidden="true" />{label}</span>; }
/** Empty state with a title, supporting text and optional action. */
export function EmptyState({ title, description, action }: { title: string; description: string; action?: ReactNode }) { return <div className="empty-state"><div className="empty-icon" aria-hidden="true">&#10035;</div><h2>{title}</h2><p>{description}</p>{action}</div>; }
/** Status message, optionally dismissible. */
export function Toast({ message, onClose }: { message: string; onClose?: () => void }) { return <div className="toast" role="status">{message}{onClose && <button aria-label="Dismiss notification" onClick={onClose}>×</button>}</div>; }
/** Dialog overlay. The caller controls open and handles onClose. */
export function Modal({ open, title, onClose, children }: { open: boolean; title: string; onClose: () => void; children: ReactNode }) {
  useEffect(() => { if (!open) return; const key = (e: KeyboardEvent) => { if (e.key === 'Escape') onClose(); }; window.addEventListener('keydown', key); return () => window.removeEventListener('keydown', key); }, [open, onClose]);
  if (!open) return null;
  return <div className="modal-overlay" onMouseDown={e => { if (e.target === e.currentTarget) onClose(); }}><section className="modal" role="dialog" aria-modal="true" aria-labelledby="modal-title"><div className="modal-header"><h2 id="modal-title">{title}</h2><button onClick={onClose} aria-label="Close">×</button></div>{children}</section></div>;
}
/** Confirmation dialog. onConfirm performs the action; onClose cancels it. */
export function ConfirmDialog({ open, title, description, onClose, onConfirm }: { open: boolean; title: string; description: string; onClose: () => void; onConfirm: () => void }) { return <Modal open={open} title={title} onClose={onClose}><p>{description}</p><div className="dialog-actions"><Button variant="secondary" onClick={onClose}>Cancel</Button><Button variant="danger" onClick={onConfirm}>Confirm</Button></div></Modal>; }
