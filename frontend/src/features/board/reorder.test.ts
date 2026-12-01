import { describe, expect, it } from 'vitest';
import { reorder } from './reorder';
import type { Application } from './types';
const app=(id:string, status:Application['status'],position:number):Application=>({id,status,position,company:'Acme',companyId:'c',title:id,version:0});
describe('reorder',()=>{
  it('moves within a column without mutating the input',()=>{ const before=[app('a','APPLIED',0),app('b','APPLIED',1),app('c','APPLIED',2)]; const after=reorder(before,'a','APPLIED',2); expect(after.filter(x=>x.status==='APPLIED').sort((a,b)=>a.position-b.position).map(x=>x.id)).toEqual(['b','c','a']); expect(before[0].position).toBe(0); });
  it('moves between columns and normalizes both positions',()=>{ const before=[app('a','APPLIED',0),app('b','APPLIED',1),app('c','INTERVIEW',0)]; const after=reorder(before,'a','INTERVIEW',0); expect(after.find(x=>x.id==='b')?.position).toBe(0); expect(after.find(x=>x.id==='a')).toMatchObject({status:'INTERVIEW',position:0}); expect(after.find(x=>x.id==='c')?.position).toBe(1); });
  it('clamps position and ignores unknown ids',()=>{ const before=[app('a','APPLIED',0)]; expect(reorder(before,'a','OFFER',99)[0]).toMatchObject({status:'OFFER',position:0}); expect(reorder(before,'missing','OFFER',0)).toBe(before); });
  it('moves an item upwards and clamps negative positions',()=>{ const before=[app('a','APPLIED',0),app('b','APPLIED',1),app('c','APPLIED',2)]; const after=reorder(before,'c','APPLIED',-1); expect(after.slice().sort((a,b)=>a.position-b.position).map(x=>x.id)).toEqual(['c','a','b']); expect(before.map(x=>x.position)).toEqual([0,1,2]); });
});
