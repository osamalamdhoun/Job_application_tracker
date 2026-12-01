import { describe, expect, it, vi } from 'vitest';
import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { Board } from './Board';
describe('Board',()=>{
  it('renders columns, cards, empty states and a collapsible rejected column',async()=>{
    render(<Board applications={[{id:'1',companyId:'c',company:'Acme',title:'Engineer',status:'APPLIED',position:0,version:0},{id:'2',companyId:'c',company:'Acme',title:'Designer',status:'REJECTED',position:0,version:0}]} onMove={vi.fn()} onOpen={vi.fn()} />);
    for(const name of ['Applied','Interview','Offer','Rejected']) expect(screen.getByRole('heading',{name})).toBeInTheDocument();
    expect(screen.getByRole('button',{name:'Engineer'})).toBeInTheDocument(); expect(screen.queryByText('Designer')).not.toBeInTheDocument();
    expect(screen.getAllByText('No applications here yet')).toHaveLength(2);
    await userEvent.click(screen.getByRole('button',{name:'Show'})); expect(screen.getByRole('button',{name:'Designer'})).toBeInTheDocument();
  });
});
