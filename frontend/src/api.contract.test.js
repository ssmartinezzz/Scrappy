import { readFileSync, readdirSync, statSync } from 'node:fs';
import { dirname, join, relative } from 'node:path';
import { fileURLToPath } from 'node:url';

import { describe, expect, it } from 'vitest';

const srcDir = dirname(fileURLToPath(import.meta.url));

function sourceFiles(dir = srcDir, acc = []) {
  for (const entry of readdirSync(dir)) {
    const full = join(dir, entry);
    if (statSync(full).isDirectory()) sourceFiles(full, acc);
    else if (/\.jsx?$/.test(entry) && !/\.test\.jsx?$/.test(entry)) acc.push(full);
  }
  return acc;
}

describe('every API call goes through the configured base URL', () => {
  it('has no component calling a bare relative /api path', () => {
    const offenders = sourceFiles()
      .filter(file => relative(srcDir, file) !== 'api.js')
      .flatMap(file => {
        const lines = readFileSync(file, 'utf8').split('\n');
        return lines
          .map((line, i) => ({ line, n: i + 1 }))
          .filter(({ line }) => /fetch\(\s*['"`]\/api\//.test(line))
          .map(({ n, line }) => `${relative(srcDir, file)}:${n}  ${line.trim()}`);
      });

    expect(offenders).toEqual([]);
  });
});

describe('credentials: include is scoped to authSession.js alone', () => {
  it('api.js never mentions credentials', () => {
    const hits = readFileSync(join(srcDir, 'api.js'), 'utf8')
      .split('\n')
      .map((line, i) => ({ line, n: i + 1 }))
      .filter(({ line }) => /credentials/.test(line));

    expect(hits).toEqual([]);
  });

  it('authedFetch.js never mentions credentials', () => {
    const hits = readFileSync(join(srcDir, 'lib', 'authedFetch.js'), 'utf8')
      .split('\n')
      .map((line, i) => ({ line, n: i + 1 }))
      .filter(({ line }) => /credentials/.test(line));

    expect(hits).toEqual([]);
  });

  it("authSession.js is the only file using credentials: 'include', and uses it exactly twice", () => {
    const occurrencesOutsideAuthSession = sourceFiles()
      .filter(file => relative(srcDir, file) !== join('lib', 'authSession.js'))
      .flatMap(file => {
        const lines = readFileSync(file, 'utf8').split('\n');
        return lines.filter(line => /credentials\s*:\s*['"`]include['"`]/.test(line));
      });
    expect(occurrencesOutsideAuthSession).toEqual([]);

    const codeHits = readFileSync(join(srcDir, 'lib', 'authSession.js'), 'utf8')
      .split('\n')
      .filter(line => !line.trim().startsWith('//'))
      .filter(line => /credentials\s*:\s*['"`]include['"`]/.test(line));
    expect(codeHits).toHaveLength(2);
  });
});
