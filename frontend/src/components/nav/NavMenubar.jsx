import { NavLink, useLocation } from 'react-router-dom';
import { cn } from '@/lib/utils';
import {
  Menubar, MenubarMenu, MenubarTrigger, MenubarContent, MenubarItem, MenubarLabel,
} from '../ui/menubar';
import { NAV_CONFIG, isMenuActive, visibleNav } from './nav-config';
import { useAuth } from '../../auth/AuthProvider';

const directLinkClass = ({ isActive }) =>
  cn(
    'flex min-h-[40px] shrink-0 cursor-pointer select-none items-center gap-1.5 whitespace-nowrap rounded-full px-3 text-sm font-medium outline-none transition-colors md:min-h-[34px]',
    'hover:bg-s2 hover:text-primary2 focus-visible:bg-s2 focus-visible:text-primary2',
    isActive ? 'bg-[color-mix(in_srgb,var(--p)_12%,transparent)] font-semibold text-primary2' : 'text-t2'
  );

export default function NavMenubar({ className }) {
  const location = useLocation();
  const { identity } = useAuth();
  const config = visibleNav(NAV_CONFIG, identity?.roles || []);
  const links = config.filter(node => node.kind === 'link');
  const menus = config.filter(node => node.kind === 'menu');

  return (
    <div className={cn('flex w-max items-center gap-1', className)}>
      {links.map(node => {
        const Icon = node.icon;
        return (
          <NavLink key={node.to} to={node.to} className={directLinkClass}>
            <Icon size={16} aria-hidden="true" />
            {node.label}
          </NavLink>
        );
      })}
      <Menubar className="h-auto border-none bg-transparent p-0">
        {menus.map(node => {
          const active = isMenuActive(location.pathname, node.items);
          const Icon = node.icon;
          return (
            <MenubarMenu key={node.label}>
              <MenubarTrigger data-active={active ? 'true' : undefined}
                className="min-h-[40px] shrink-0 gap-1.5 whitespace-nowrap rounded-full md:min-h-[34px] data-[active=true]:bg-[color-mix(in_srgb,var(--p)_12%,transparent)]">
                <Icon size={16} aria-hidden="true" />
                {node.label}
              </MenubarTrigger>
              <MenubarContent>
                <MenubarLabel>{node.label}</MenubarLabel>
                {node.items.map(item => {
                  const ItemIcon = item.icon;
                  return (
                    <MenubarItem key={item.to} asChild>
                      <NavLink
                        to={item.to}
                        className={({ isActive }) =>
                          cn('flex items-center gap-2', isActive && 'text-primary2')
                        }
                      >
                        <ItemIcon size={16} aria-hidden="true" />
                        {item.label}
                      </NavLink>
                    </MenubarItem>
                  );
                })}
              </MenubarContent>
            </MenubarMenu>
          );
        })}
      </Menubar>
    </div>
  );
}
