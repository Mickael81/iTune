/**
 * iTune Scroll Choreography & Viewport Reveals
 * Uses Lenis smooth scroll + compositor-only progress tracking & intersection choreography.
 */
(() => {
  'use strict';

  const prefersReduced = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
  const docRoot = document.documentElement;
  const header = document.querySelector('.site-header');
  const heroDevice = document.querySelector('.device-frame');

  let lenis = null;
  if (!prefersReduced && typeof window.Lenis !== 'undefined') {
    lenis = new window.Lenis({
      duration: 1.15,
      easing: (t) => Math.min(1, 1.001 - Math.pow(2, -10 * t)),
      orientation: 'vertical',
      gestureOrientation: 'vertical',
      smoothWheel: true,
      wheelMultiplier: 1.0,
      touchMultiplier: 1.15,
      infinite: false
    });
    window.__lenis = lenis;

    const raf = (time) => {
      lenis.raf(time);
      requestAnimationFrame(raf);
    };
    requestAnimationFrame(raf);
  }

  function updateScrollProgress() {
    const scrollY = window.scrollY || window.pageYOffset || 0;
    const maxScroll = Math.max(1, document.documentElement.scrollHeight - window.innerHeight);
    const ratio = Math.min(1, Math.max(0, scrollY / maxScroll));
    docRoot.style.setProperty('--scroll-progress', ratio.toFixed(4));

    if (header) {
      header.classList.toggle('is-scrolled', scrollY > 12);
    }

    if (heroDevice && !prefersReduced) {
      const shift = Math.min(28, Math.max(0, scrollY * 0.08));
      heroDevice.style.setProperty('--hero-scroll-y', `${shift.toFixed(1)}px`);
    }
  }

  if (lenis) {
    lenis.on('scroll', updateScrollProgress);
  } else {
    window.addEventListener('scroll', updateScrollProgress, { passive: true });
  }
  window.addEventListener('resize', updateScrollProgress, { passive: true });
  updateScrollProgress();

  // Viewport Intersection Reveal Choreography
  const revealItems = document.querySelectorAll('[data-reveal]');
  if (revealItems.length) {
    if (prefersReduced || typeof IntersectionObserver === 'undefined') {
      revealItems.forEach((el) => el.classList.add('is-visible'));
    } else {
      const revealObserver = new IntersectionObserver((entries, observer) => {
        entries.forEach((entry) => {
          if (!entry.isIntersecting) return;
          entry.target.classList.add('is-visible');
          observer.unobserve(entry.target);
        });
      }, { threshold: 0.08, rootMargin: '0px 0px -32px 0px' });

      revealItems.forEach((el) => revealObserver.observe(el));
    }
  }

  // Smooth anchor scrolling accounting for sticky top header
  document.addEventListener('click', (event) => {
    const anchor = event.target.closest('a[href^="#"]');
    if (!anchor) return;
    const hash = anchor.getAttribute('href');
    if (!hash || hash === '#') return;
    const target = document.querySelector(hash);
    if (!target) return;

    event.preventDefault();
    const headerOffset = header ? Math.round(header.getBoundingClientRect().height + 20) : 84;
    if (window.__lenis && typeof window.__lenis.scrollTo === 'function') {
      window.__lenis.scrollTo(target, { offset: -headerOffset, duration: 1.0 });
    } else {
      const top = Math.max(0, window.scrollY + target.getBoundingClientRect().top - headerOffset);
      window.scrollTo({ top, behavior: prefersReduced ? 'auto' : 'smooth' });
    }
    try { history.pushState(null, '', hash); } catch (_) {}
  });

  // Pause Lenis while a native release dialog is open
  if (lenis && typeof MutationObserver !== 'undefined') {
    const observer = new MutationObserver(() => {
      const openDialog = document.querySelector('dialog[open]');
      if (openDialog) lenis.stop();
      else lenis.start();
    });
    observer.observe(document.body, { childList: true, subtree: true, attributes: true, attributeFilter: ['open'] });
  }
})();
