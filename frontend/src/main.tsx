import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import './index.css';
import App from './App.tsx';
import { initTheme } from './lib/theme';

initTheme();

// Pages load as separate chunks. After a deploy, a tab opened earlier asks for chunk names that
// no longer exist; reload once to get the new build instead of showing a broken page. The
// timestamp stops a reload loop if the chunk is missing for some other reason.
window.addEventListener('vite:preloadError', (event) => {
  const key = 'chunk-reload-at';
  let last = 0;
  try {
    last = Number(sessionStorage.getItem(key) ?? 0);
  } catch {
    // Storage blocked: reload anyway, once per page view.
  }
  if (Date.now() - last < 10_000) return;
  event.preventDefault();
  try {
    sessionStorage.setItem(key, String(Date.now()));
  } catch {
    // ignore
  }
  window.location.reload();
});

async function enableMocking() {
  if (import.meta.env.VITE_USE_MOCK === 'true') {
    const { worker } = await import('./mocks/browser');
    return worker.start();
  }
}

enableMocking().catch((error) => {
  console.error('Failed to initialize MSW mock service worker:', error);
}).finally(() => {
  createRoot(document.getElementById('root')!).render(
    <StrictMode>
      <App />
    </StrictMode>,
  );
});
