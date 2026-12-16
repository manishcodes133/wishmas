// Apply the saved (or system) theme before first paint so there is no light flash in night mode.
// A separate file (not inline) so the Content-Security-Policy can forbid inline scripts.
try {
  var saved = localStorage.getItem('wishmas-theme');
  var dark = saved ? saved === 'dark' : window.matchMedia('(prefers-color-scheme: dark)').matches;
  if (dark) document.documentElement.classList.add('dark');
} catch {
  // Storage or matchMedia unavailable: keep the light theme.
}
