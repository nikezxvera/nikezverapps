/* Trio icon set: one hand-drawn set, 24px grid, 2px round stroke, currentColor.
   Replaces every non-cat emoji in the UI (the only emoji in the products are the Noto cats). */
(function () {
  var P = {
    all: '<rect x="4" y="4" width="6.5" height="6.5" rx="1.6"/><rect x="13.5" y="4" width="6.5" height="6.5" rx="1.6"/><rect x="4" y="13.5" width="6.5" height="6.5" rx="1.6"/><rect x="13.5" y="13.5" width="6.5" height="6.5" rx="1.6"/>',
    food: '<path d="M7 4v6a2.5 2.5 0 0 0 5 0V4M9.5 12.5V20M17 4c-2 1.5-2.5 4-2.5 7H17v9"/>',
    coffee: '<path d="M5 9h11v5a4.5 4.5 0 0 1-4.5 4.5h-2A4.5 4.5 0 0 1 5 14zM16 10.5h1.5a2.2 2.2 0 0 1 0 4.5H16M8.5 3.5v2.5M12.5 3.5v2.5"/>',
    park: '<path d="M12 3.5L6.5 11H9l-3.5 5.5h13L15 11h2.5zM12 16.5v4"/>',
    sight: '<path d="M4 19.5h16M6 19.5V11M18 19.5V11M4.5 11L12 5l7.5 6zM10 19.5V14h4v5.5"/>',
    shop: '<path d="M5.5 8.5h13l-1 11h-11zM9 8.5V7a3 3 0 0 1 6 0v1.5"/>',
    fuel: '<path d="M5 20V5h8v15M4 20h10M5 10h8M13 12h2.5v4.5a1.5 1.5 0 0 0 3 0V9L16 6.5"/>',
    rest: '<path d="M4 18V7M4 15h16v3M20 15v-3a3 3 0 0 0-3-3h-6v6"/>',
    home: '<path d="M4 11.5 12 5l8 6.5V20H4zM10 20v-5h4v5"/>',
    work: '<rect x="3.5" y="7.5" width="17" height="12" rx="2"/><path d="M9 7.5V6a1.5 1.5 0 0 1 1.5-1.5h3A1.5 1.5 0 0 1 15 6v1.5M3.5 13h17"/>',
    star: '<path d="M12 3.8l2.5 5.2 5.7.8-4.1 4 1 5.7-5.1-2.7-5.1 2.7 1-5.7-4.1-4 5.7-.8z"/>',
    clock: '<circle cx="12" cy="12" r="8.5"/><path d="M12 7.5V12l3 2"/>',
    globe: '<circle cx="12" cy="12" r="8.5"/><path d="M3.5 12h17M12 3.5c2.5 2.5 3.5 5.3 3.5 8.5s-1 6-3.5 8.5c-2.5-2.5-3.5-5.3-3.5-8.5s1-6 3.5-8.5z"/>',
    pin: '<path d="M12 21s6.5-5.6 6.5-11a6.5 6.5 0 0 0-13 0c0 5.4 6.5 11 6.5 11z"/><circle cx="12" cy="10" r="2.3"/>',
    car: '<path d="M5 16.5V12l2-5h10l2 5v4.5M5 16.5h14M5 16.5V19M19 16.5V19M5 12h14"/><circle cx="8" cy="14.2" r=".6"/><circle cx="16" cy="14.2" r=".6"/>',
    walk: '<circle cx="13" cy="4.5" r="1.8"/><path d="M12 8.5l-3 3.5 2 2-1.5 6M12 8.5l3 3 3 .5M11 14l3 2 .5 4.5"/>',
    road: '<path d="M8 3 5 21M16 3l3 18M12 4v3M12 10v4M12 17v3"/>',
    plus: '<path d="M12 5v14M5 12h14"/>',
    shuffle: '<path d="M4 7h3.5c4 0 5 10 9 10H20M4 17h3.5c1.4 0 2.3-1.2 3.2-2.7M20 7h-3.5c-1.4 0-2.3 1.2-3.2 2.7M17.5 4.5 20 7l-2.5 2.5M17.5 14.5 20 17l-2.5 2.5"/>',
    moon: '<path d="M20 14.5A8 8 0 0 1 9.5 4 8 8 0 1 0 20 14.5z"/>',
    sun: '<circle cx="12" cy="12" r="4"/><path d="M12 3v2M12 19v2M3 12h2M19 12h2M5.6 5.6 7 7M17 17l1.4 1.4M18.4 5.6 17 7M7 17l-1.4 1.4"/>',
    speaker: '<path d="M4.5 9.5v5h3.5L12.5 18V6L8 9.5zM15.5 9a4 4 0 0 1 0 6M18 6.5a8 8 0 0 1 0 11"/>',
    mute: '<path d="M4.5 9.5v5h3.5L12.5 18V6L8 9.5zM16 9.5l5 5M21 9.5l-5 5"/>',
    map: '<path d="M3.5 6.5 9 4.5l6 2 5.5-2v13l-5.5 2-6-2-5.5 2zM9 4.5v13M15 6.5v13"/>',
    rain: '<path d="M7 15a4 4 0 0 1 .5-8A5.5 5.5 0 0 1 18 8.5a3.3 3.3 0 0 1-.5 6.5H7zM9 18l-1 2.5M13 18l-1 2.5M17 18l-1 2.5"/>',
    cloud: '<path d="M7 18a4 4 0 0 1 .5-8A5.5 5.5 0 0 1 18 11.5a3.3 3.3 0 0 1-.5 6.5H7z"/>',
    flag: '<path d="M5 21V4M5 4h11l-2 4 2 4H5"/>',
    go: '<path d="M20 4 4 11l7 2 2 7z"/>',
    stop: '<rect x="6.5" y="6.5" width="11" height="11" rx="2.4"/>',
    close: '<path d="M6 6l12 12M18 6L6 18"/>',
    locate: '<path d="M12 6.5a5.5 5.5 0 1 0 0 11a5.5 5.5 0 0 0 0-11M12 3v3.5M12 17.5V21M3 12h3.5M17.5 12H21M12 11.2a.8.8 0 1 0 0 1.6a.8.8 0 0 0 0-1.6"/>',
    /* turns */
    't-left': '<path d="M18 20v-8a3 3 0 0 0-3-3H6M10 4.5L5.5 9l4.5 4.5"/>',
    't-right': '<path d="M6 20v-8a3 3 0 0 1 3-3h9M14 4.5L18.5 9 14 13.5"/>',
    't-straight': '<path d="M12 20V5M6.5 10L12 4.5 17.5 10"/>',
    't-uturn': '<path d="M17 20V9.5a4.5 4.5 0 0 0-9 0V17M4 13l4 4 4-4"/>',
    't-flag': '<path d="M6 21V4M6 5h11l-2.5 4L17 13H6"/>',
    't-slight-left': '<path d="M15.5 20v-6.5a3 3 0 0 0-.9-2.1L7.5 5M7 11.5V4.5h7"/>',
    't-slight-right': '<path d="M8.5 20v-6.5a3 3 0 0 1 .9-2.1L16.5 5M17 11.5V4.5h-7"/>',
    't-sharp-left': '<path d="M17 20V7.5a2.5 2.5 0 0 0-4.3-1.7L6 13M6 6.5V13h6.5"/>',
    't-sharp-right': '<path d="M7 20V7.5a2.5 2.5 0 0 1 4.3-1.7L18 13M18 6.5V13h-6.5"/>',
    't-round': '<path d="M12 21v-4.5M12 16.5a4.5 4.5 0 1 1 4.2-2.9M20 14.5l-3.800-.9-.9 3.800"/>'
  };
  /* ic('star') outline, ic('star-fill') filled. Extra class optional. */
  window.ic = function (name, cls) {
    var fill = /-fill$/.test(name), n = name.replace(/-fill$/, ''), d = P[n] || P.pin;
    return '<svg class="ic' + (cls ? ' ' + cls : '') + '" viewBox="0 0 24 24" aria-hidden="true" fill="' + (fill ? 'currentColor' : 'none') +
      '" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">' + d + '</svg>';
  };
  /* only the drawing, for icons painted on the map */
  window.icShape = function (name) { return P[name] || P.pin; };
  /* static markup: <i data-i="fuel"></i> becomes the icon */
  window.hydrateIcons = function (root) {
    (root || document).querySelectorAll('i[data-i]').forEach(function (el) {
      el.outerHTML = window.ic(el.getAttribute('data-i'));
    });
  };
  window.hydrateIcons();
})();
