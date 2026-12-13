function hueOf(text = '') {
  let h = 0;
  for (const ch of text) h = (h * 31 + ch.charCodeAt(0)) % 360;
  return h;
}

export function posterBackground(movie) {
  const hue = hueOf(movie.title);
  return `linear-gradient(165deg, hsl(${hue} 70% 42%) 0%, hsl(${(hue + 40) % 360} 65% 22%) 55%, hsl(${(hue + 80) % 360} 60% 8%) 100%)`;
}
