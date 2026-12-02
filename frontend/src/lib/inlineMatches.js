const WHITESPACE = /\s/;

function stopScanner(line, isStop) {
  let from = -1;
  let found = -1;
  return (p) => {
    if (from >= 0 && p >= from && p <= found) return found;
    let i = p;
    while (i < line.length && !isStop(line[i])) i++;
    from = p;
    found = i;
    return i;
  };
}

export function* inlineMatches(line) {
  const n = line.length;
  const toStar = stopScanner(line, c => c === '*' || c === '\n');
  const toTick = stopScanner(line, c => c === '`' || c === '\n');
  const toBracket = stopScanner(line, c => c === ']' || c === '\n');
  const toParen = stopScanner(line, c => c === ')' || c === '(' || WHITESPACE.test(c));
  const toUrlStop = stopScanner(line, c => WHITESPACE.test(c) || '<>()[]'.includes(c));

  const bold = (i) => {
    if (line[i + 1] !== '*') return -1;
    const j = toStar(i + 2);
    return j > i + 2 && line[j] === '*' && line[j + 1] === '*' ? j + 2 : -1;
  };
  const code = (i) => {
    const j = toTick(i + 1);
    return j > i + 1 && line[j] === '`' ? j + 1 : -1;
  };
  const link = (i) => {
    const j = toBracket(i + 1);
    if (!(j > i + 1 && line[j] === ']' && line[j + 1] === '(')) return -1;
    const k = toParen(j + 2);
    return k > j + 2 && line[k] === ')' ? k + 1 : -1;
  };
  const url = (i) => {
    if (!line.startsWith('http', i)) return -1;
    let p = i + 4;
    if (line[p] === 's') p++;
    if (!line.startsWith('://', p)) return -1;
    const q = toUrlStop(p + 3);
    return q > p + 3 ? q : -1;
  };

  let i = 0;
  while (i < n) {
    const c = line[i];
    let end = -1;
    if (c === '*') end = bold(i);
    else if (c === '`') end = code(i);
    else if (c === '[') end = link(i);
    else if (c === 'h') end = url(i);
    if (end > i) {
      yield { index: i, token: line.slice(i, end) };
      i = end;
    } else {
      i++;
    }
  }
}
