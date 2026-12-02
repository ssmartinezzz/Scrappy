import { forwardRef, useEffect, useRef } from 'react';
import { useLocation } from 'react-router-dom';
import NavMenubar from './NavMenubar';
import NavDrawer from './NavDrawer';

const PrimaryNav = forwardRef((props, ref) => {
  const { pathname } = useLocation();
  const scrollRef = useRef(null);

  useEffect(() => {
    const activo = scrollRef.current?.querySelector('[aria-current="page"], [data-active="true"]');
    activo?.scrollIntoView?.({ block: 'nearest', inline: 'center' });
  }, [pathname]);

  return (
    <nav className="primary-nav" aria-label="Principal" ref={ref}>
      <NavDrawer className="shrink-0 md:hidden" />
      <div className="primary-nav-scroll" ref={scrollRef}>
        <NavMenubar />
      </div>
    </nav>
  );
});
PrimaryNav.displayName = 'PrimaryNav';

export default PrimaryNav;
