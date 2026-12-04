import { useEffect, useId, useRef, useState } from 'react';
import { motion, useMotionValue, useReducedMotion, useSpring } from 'framer-motion';
import { ArrowRight } from 'lucide-react';
import { cn } from '@/lib/utils';
import { ImageWithFallback } from './image-with-fallback';
import { OutfitCollage } from './outfit-collage';

const SLIDE_SIZE_CSS = 'max(220px, min(70vmin, calc(100dvh - var(--sticky-offset) - 220px)))';

const CONTROLS_ALLOWANCE_PX = 96;

const SWIPE_THRESHOLD_PX = 50;

function Slide({ slide, index, current, onSlideActivate }) {
  const slideRef = useRef(null);
  const reduceMotion = useReducedMotion();
  const isActive = current === index;

  const x = useMotionValue(0);
  const y = useMotionValue(0);
  const springX = useSpring(x, { stiffness: 150, damping: 20, mass: 0.5 });
  const springY = useSpring(y, { stiffness: 150, damping: 20, mass: 0.5 });

  function handlePointerMove(e) {
    if (reduceMotion || e.pointerType !== 'mouse' || !isActive) return;
    const el = slideRef.current;
    if (!el) return;
    const r = el.getBoundingClientRect();
    x.set((e.clientX - (r.left + r.width / 2)) / 30);
    y.set((e.clientY - (r.top + r.height / 2)) / 30);
  }

  function handlePointerLeave() {
    x.set(0);
    y.set(0);
  }

  function handleClick(e) {
    onSlideActivate(index, { viaKeyboard: e.detail === 0 });
  }

  const { kind, title, image, descontinuado, sinStock, members, cta, expanded, controlsId } = slide;

  let settleTransform = 'scale(1) rotateX(0deg)';
  if (!isActive) settleTransform = reduceMotion ? 'scale(1)' : 'scale(0.98) rotateX(8deg)';
  const settleTransition = reduceMotion ? 'none' : 'transform 0.5s cubic-bezier(0.4, 0, 0.2, 1)';

  const expandableProps = kind === 'outfit'
    ? { 'aria-expanded': Boolean(expanded), 'aria-controls': controlsId }
    : {};

  return (
    <li
      className="relative z-10 mx-[2vmin] flex flex-1 flex-col items-center justify-center rounded-[4px] [perspective:1200px] [transform-style:preserve-3d]"
      style={{
        width: `var(--tc-slide-size, ${SLIDE_SIZE_CSS})`,
        height: `var(--tc-slide-size, ${SLIDE_SIZE_CSS})`,
      }}
    >
      <button
          ref={slideRef}
          type="button"
          tabIndex={isActive ? 0 : -1}
          aria-label={title}
          {...expandableProps}
          className={cn(
            'relative flex h-full w-full flex-col items-center justify-center rounded-[4px] border-0 bg-transparent p-0',
            'text-center text-white',
            'focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary focus-visible:ring-offset-2 focus-visible:ring-offset-bg'
          )}
          style={{
            transform: settleTransform,
            transition: settleTransition,
            transformOrigin: 'bottom',
          }}
          onClick={handleClick}
          onPointerMove={handlePointerMove}
          onPointerLeave={handlePointerLeave}
        >
          <motion.div
            className="absolute inset-0 overflow-hidden rounded-[4px] bg-s3"
            style={isActive && !reduceMotion ? { x: springX, y: springY } : undefined}
          >
            {kind === 'outfit' ? (
              <OutfitCollage members={members} dimmed={!isActive} />
            ) : (
              <ImageWithFallback
                src={image}
                alt={title}
                loading="eager"
                className="absolute inset-0 h-full w-full object-cover transition-opacity duration-500 ease-in-out"
                style={{ opacity: isActive ? 1 : 0.5 }}
                fallbackClassName="flex h-full w-full items-center justify-center text-t4"
                fallback={<span className="text-xs">Sin imagen</span>}
              />
            )}

            {isActive && (
              <div className="absolute inset-0" style={{ background: 'rgba(0,0,0,0.4)' }} aria-hidden="true" />
            )}

            {(descontinuado || sinStock) && (
              <div className="absolute left-3 top-3 flex flex-col items-start gap-1">
                {sinStock && (
                  <span
                    className="rounded-full px-2 py-0.5 text-xs font-bold"
                    style={{ background: 'var(--sem-negative)', color: 'var(--on-accent)' }}
                  >
                    Sin stock
                  </span>
                )}
                {descontinuado && (
                  <span
                    className="rounded-full px-2 py-0.5 text-xs font-bold text-white"
                    style={{ background: 'rgba(192,57,43,0.9)' }}
                  >
                    Descontinuado
                  </span>
                )}
              </div>
            )}
          </motion.div>

          <article
            className={cn(
              'relative p-[4vmin] transition-opacity duration-300 ease-in-out',
              isActive ? 'visible opacity-100' : 'invisible opacity-0'
            )}
          >
            <h2
              className="relative text-lg font-semibold md:text-2xl lg:text-3xl"
              style={{ textShadow: '0 1px 4px rgba(0,0,0,0.85)' }}
            >
              {title}
            </h2>
            <div className="mt-4 flex justify-center">
              <span className="inline-flex h-11 items-center gap-1.5 rounded-2xl bg-white px-4 text-xs font-semibold text-[#1D1F2F] shadow-[0px_2px_3px_-1px_rgba(0,0,0,0.15)] sm:text-sm">
                {cta}
                <ArrowRight className="h-4 w-4" aria-hidden="true" />
              </span>
            </div>
          </article>
      </button>
    </li>
  );
}

function CarouselControl({ direction, label, onClick }) {
  return (
    <button
      type="button"
      onClick={onClick}
      aria-label={label}
      title={label}
      className={cn(
        'mx-2 flex h-11 w-11 items-center justify-center rounded-full border-2 border-transparent bg-s3 text-t2',
        'transition duration-200 hover:-translate-y-0.5 active:translate-y-0.5',
        'focus-visible:outline-none focus-visible:border-primary focus-visible:ring-2 focus-visible:ring-primary',
        direction === 'previous' && 'rotate-180'
      )}
    >
      <ArrowRight className="h-5 w-5" aria-hidden="true" />
    </button>
  );
}

export function TiltCarousel({ slides, className }) {
  const [current, setCurrent] = useState(0);
  const reduceMotion = useReducedMotion();
  const id = useId();
  const dragStartXRef = useRef(null);

  const safeSlides = slides || [];
  const hasMultiple = safeSlides.length > 1;

  useEffect(() => {
    if (current > safeSlides.length - 1) setCurrent(0);
  }, [safeSlides.length, current]);

  function goPrevious() {
    setCurrent(c => (c - 1 < 0 ? safeSlides.length - 1 : c - 1));
  }
  function goNext() {
    setCurrent(c => (c + 1 === safeSlides.length ? 0 : c + 1));
  }
  function handleSlideActivate(index, { viaKeyboard = false } = {}) {
    const wasCurrent = index === current;
    if (!wasCurrent) setCurrent(index);
    if (wasCurrent || viaKeyboard) {
      safeSlides[index]?.onActivate?.(safeSlides[index]);
    }
  }

  function handlePointerDown(e) {
    if (e.pointerType === 'mouse') return;
    dragStartXRef.current = e.clientX;
  }
  function handlePointerUp(e) {
    if (dragStartXRef.current == null) return;
    const delta = e.clientX - dragStartXRef.current;
    dragStartXRef.current = null;
    if (!hasMultiple) return;
    if (delta > SWIPE_THRESHOLD_PX) goPrevious();
    else if (delta < -SWIPE_THRESHOLD_PX) goNext();
  }

  if (safeSlides.length === 0) return null;

  const outerHeight = hasMultiple
    ? `calc(${SLIDE_SIZE_CSS} + ${CONTROLS_ALLOWANCE_PX}px)`
    : SLIDE_SIZE_CSS;

  return (
    <div className={cn('relative w-full overflow-hidden', className)} style={{ height: outerHeight }}>
      <section
        className="tilt-carousel relative mx-auto"
        style={{ '--tc-slide-size': SLIDE_SIZE_CSS, width: 'var(--tc-slide-size)', height: 'var(--tc-slide-size)' }}
        aria-roledescription="carousel"
        aria-labelledby={`tilt-carousel-heading-${id}`}
      >
        <span id={`tilt-carousel-heading-${id}`} className="sr-only">Favoritos</span>
        <ul
          className="absolute flex touch-pan-y"
          style={{
            marginLeft: '-2vmin',
            marginRight: '-2vmin',
            transform: `translateX(-${current * (100 / safeSlides.length)}%)`,
            transition: reduceMotion ? 'none' : 'transform 0.6s ease-out',
          }}
          onPointerDown={handlePointerDown}
          onPointerUp={handlePointerUp}
        >
          {safeSlides.map((slide, index) => (
            <Slide key={slide.id ?? index} slide={slide} index={index} current={current} onSlideActivate={handleSlideActivate} />
          ))}
        </ul>

        {hasMultiple && (
          <div className="absolute top-[calc(100%+1rem)] flex w-full justify-center">
            <CarouselControl direction="previous" label="Ver favorito anterior" onClick={goPrevious} />
            <CarouselControl direction="next" label="Ver favorito siguiente" onClick={goNext} />
          </div>
        )}
      </section>
    </div>
  );
}
