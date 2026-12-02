import { useEffect, useRef, useState } from 'react';

const SCROLL_THRESHOLD = 8;
const TOP_GUARD = 40;

export default function useStickyFilterBar() {
  const heroRef = useRef(null);
  const [hidden, setHidden] = useState(false);
  const lastYRef = useRef(0);

  useEffect(() => {
    lastYRef.current = window.scrollY;
    let ticking = false;

    function onScroll() {
      if (ticking) return;
      ticking = true;
      requestAnimationFrame(() => {
        const y = window.scrollY;
        if (y <= TOP_GUARD) {
          setHidden(false);
          lastYRef.current = y;
        } else {
          const delta = y - lastYRef.current;
          if (Math.abs(delta) >= SCROLL_THRESHOLD) {
            setHidden(delta > 0);
            lastYRef.current = y;
          }
        }
        ticking = false;
      });
    }

    window.addEventListener('scroll', onScroll, { passive: true });
    return () => window.removeEventListener('scroll', onScroll);
  }, []);

  useEffect(() => {
    const node = heroRef.current;
    if (!node) return undefined;
    const update = () => {
      document.documentElement.style.setProperty('--catalogo-hero-h', `${node.offsetHeight}px`);
    };
    const ro = new ResizeObserver(update);
    ro.observe(node);
    update();
    return () => {
      ro.disconnect();
      document.documentElement.style.removeProperty('--catalogo-hero-h');
    };
  }, []);

  return { hidden, heroRef };
}
