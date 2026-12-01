import { describe, expect, it } from 'vitest';
import { reminderGroups } from './useReminders';
import type { Reminder } from './types';
const reminder=(id:string,dueAt:Date):Reminder=>({id,applicationId:'a',dueAt:dueAt.toISOString(),message:id,type:'CUSTOM',status:'PENDING',sentAt:null});
describe('reminderGroups',()=>{
 it('separates overdue, remaining today, this week and later in local time',()=>{
  const now=new Date(2026,10,23,12,0); // Monday in local time.
  const rows=[reminder('later',new Date(2026,11,1,9)),reminder('week',new Date(2026,10,25,9)),reminder('today',new Date(2026,10,23,17)),reminder('past',new Date(2026,10,23,9))];
  expect(reminderGroups(rows,now).map(group=>[group.title,group.items.map(item=>item.id)])).toEqual([['Overdue',['past']],['Today',['today']],['This week',['week']],['Later',['later']]]);
 });
});
