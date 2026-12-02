import * as React from 'react';
import { ResponsiveContainer } from 'recharts';
import { cn } from '@/lib/utils';

export function ChartContainer({ className, children, ...props }) {
  return (
    <div
      data-slot="chart"
      className={cn(
        'flex justify-center text-xs',
        "[&_.recharts-cartesian-axis-tick_text]:fill-[var(--t4)]",
        "[&_.recharts-cartesian-grid_line[stroke='#ccc']]:stroke-[var(--bd)]",
        '[&_.recharts-curve.recharts-tooltip-cursor]:stroke-[var(--bd)]',
        "[&_.recharts-dot[stroke='#fff']]:stroke-transparent",
        '[&_.recharts-layer]:outline-none',
        '[&_.recharts-sector]:outline-none',
        '[&_.recharts-surface]:outline-none',
        className,
      )}
      {...props}
    >
      <ResponsiveContainer>{children}</ResponsiveContainer>
    </div>
  );
}

export { Tooltip as ChartTooltip } from 'recharts';
