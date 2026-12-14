/**
 * iTune Shared Navigation (Desktop PillNav + Mobile StaggeredMenu) & Toast System
 */
(() => {
  'use strict';

  // Sleek theme-matched toast notification (zero alert/confirm/prompt)
  let toastEl = null;
  let toastTimer = null;

  function showToast(message) {
    if (!toastEl) {
      toastEl = document.createElement('div');
      toastEl.className = 'itune-toast';
      toastEl.setAttribute('role', 'status');
      toastEl.setAttribute('aria-live', 'polite');

      const dot = document.createElement('span');
      dot.className = 'itune-toast-dot';
      dot.setAttribute('aria-hidden', 'true');

      const label = document.createElement('span');
      label.dataset.toastText = 'true';

      toastEl.append(dot, label);
      document.body.appendChild(toastEl);
    }

    const textNode = toastEl.querySelector('[data-toast-text="true"]');
    if (textNode) textNode.textContent = message;

    toastEl.classList.add('is-shown');
    if (toastTimer) clearTimeout(toastTimer);
    toastTimer = setTimeout(() => {
      if (toastEl) toastEl.classList.remove('is-shown');
    }, 2800);
  }

  window.ITuneToast = { show: showToast };

  // Determine current route page cleanly
  const path = window.location.pathname || '/';
  const currentPage = path.endsWith('docs.html')
    ? 'docs'
    : path.endsWith('downloads.html')
      ? 'downloads'
      : 'home';

  const desktopItems = [
    { label: 'Home', href: './' },
    { label: 'Features', href: currentPage === 'home' ? '#features' : './#features' },
    { label: 'Docs', href: './docs.html' },
    { label: 'Downloads', href: './downloads.html' },
    { label: 'GitHub', href: 'https://github.com/d0x-dev/iTune' }
  ];

  const activeHref = currentPage === 'docs'
    ? './docs.html'
    : currentPage === 'downloads'
      ? './downloads.html'
      : './';

  // Mount Desktop / Tablet PillNav
  const pillMount = document.getElementById('desktop-pill-nav');
  if (pillMount && typeof window.PillNav !== 'undefined') {
    window.PillNav.init(pillMount, {
      logo: './images/ic-itune-waves.svg',
      logoAlt: 'iTune home',
      logoHref: './',
      items: desktopItems,
      activeHref,
      layout: 'joined',
      itemStyle: 'pill',
      hoverEffect: 'glide',
      indicator: 'dot',
      surface: 'glass',
      theme: 'dark',
      size: 'sm',
      collapse: 'never',
      onItemClick: (item, _idx, event) => {
        if (item.href && item.href.startsWith('https://')) {
          event.preventDefault();
          window.open(item.href, '_blank', 'noopener,noreferrer');
        }
      }
    });
  }

  // Mount Mobile StaggeredMenu (<= 768px only)
  const mobileMount = document.getElementById('mobile-staggered-nav');
  if (mobileMount && typeof window.StaggeredMenu !== 'undefined' && typeof window.gsap !== 'undefined') {
    window.StaggeredMenu.init(mobileMount, {
      position: 'right',
      colors: ['#F5B82E', '#1C1C1F', '#0B0B0D'],
      panelBackground: '#0E0E10',
      itemTextColor: '#F5F2EB',
      accentColor: '#F5B82E',
      menuButtonColor: '#F5F2EB',
      openMenuButtonColor: '#F5B82E',
      displaySocials: true,
      displayItemNumbering: true,
      isFixed: true,
      logoHtml: '<a href="./" style="display:inline-flex;align-items:center;gap:10px;text-decoration:none;color:#F5F2EB;font-weight:700;font-size:20px;letter-spacing:-0.04em;"><img src="./images/ic-itune-waves.svg" alt="" width="28" height="28"><span style="color:#F5B82E;">i</span>Tune</a>',
      items: [
        { label: 'Home', link: './' },
        { label: 'Features', link: currentPage === 'home' ? '#features' : './#features' },
        { label: 'Docs', link: './docs.html' },
        { label: 'Downloads', link: './downloads.html' }
      ],
      socialItems: [
        { label: 'GitHub', link: 'https://github.com/d0x-dev/iTune' },
        { label: 'Releases', link: 'https://github.com/d0x-dev/iTune/releases' },
        { label: 'Issues', link: 'https://github.com/d0x-dev/iTune/issues' }
      ]
    });
  }
})();
