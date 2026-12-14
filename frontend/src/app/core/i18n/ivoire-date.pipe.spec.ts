import { expect, it } from 'vitest';
import { IvoireDatePipe } from './ivoire-date.pipe';
it('conserve minuit ivoirien pour une date API sans offset et un instant avec offset belge', () => {
  const pipe = new IvoireDatePipe();
  expect(pipe.transform('2026-12-13', 'yyyy-MM-dd')).toBe('2026-12-13');
  expect(pipe.transform('2026-12-13T00:05:00', 'yyyy-MM-dd HH:mm')).toBe('2026-12-13 00:05');
  expect(pipe.transform('2026-12-13T01:05:00+01:00', 'yyyy-MM-dd HH:mm')).toBe('2026-12-13 00:05');
});
