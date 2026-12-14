/**
 * iTune Live Music Shelves (Best New Songs + New This Week)
 * Fetches real live charts via public CORS-enabled endpoints (itunes.apple.com RSS)
 * with region detection + US fallback, horizontal arrow controls, and live audio preview.
 */
(() => {
  'use strict';

  const songsTrackEl = document.getElementById('live-songs-grid');
  const albumsTrackEl = document.getElementById('live-albums-grid');
  if (!songsTrackEl && !albumsTrackEl) return;

  const SUPPORTED_COUNTRIES = new Set(['us', 'gb', 'in', 'ca', 'au', 'de', 'fr', 'jp', 'kr', 'br', 'mx']);
  let previewAudio = null;
  let activePreviewId = null;

  function detectCountry() {
    try {
      const lang = (navigator.language || 'en-US').split(/[-_]/);
      const region = (lang[1] || '').toLowerCase();
      if (SUPPORTED_COUNTRIES.has(region)) return region;
    } catch (_) {}
    return 'us';
  }

  function scaleArtwork(url, size) {
    if (!url || typeof url !== 'string') return '';
    return url.replace(/\/\d+x\d+bb(\.(?:jpg|png|webp))$/i, `/${size}x${size}bb.jpg`);
  }

  function parseRssEntries(data, isAlbum) {
    const entries = data && data.feed && Array.isArray(data.feed.entry) ? data.feed.entry : [];
    return entries.map((entry) => {
      const id = entry?.id?.attributes?.['im:id'] || '';
      const rawTitle = entry?.['im:name']?.label || entry?.title?.label || '';
      const rawArtist = entry?.['im:artist']?.label || '';
      const images = Array.isArray(entry?.['im:image']) ? entry['im:image'] : [];
      const bestImg = images.length ? images[images.length - 1]?.label : '';
      const rating = (entry?.['im:contentAdvisoryRating']?.label || '').toLowerCase();
      const isExplicit = rating === 'explicit';
      return {
        id,
        title: rawTitle,
        artist: rawArtist,
        artwork: scaleArtwork(bestImg, isAlbum ? 440 : 180),
        explicit: isExplicit,
        ytUrl: `https://music.youtube.com/search?q=${encodeURIComponent(`${rawTitle} ${rawArtist}`.trim())}`,
      };
    }).filter((item) => item.title);
  }

  async function fetchFeed(type, country, limit) {
    const url = `https://itunes.apple.com/${country}/rss/${type}/limit=${limit}/explicit=true/json`;
    const res = await fetch(url);
    if (!res.ok) throw new Error(`HTTP ${res.status}`);
    return res.json();
  }

  async function fetchChartItems(type, limit, isAlbum) {
    const country = detectCountry();
    try {
      const data = await fetchFeed(type, country, limit);
      const parsed = parseRssEntries(data, isAlbum);
      if (parsed.length > 0) return parsed;
    } catch (_) {}

    if (country !== 'us') {
      const fallback = await fetchFeed(type, 'us', limit);
      return parseRssEntries(fallback, isAlbum);
    }
    return [];
  }

  function clearPlayingState() {
    document.querySelectorAll('.yt-song-item.is-playing, .yt-album-card.is-playing').forEach((el) => {
      el.classList.remove('is-playing');
    });
  }

  function stopHeroAudioIfAny() {
    const heroAudio = document.getElementById('local-audio');
    if (heroAudio && !heroAudio.paused) {
      try {
        heroAudio.pause();
      } catch (_) {}
    }
  }

  async function togglePreview(item, cardEl) {
    if (activePreviewId === item.id && previewAudio && !previewAudio.paused) {
      previewAudio.pause();
      clearPlayingState();
      activePreviewId = null;
      return;
    }

    if (!item.id) {
      window.open(item.ytUrl, '_blank', 'noopener,noreferrer');
      return;
    }

    try {
      const lookupRes = await fetch(`https://itunes.apple.com/lookup?id=${encodeURIComponent(item.id)}`);
      const lookupData = await lookupRes.json();
      const firstMatch = Array.isArray(lookupData?.results)
        ? lookupData.results.find((r) => Boolean(r.previewUrl))
        : null;

      if (!firstMatch || !firstMatch.previewUrl) {
        window.open(item.ytUrl, '_blank', 'noopener,noreferrer');
        return;
      }

      stopHeroAudioIfAny();
      if (!previewAudio) {
        previewAudio = new Audio();
        previewAudio.addEventListener('ended', () => {
          clearPlayingState();
          activePreviewId = null;
        });
      }

      clearPlayingState();
      activePreviewId = item.id;
      previewAudio.src = firstMatch.previewUrl;
      await previewAudio.play();
      cardEl.classList.add('is-playing');
    } catch (_) {
      window.open(item.ytUrl, '_blank', 'noopener,noreferrer');
    }
  }

  function createExplicitBadge() {
    const badge = document.createElement('span');
    badge.className = 'yt-explicit-badge';
    badge.title = 'Explicit';
    badge.textContent = 'E';
    return badge;
  }

  function renderSongs(items) {
    if (!songsTrackEl) return;
    songsTrackEl.innerHTML = '';

    items.forEach((item) => {
      const card = document.createElement('div');
      card.className = 'yt-song-item';
      card.setAttribute('role', 'button');
      card.setAttribute('tabindex', '0');
      card.setAttribute('aria-label', `${item.title} by ${item.artist}`);

      const thumbWrap = document.createElement('div');
      thumbWrap.className = 'yt-song-thumb';
      const img = document.createElement('img');
      img.src = item.artwork;
      img.alt = `${item.title} cover`;
      img.loading = 'lazy';
      img.decoding = 'async';
      thumbWrap.appendChild(img);

      const meta = document.createElement('div');
      meta.className = 'yt-song-meta';

      const titleRow = document.createElement('div');
      titleRow.className = 'yt-title-row';
      const title = document.createElement('span');
      title.className = 'yt-item-title';
      title.textContent = item.title;
      titleRow.appendChild(title);
      if (item.explicit) titleRow.appendChild(createExplicitBadge());

      const artist = document.createElement('div');
      artist.className = 'yt-item-artist';
      artist.textContent = item.artist;

      meta.append(titleRow, artist);

      const ext = document.createElement('a');
      ext.className = 'yt-ext-link';
      ext.href = item.ytUrl;
      ext.target = '_blank';
      ext.rel = 'noopener noreferrer';
      ext.title = 'Search on YouTube Music';
      ext.setAttribute('aria-label', `Open ${item.title} on YouTube Music`);
      ext.innerHTML =
        '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><line x1="7" y1="17" x2="17" y2="7"/><polyline points="7 7 17 7 17 17"/></svg>';
      ext.addEventListener('click', (e) => e.stopPropagation());

      card.append(thumbWrap, meta, ext);
      card.addEventListener('click', () => togglePreview(item, card));
      card.addEventListener('keydown', (e) => {
        if (e.key === 'Enter' || e.key === ' ') {
          e.preventDefault();
          togglePreview(item, card);
        }
      });

      songsTrackEl.appendChild(card);
    });
  }

  function renderAlbums(items) {
    if (!albumsTrackEl) return;
    albumsTrackEl.innerHTML = '';

    items.forEach((item) => {
      const card = document.createElement('a');
      card.className = 'yt-album-card';
      card.href = item.ytUrl;
      card.target = '_blank';
      card.rel = 'noopener noreferrer';
      card.setAttribute('aria-label', `${item.title} by ${item.artist}`);

      const artWrap = document.createElement('div');
      artWrap.className = 'yt-album-art';
      const img = document.createElement('img');
      img.src = item.artwork;
      img.alt = `${item.title} cover`;
      img.loading = 'lazy';
      img.decoding = 'async';
      artWrap.appendChild(img);

      const titleRow = document.createElement('div');
      titleRow.className = 'yt-title-row';
      const title = document.createElement('span');
      title.className = 'yt-item-title';
      title.textContent = item.title;
      titleRow.appendChild(title);
      if (item.explicit) titleRow.appendChild(createExplicitBadge());

      const artist = document.createElement('div');
      artist.className = 'yt-item-artist';
      artist.textContent = item.artist;

      card.append(artWrap, titleRow, artist);
      albumsTrackEl.appendChild(card);
    });
  }

  function wireShelfArrows() {
    document.querySelectorAll('[data-shelf-nav]').forEach((btn) => {
      btn.addEventListener('click', () => {
        const targetId = btn.getAttribute('data-target');
        const dir = btn.getAttribute('data-dir') === 'prev' ? -1 : 1;
        const scroller = targetId ? document.getElementById(targetId) : null;
        if (!scroller) return;
        const step = Math.max(260, Math.round(scroller.clientWidth * 0.72));
        scroller.scrollBy({ left: dir * step, behavior: 'smooth' });
      });
    });
  }

  async function init() {
    wireShelfArrows();
    try {
      const [songs, albums] = await Promise.all([
        fetchChartItems('topsongs', 24, false),
        fetchChartItems('topalbums', 16, true),
      ]);
      if (songs.length) renderSongs(songs);
      if (albums.length) renderAlbums(albums);
    } catch (_) {
      if (songsTrackEl && !songsTrackEl.children.length) {
        songsTrackEl.innerHTML = '<p class="yt-shelf-empty">Unable to reach public chart feeds right now.</p>';
      }
      if (albumsTrackEl && !albumsTrackEl.children.length) {
        albumsTrackEl.innerHTML = '<p class="yt-shelf-empty">Unable to reach public release feeds right now.</p>';
      }
    }
  }

  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', init);
  } else {
    init();
  }
})();
