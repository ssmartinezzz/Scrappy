import * as React from 'react';

function ImageWithFallback({ src, alt, className, fallback, fallbackClassName, originalSrc, ...imgProps }) {
  return (
    <>
      {src && (
        <img
          src={src}
          alt={alt}
          className={className}
          onError={e => {
            if (originalSrc && !e.target.dataset.original) {
              e.target.dataset.original = '1';
              e.target.removeAttribute('srcset');
              e.target.src = originalSrc;
              return;
            }
            e.target.style.display = 'none';
            const fb = e.target.nextSibling;
            if (fb) fb.style.display = '';
          }}
          {...imgProps}
        />
      )}
      <div className={fallbackClassName} style={src ? { display: 'none' } : undefined}>
        {fallback}
      </div>
    </>
  );
}

export { ImageWithFallback };
