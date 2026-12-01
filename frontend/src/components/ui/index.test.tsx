import { describe, expect, it, vi } from 'vitest';
import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { Badge, Button, ConfirmDialog, EmptyState, FormField, Input, Modal, Select, Spinner, Toast } from './index';
describe('UI components', () => {
  it('associates a label and calls the button handler', async () => {
    const click = vi.fn(); render(<><FormField htmlFor="name" label="Name" hint="Enter a name"><Input id="name" /></FormField><Button onClick={click}>Save</Button></>);
    await userEvent.type(screen.getByLabelText('Name'), 'Ada'); await userEvent.click(screen.getByRole('button', { name: 'Save' }));
    expect(screen.getByLabelText('Name')).toHaveValue('Ada'); expect(screen.getByText('Enter a name')).toBeInTheDocument(); expect(click).toHaveBeenCalledOnce();
  });
  it('closes a modal on Escape', async () => {
    const close = vi.fn(); render(<Modal open title="Details" onClose={close}><p>Content</p></Modal>);
    expect(screen.getByRole('dialog', { name: 'Details' })).toBeInTheDocument(); await userEvent.keyboard('{Escape}'); expect(close).toHaveBeenCalledOnce();
  });
  it('renders statuses and allows a select value to change', async () => {
    render(<><Badge tone="success">Ready</Badge><Spinner label="Loading profile" /><FormField htmlFor="status" label="Status"><Select id="status"><option value="applied">Applied</option><option value="interview">Interview</option></Select></FormField></>);
    expect(screen.getByText('Ready')).toHaveClass('badge--success');
    expect(screen.getByRole('status')).toHaveTextContent('Loading profile');
    await userEvent.selectOptions(screen.getByLabelText('Status'), 'interview');
    expect(screen.getByLabelText('Status')).toHaveValue('interview');
  });
  it('renders an empty state and calls the toast dismissal handler', async () => {
    const dismiss = vi.fn();
    render(<><EmptyState title="No applications" description="Start here." /><Toast message="Saved" onClose={dismiss} /></>);
    expect(screen.getByRole('heading', { name: 'No applications' })).toBeInTheDocument();
    expect(screen.getByRole('status')).toHaveTextContent('Saved');
    await userEvent.click(screen.getByRole('button', { name: 'Dismiss notification' }));
    expect(dismiss).toHaveBeenCalledOnce();
  });
  it('calls cancel without confirming', async () => {
    const close = vi.fn(); const confirm = vi.fn();
    render(<ConfirmDialog open title="Delete?" description="This removes it." onClose={close} onConfirm={confirm} />);
    await userEvent.click(screen.getByRole('button', { name: 'Cancel' }));
    expect(close).toHaveBeenCalledOnce(); expect(confirm).not.toHaveBeenCalled();
  });
  it('confirms a destructive action', async () => {
    const confirm = vi.fn(); render(<ConfirmDialog open title="Delete?" description="This removes it." onClose={() => {}} onConfirm={confirm} />);
    await userEvent.click(screen.getByRole('button', { name: 'Confirm' })); expect(confirm).toHaveBeenCalledOnce();
  });
});
