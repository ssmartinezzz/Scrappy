'use strict';
const path = require('path');
const root = path.resolve(__dirname, '..');
let parser;
try {
  parser = require(require.resolve('@babel/parser', { paths: [path.join(root, 'frontend')] }));
} catch (e) {
  process.stderr.write('check_no_comments: @babel/parser no disponible, se omite JS\n');
  process.exit(3);
}
const chunks = [];
process.stdin.on('data', (c) => chunks.push(c));
process.stdin.on('end', () => {
  const files = JSON.parse(Buffer.concat(chunks).toString('utf8'));
  const out = [];
  for (const f of files) {
    try {
      const ast = parser.parse(f.content, {
        sourceType: 'unambiguous',
        plugins: ['jsx'],
        errorRecovery: true,
        allowReturnOutsideFunction: true,
      });
      for (const c of ast.comments || []) {
        out.push({ path: f.path, line: c.loc.start.line, text: c.value });
      }
    } catch (e) {
      out.push({ path: f.path, line: 0, text: 'PARSE ERROR: ' + e.message, parseError: true });
    }
  }
  process.stdout.write(JSON.stringify(out));
});
