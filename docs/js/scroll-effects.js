/**
 * iTune Scroll, Parallax, Scroll-Morphing Pill Navbar & Lumas Middle Engine
 * - Desktop (>= 768px & fine pointer): Lenis (lerp: 0.08, smoothWheel: true)
 * - Mobile / Touch (< 768px or coarse pointer): Native hardware touch momentum
 * - Powers: Lumas Pill Header (shrinks & animates on scroll + sliding pill),
 *           Mobile Drawer, Manifesto Velocity Skew, Sticky Pillars, FAQ Accordion
 */
(() => {
  'use strict';

  const prefersReduced = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
  const isMobileViewport = () =>
    window.innerWidth < 768 || window.matchMedia('(pointer: coarse)').matches;

  const docRoot = document.documentElement;
  const pillHeader = document.querySelector('.lumas-pill-header');
  const heroParallax = document.querySelector('.device-frame');
  if (heroParallax) {
    heroParallax.classList.add('itune-hero-parallax');
  }

  const parallaxTargets = Array.from(document.querySelectorAll('.itune-parallax'));
  const curtainMount = document.querySelector('.site-footer-curtain-mount');
  const curtainSpacer = document.querySelector('.site-footer-curtain-spacer');

  const manifestoBand = document.querySelector('.manifesto-band');
  const manifestoRowOne = document.querySelector('.manifesto-row--one');
  const manifestoRowTwo = document.querySelector('.manifesto-row--two');

  let lenis = null;
  let rafId = 0;
  let lastScrollY = window.scrollY || 0;
  let manifestoSkew = 0;

  // ========================================================
  // 1. Lumas-style Pill Nav Slider + Scroll-Spy + Mobile Drawer
  // ========================================================
  function initPillNavigation() {
    const nav = document.querySelector('.lumas-pill-nav');
    const slider = document.querySelector('.lumas-pill-slider');
    const links = nav ? Array.from(nav.querySelectorAll('.lumas-pill-link')) : [];

    let activeLink = links.find((l) => l.classList.contains('is-active')) || links[0] || null;
    let hoveredLink = null;

    function positionSlider(target) {
      if (!nav || !slider || !target) return;
      const navRect = nav.getBoundingClientRect();
      const targetRect = target.getBoundingClientRect();
      if (targetRect.width === 0) return;

      const x = targetRect.left - navRect.left;
      slider.style.width = `${targetRect.width}px`;
      slider.style.transform = `translateX(${x}px)`;
      slider.classList.add('is-ready');

      links.forEach((l) => l.classList.toggle('is-active', l === target));
    }

    if (nav && slider && links.length) {
      links.forEach((link) => {
        link.addEventListener('mouseenter', () => {
          hoveredLink = link;
          positionSlider(link);
        });
        link.addEventListener('click', () => {
          activeLink = link;
          positionSlider(link);
        });
      });

      nav.addEventListener('mouseleave', () => {
        hoveredLink = null;
        if (activeLink) positionSlider(activeLink);
      });

      const sectionLinks = links
        .map((link) => {
          const href = link.getAttribute('href') || '';
          if (!href.startsWith('#') || href.length < 2) return null;
          const target = document.querySelector(href);
          return target ? { link, target } : null;
        })
        .filter(Boolean);

      if (sectionLinks.length && 'IntersectionObserver' in window) {
        const navObserver = new IntersectionObserver(
          (entries) => {
            for (const entry of entries) {
              if (!entry.isIntersecting) continue;
              const match = sectionLinks.find((item) => item.target === entry.target);
              if (match) {
                activeLink = match.link;
                if (!hoveredLink) positionSlider(activeLink);
              }
            }
          },
          { rootMargin: '-32% 0px -56% 0px', threshold: 0 }
        );
        sectionLinks.forEach((item) => navObserver.observe(item.target));
      }

      const refreshSlider = () => {
        if (hoveredLink || activeLink) {
          positionSlider(hoveredLink || activeLink);
        }
      };
      requestAnimationFrame(refreshSlider);
      document.fonts?.ready.then(refreshSlider);
      window.addEventListener('resize', refreshSlider, { passive: true });
    }

    // Mobile drawer toggle
    const toggleBtn = document.querySelector('.lumas-mobile-toggle');
    const drawerWrap = document.querySelector('.lumas-mobile-drawer-wrap');
    if (toggleBtn && drawerWrap) {
      const backdrop = drawerWrap.querySelector('.lumas-mobile-backdrop');
      const drawerLinks = Array.from(drawerWrap.querySelectorAll('a'));
      const toggleLabel = toggleBtn.querySelector('.lumas-mobile-toggle-text');

      function setDrawerOpen(next) {
        drawerWrap.classList.toggle('is-open', next);
        drawerWrap.setAttribute('aria-hidden', next ? 'false' : 'true');
        toggleBtn.setAttribute('aria-expanded', next ? 'true' : 'false');
        if (toggleLabel) toggleLabel.textContent = next ? 'Close' : 'Menu';
        if (lenis) {
          if (next) lenis.stop();
          else lenis.start();
        }
      }

      toggleBtn.addEventListener('click', () => {
        const open = toggleBtn.getAttribute('aria-expanded') === 'true';
        setDrawerOpen(!open);
      });
      if (backdrop) backdrop.addEventListener('click', () => setDrawerOpen(false));
      drawerLinks.forEach((a) => a.addEventListener('click', () => setDrawerOpen(false)));
      document.addEventListener('keydown', (e) => {
        if (e.key === 'Escape' && drawerWrap.classList.contains('is-open')) {
          setDrawerOpen(false);
        }
      });
    }
  }

  // ========================================================
  // 2. Sticky Pillars Scroll-Sync & FAQ Grid Accordion
  // ========================================================
  function initMiddleInteractions() {
    const pillarCards = Array.from(document.querySelectorAll('.pillar-card'));
    const hudBars = Array.from(document.querySelectorAll('.pillar-hud-bar'));
    const hudCounter = document.querySelector('.pillar-hud-counter');
    const hudMetric = document.querySelector('.pillar-hud-metric');
    const hudTitle = document.querySelector('.pillar-hud-title');
    const hudTags = document.querySelector('.pillar-hud-tags');

    function setActivePillar(idx) {
      if (!pillarCards.length) return;
      const clamped = Math.max(0, Math.min(pillarCards.length - 1, idx));
      const card = pillarCards[clamped];

      pillarCards.forEach((c, i) => c.classList.toggle('is-active', i === clamped));
      hudBars.forEach((b, i) => b.classList.toggle('is-active', i === clamped));

      if (hudCounter) {
        hudCounter.textContent = `Pillar ${String(clamped + 1).padStart(2, '0')} / ${String(
          pillarCards.length
        ).padStart(2, '0')}`;
      }
      if (hudMetric && card.dataset.metric) hudMetric.textContent = card.dataset.metric;
      if (hudTitle && card.dataset.title) hudTitle.textContent = card.dataset.title;
      if (hudTags && card.dataset.tags) {
        const list = card.dataset.tags.split('|').filter(Boolean);
        hudTags.innerHTML = '';
        list.forEach((label) => {
          const span = document.createElement('span');
          span.className = 'pillar-hud-tag';
          span.textContent = label;
          hudTags.appendChild(span);
        });
      }
    }

    if (pillarCards.length) {
      pillarCards.forEach((card, idx) => {
        card.addEventListener('click', () => setActivePillar(idx));
      });
      hudBars.forEach((bar, idx) => {
        bar.addEventListener('click', () => {
          setActivePillar(idx);
          const card = pillarCards[idx];
          if (card) {
            if (lenis) lenis.scrollTo(card, { offset: -110 });
            else card.scrollIntoView({ behavior: 'smooth', block: 'center' });
          }
        });
      });

      if ('IntersectionObserver' in window) {
        const pillarObserver = new IntersectionObserver(
          (entries) => {
            for (const entry of entries) {
              if (!entry.isIntersecting) continue;
              const idx = pillarCards.indexOf(entry.target);
              if (idx !== -1) setActivePillar(idx);
            }
          },
          { rootMargin: '-38% 0px -46% 0px', threshold: 0 }
        );
        pillarCards.forEach((c) => pillarObserver.observe(c));
      }
      setActivePillar(0);
    }

    const faqItems = Array.from(document.querySelectorAll('.faq-item'));
    faqItems.forEach((item) => {
      const btn = item.querySelector('.faq-trigger');
      if (!btn) return;
      btn.addEventListener('click', () => {
        const isOpen = item.getAttribute('data-open') === 'true';
        faqItems.forEach((other) => {
          other.setAttribute('data-open', 'false');
          const ob = other.querySelector('.faq-trigger');
          if (ob) ob.setAttribute('aria-expanded', 'false');
        });
        if (!isOpen) {
          item.setAttribute('data-open', 'true');
          btn.setAttribute('aria-expanded', 'true');
        }
      });
    });
  }

  // ========================================================
  // 3. Scroll Effects Loop (Hero, Pill Bar, Manifesto, Footer Curtain)
  // ========================================================
  function updateScrollEffects() {
    const scrollY = window.scrollY || window.pageYOffset || 0;
    const vh = window.innerHeight;
    const velocity = scrollY - lastScrollY;
    lastScrollY = scrollY;

    // Lumas Scroll-Morphing Pill Bar
    if (pillHeader) {
      pillHeader.classList.toggle('is-scrolled', scrollY > 36);
    }

    if (prefersReduced) return;

    // Hero fade/blur
    const heroProgress = Math.min(Math.max(scrollY / 360, 0), 1);
    docRoot.style.setProperty('--hw-hero-progress', heroProgress.toFixed(3));

    // Background parallax drift
    docRoot.style.setProperty('--py-bg', `${(scrollY * 0.12).toFixed(1)}px`);

    // Hero phone differential parallax
    if (heroParallax) {
      const heroOffset = Math.min(Math.max(scrollY * 0.12, 0), 180);
      heroParallax.style.setProperty('--py-hero', `${heroOffset.toFixed(1)}px`);
    }

    // Section aperture parallax
    if (parallaxTargets.length > 0) {
      const vCenter = vh / 2;
      for (let i = 0; i < parallaxTargets.length; i++) {
        const el = parallaxTargets[i];
        const rect = el.getBoundingClientRect();
        if (rect.bottom > -120 && rect.top < vh + 120) {
          const elCenter = rect.top + rect.height / 2;
          const speed = parseFloat(el.getAttribute('data-parallax-speed') || '0.12');
          el.style.setProperty('--py-parallax', `${((elCenter - vCenter) * speed).toFixed(1)}px`);
        }
      }
    }

    // Lumas Dual Opposing Horizontal Manifesto + subtle velocity skew
    if (manifestoBand && manifestoRowOne && manifestoRowTwo) {
      const rect = manifestoBand.getBoundingClientRect();
      if (rect.bottom > -80 && rect.top < vh + 80) {
        const progress = Math.min(Math.max((vh - rect.top) / (vh + rect.height), 0), 1);
        const shiftOne = 4 - progress * 24;
        const shiftTwo = -20 + progress * 24;
        const targetSkew = Math.max(-4.5, Math.min(4.5, -velocity * 0.12));
        manifestoSkew += (targetSkew - manifestoSkew) * 0.25;
        manifestoRowOne.style.transform = `translate3d(${shiftOne.toFixed(2)}%, 0, 0) skewX(${manifestoSkew.toFixed(2)}deg)`;
        manifestoRowTwo.style.transform = `translate3d(${shiftTwo.toFixed(2)}%, 0, 0) skewX(${(-manifestoSkew).toFixed(2)}deg)`;
      }
    }

    // Cobalt Curtain Footer Lift (desktop > 768px)
    if (curtainMount && curtainSpacer && window.innerWidth > 768) {
      const spacerRect = curtainSpacer.getBoundingClientRect();
      const distance = vh - spacerRect.top;
      const progress = Math.min(Math.max(distance / spacerRect.height, 0), 1);
      curtainMount.style.setProperty('--itune-footer-lift', `${((1 - progress) * 200).toFixed(1)}px`);
      curtainMount.style.setProperty('--itune-footer-opacity', progress.toFixed(3));
      curtainMount.style.setProperty('--itune-footer-pe', progress > 0.85 ? 'auto' : 'none');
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
    if (prefersReduced || lenis || typeof window.Lenis === 'undefined') return;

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
    if (prefersReduced || isMobileViewport()) {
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

  initPillNavigation();
  initMiddleInteractions();
  syncScrollEngine();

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
  document.addEventListener('DOMContentLoaded', () => {
    updateScrollEffects();
  });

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
      lenis.scrollTo(target, { offset: hash === '#top' ? 0 : -76 });
    } else {
      const top =
        hash === '#top'
          ? 0
          : Math.max(0, target.getBoundingClientRect().top + window.scrollY - 64);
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
      if (hasActiveModal) lenis.stop();
      else lenis.start();
    }
  });
  if (document.body) {
    bodyObserver.observe(document.body, { childList: true, subtree: true });
  }
})();
