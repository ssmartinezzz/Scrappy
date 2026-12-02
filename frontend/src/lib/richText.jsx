import { inlineMatches } from './inlineMatches';

const safeHref = (raw) => {
  try {
    return ['http:', 'https:'].includes(new URL(raw).protocol) ? raw : null;
  } catch {
    return null;
  }
};

const linkClass =
  'font-semibold underline decoration-dotted underline-offset-2 hover:decoration-solid';

function Link({ href, children }) {
  return (
    <a href={href} target="_blank" rel="noopener noreferrer" className={linkClass}>
      {children}
    </a>
  );
}

function parseInline(line, keyPrefix) {
  const nodes = [];
  let lastIndex = 0;

  for (const { index, token } of inlineMatches(line)) {
    if (index > lastIndex) nodes.push(line.slice(lastIndex, index));
    const key = `${keyPrefix}-${index}`;

    if (token.startsWith('**')) {
      nodes.push(<strong key={key} className="font-bold">{token.slice(2, -2)}</strong>);
    } else if (token.startsWith('`')) {
      nodes.push(
        <code key={key} className="rounded bg-s3 px-1 py-[1px] font-mono text-[.68rem]">
          {token.slice(1, -1)}
        </code>,
      );
    } else if (token.startsWith('[')) {
      const split = token.indexOf('](');
      const label = token.slice(1, split);
      const href = safeHref(token.slice(split + 2, -1));
      nodes.push(href ? <Link key={key} href={href}>{label}</Link> : token);
    } else {
      const href = safeHref(token);
      nodes.push(href ? <Link key={key} href={href}>{token}</Link> : token);
    }
    lastIndex = index + token.length;
  }

  if (lastIndex < line.length) nodes.push(line.slice(lastIndex));
  return nodes;
}

const PRICE = /\$[\d.,]+/g;

export function highlightPrices(text, color) {
  if (typeof text !== 'string' || !text) return text ?? null;

  const nodes = [];
  let lastIndex = 0;
  let match;
  PRICE.lastIndex = 0;

  while ((match = PRICE.exec(text)) !== null) {
    if (match.index > lastIndex) nodes.push(text.slice(lastIndex, match.index));
    nodes.push(<strong key={match.index} style={{ color }}>{match[0]}</strong>);
    lastIndex = match.index + match[0].length;
  }
  if (lastIndex < text.length) nodes.push(text.slice(lastIndex));
  return nodes;
}

const BULLET_START = /^\s*[-*]\s/;
const LINE_TERMINATOR = /[\r\u2028\u2029]/;

function bulletText(line) {
  const start = BULLET_START.exec(line);
  if (!start) return null;
  const text = line.slice(start[0].length).trimStart();
  return LINE_TERMINATOR.test(text) ? null : text;
}

export function renderRichText(text) {
  if (typeof text !== 'string' || !text) return text ?? null;

  return text.split('\n').map((line, i) => {
    const bullet = bulletText(line);
    if (bullet !== null) {
      return (
        <span key={i} className="flex gap-1.5">
          <span aria-hidden="true">•</span>
          <span>{parseInline(bullet, i)}</span>
        </span>
      );
    }
    if (!line.trim()) return <span key={i} className="h-1.5" />;
    return <span key={i}>{parseInline(line, i)}</span>;
  });
}
