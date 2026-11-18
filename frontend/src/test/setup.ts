import '@testing-library/jest-dom/vitest';
import { afterEach } from 'vitest';
import { cleanup, configure } from '@testing-library/react';

// Forms list all 178 mock contacts, so finding elements can take over the default
// 1 second when the whole suite runs at once.
configure({ asyncUtilTimeout: 3000 });

afterEach(() => {
  cleanup();
  // Clears the access token and the mock store's current user.
  sessionStorage.clear();
});
