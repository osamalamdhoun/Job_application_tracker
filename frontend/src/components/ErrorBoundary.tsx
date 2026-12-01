import { Component } from 'react';
import type { ErrorInfo, ReactNode } from 'react';
import { Button } from './ui';
export class ErrorBoundary extends Component<{ children: ReactNode }, { failed: boolean }> {
  state = { failed: false };
  static getDerivedStateFromError() { return { failed: true }; }
  componentDidCatch(error: Error, info: ErrorInfo) { console.error(error, info); }
  render() { return this.state.failed ? <main className="error-page"><h1>Something went wrong</h1><p>Try reloading the page to continue.</p><Button onClick={() => window.location.reload()}>Reload page</Button></main> : this.props.children; }
}
