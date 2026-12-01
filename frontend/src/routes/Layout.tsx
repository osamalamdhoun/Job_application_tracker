import { Link, NavLink, Outlet } from 'react-router-dom';
import { useAuth } from '../features/auth/AuthProvider';
import { usePendingReminders } from '../features/reminders/useReminders';
import { Button } from '../components/ui';
export function Layout() {
 const { user, logout }=useAuth(); const reminders=usePendingReminders(); const overdue=(reminders.data||[]).filter(r=>Date.parse(r.dueAt)<Date.now()).length;
 return <div className="app-shell"><header className="navbar"><Link className="brand" to="/"><span className="brand-mark">&#10035;</span> pathway<span className="brand-period">.</span></Link><nav aria-label="Main navigation"><NavLink end className={({isActive})=>isActive?'nav-active':''} to="/">Board</NavLink><NavLink className={({isActive})=>isActive?'nav-active':''} to="/upcoming">Upcoming {overdue>0 && <span className="nav-count" aria-label={`${overdue} overdue reminders`}>{overdue}</span>}</NavLink><NavLink className={({isActive})=>isActive?'nav-active':''} to="/settings">Settings</NavLink></nav><div className="nav-account"><span className="avatar">{user?.displayName?.slice(0,1).toUpperCase()||'U'}</span><span className="nav-name">{user?.displayName}</span><Button variant="ghost" onClick={()=>void logout()}>Sign out</Button></div></header><Outlet/><footer className="app-footer">Made for your next move <span>&#10035;</span></footer></div>;
}
