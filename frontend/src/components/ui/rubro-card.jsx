import * as React from 'react';
import { ArrowRight } from 'lucide-react';
import { cn } from '@/lib/utils';

const RubroCard = React.forwardRef(({
  className,
  imageUrl,
  title,
  icon,
  stats,
  cta = 'Ver picks',
  themeColor,
  onClick,
  ...props
}, ref) => {
return (
    <button
      ref={ref}
      type="button"
      aria-label={title}
      onClick={onClick}
      style={{ '--rubro-theme': themeColor }}
      className={cn('rubro-card', className)}
      {...props}
    >
      {imageUrl && (
        <div className="rubro-card-img" style={{ backgroundImage: `url("${imageUrl}")` }} />
      )}
      <div className="rubro-card-veil" />

      <div className="rubro-card-body">
        <h3 className="rubro-card-title">
          <span aria-hidden="true">{icon}</span> {title}
        </h3>
        {stats && <p className="rubro-card-stats">{stats}</p>}

        <div className="rubro-card-cta">
          <span>{cta}</span>
          <ArrowRight className="rubro-card-arrow h-4 w-4" aria-hidden="true" />
        </div>
      </div>
    </button>
  );
});
RubroCard.displayName = 'RubroCard';

export { RubroCard };
