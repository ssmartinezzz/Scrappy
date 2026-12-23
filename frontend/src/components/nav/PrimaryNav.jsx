import { forwardRef, useEffect, useRef } from 'react';
import { useLocation } from 'react-router-dom';
import NavMenubar from './NavMenubar';

const PrimaryNav = forwardRef((props, ref) => {
  const { pathname } = useLocation();
  const scrollRef = useRef(null);

  useEffect(() => {
    const activo = scrollRef.current?.querySelector('[aria-current="page"], [data-active="true"]');
    activo?.scrollIntoView?.({ block: 'nearest', inline: 'center' });
  }, [pathname]);

  return <NavMenubar ref={ref} scrollRef={scrollRef} />;
});
PrimaryNav.displayName = 'PrimaryNav';

export default PrimaryNav;
