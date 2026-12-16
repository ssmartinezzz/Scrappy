import * as React from 'react';

function revelar(img) {
  img.classList.add('cargada');
}

function revelarSiCompleta(img) {
  if (img?.complete && img.naturalWidth > 0) revelar(img);
}

function ImageWithFallback({ src, alt, className, fallback, fallbackClassName, originalSrc, fadeIn, ...imgProps }) {
  const fade = fadeIn ? { ref: revelarSiCompleta, onLoad: e => revelar(e.target) } : null;
  return (
    <>
      {src && (
        <img
          src={src}
          alt={alt}
          className={className}
          {...fade}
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
