/**
 * iTune Smooth Scroll & Parallax Engine
 * Hybrid Lumas-pattern orchestration:
 * - Desktop (>= 768px & fine pointer): Lenis (lerp: 0.08, smoothWheel: true)
 * - Mobile / Touch (< 768px or coarse pointer): Native hardware touch momentum (60/120fps)
 * - Preserves all Hermes-style sticky masthead, parallax, and curtain footer UI effects
 */
(() => {
  'use strict';

  const prefersReduced = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
  if (prefersReduced) return;

  const isMobileViewport = () =>
    window.innerWidth < 768 || window.matchMedia('(pointer: coarse)').matches;

  const docRoot = document.documentElement;
  const masthead = document.querySelector('.masthead');
  const heroParallax = document.querySelector('.device-frame');
  if (heroParallax) {
    heroParallax.classList.add('itune-hero-parallax');
  }

  const parallaxTargets = Array.from(document.querySelectorAll('.itune-parallax'));
  const curtainMount = document.querySelector('.site-footer-curtain-mount');
  const curtainSpacer = document.querySelector('.site-footer-curtain-spacer');

  let lenis = null;
  let rafId = 0;

  function updateScrollEffects() {
    const scrollY = window.scrollY || window.pageYOffset || 0;
    const vh = window.innerHeight;

    // 1. Hero fade/blur progress
    const heroProgress = Math.min(Math.max(scrollY / 360, 0), 1);
    docRoot.style.setProperty('--hw-hero-progress', heroProgress.toFixed(3));

    // 2. Background parallax drift
    const bgOffset = (scrollY * 0.12).toFixed(1);
    docRoot.style.setProperty('--py-bg', `${bgOffset}px`);

    // 3. Sticky Frosted Glass Masthead
    if (masthead) {
      if (scrollY > 70) {
        masthead.classList.add('is-sticky');
      } else {
        masthead.classList.remove('is-sticky');
      }
    }

    // 4. Hero Differential Parallax
    if (heroParallax) {
      const heroOffset = Math.min(Math.max(scrollY * 0.12, 0), 180);
      heroParallax.style.setProperty('--py-hero', `${heroOffset.toFixed(1)}px`);
    }

    // 5. Section Aperture Parallax
    if (parallaxTargets.length > 0) {
      const vCenter = vh / 2;
      for (let i = 0; i < parallaxTargets.length; i++) {
        const el = parallaxTargets[i];
        const rect = el.getBoundingClientRect();
        if (rect.bottom > -120 && rect.top < vh + 120) {
          const elCenter = rect.top + rect.height / 2;
          const speed = parseFloat(el.getAttribute('data-parallax-speed') || '0.12');
          const offset = (elCenter - vCenter) * speed;
          el.style.setProperty('--py-parallax', `${offset.toFixed(1)}px`);
        }
      }
    }

    // 6. Sticky Curtain Reveal / Footer Lift Effect (desktop > 768px)
    if (curtainMount && curtainSpacer && window.innerWidth > 768) {
      const spacerRect = curtainSpacer.getBoundingClientRect();
      const distance = vh - spacerRect.top;
      const progress = Math.min(Math.max(distance / spacerRect.height, 0), 1);
      const currentLift = ((1 - progress) * 200).toFixed(1);
      const opacity = progress.toFixed(3);
      const pe = progress > 0.85 ? 'auto' : 'none';

      curtainMount.style.setProperty('--itune-footer-lift', `${currentLift}px`);
      curtainMount.style.setProperty('--itune-footer-opacity', opacity);
      curtainMount.style.setProperty('--itune-footer-pe', pe);
    }
  }

  let ticking = false;
  function onNativeScroll() {
    if (ticking) return;
    ticking = true;
    requestAnimationFrame(() => {
      ticking = false;
      updateScrollEffects();
    });
  }

  function startDesktopLenis() {
    if (lenis || typeof window.Lenis === 'undefined') return;

    lenis = new window.Lenis({
      lerp: 0.08,
      smoothWheel: true,
      wheelMultiplier: 0.9,
      touchMultiplier: 1.4,
      orientation: 'vertical',
      gestureOrientation: 'vertical',
      infinite: false,
    });

    window.__lenis = lenis;
    lenis.on('scroll', updateScrollEffects);

    function raf(time) {
      if (!lenis) return;
      lenis.raf(time);
      rafId = requestAnimationFrame(raf);
    }
    rafId = requestAnimationFrame(raf);
  }

  function stopLenis() {
    if (rafId) {
      cancelAnimationFrame(rafId);
      rafId = 0;
    }
    if (lenis) {
      lenis.destroy();
      lenis = null;
    }
    window.__lenis = null;
  }

  function syncScrollEngine() {
    if (isMobileViewport()) {
      stopLenis();
      window.removeEventListener('scroll', onNativeScroll);
      window.addEventListener('scroll', onNativeScroll, { passive: true });
    } else {
      window.removeEventListener('scroll', onNativeScroll);
      startDesktopLenis();
      if (!lenis) {
        window.addEventListener('scroll', onNativeScroll, { passive: true });
      }
    }
    updateScrollEffects();
  }

  syncScrollEngine();

  // Keep engine synced if desktop viewport is resized across 768px
  let resizeTimer = null;
  window.addEventListener(
    'resize',
    () => {
      clearTimeout(resizeTimer);
      resizeTimer = setTimeout(syncScrollEngine, 120);
      updateScrollEffects();
    },
    { passive: true }
  );
  document.addEventListener('DOMContentLoaded', updateScrollEffects);

  // Smooth anchor scrolling (Lumas desktop Lenis vs native mobile momentum)
  document.addEventListener('click', (e) => {
    if (e.defaultPrevented) return;
    const anchor = e.target.closest('a[href^="#"]');
    if (!anchor) return;

    const hash = anchor.getAttribute('href');
    if (!hash || hash.length <= 1) return;

    const target = document.querySelector(hash);
    if (!target) return;

    e.preventDefault();
    if (lenis) {
      lenis.scrollTo(target, { offset: hash === '#top' ? 0 : -64 });
    } else {
      const top =
        hash === '#top'
          ? 0
          : Math.max(0, target.getBoundingClientRect().top + window.scrollY - 56);
      window.scrollTo({ top, behavior: 'smooth' });
    }
    try {
      history.pushState(null, '', hash);
    } catch (_) {}
  });

  // Modal Observer: Pause Lenis when any modal or dialog is open
  const bodyObserver = new MutationObserver(() => {
    const hasActiveModal = document.querySelector(
      '.release-modal-backdrop, [role="dialog"][aria-modal="true"]'
    );
    if (lenis) {
      if (hasActiveModal) {
        lenis.stop();
      } else {
        lenis.start();
      }
    }
  });
  if (document.body) {
    bodyObserver.observe(document.body, { childList: true, subtree: true });
  }
})();
