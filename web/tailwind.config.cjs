module.exports = {
  content: [
    "./index.html",
    "./src/**/*.{js,ts,jsx,tsx}",
  ],
  theme: {
    extend: {
      fontFamily: {
        sans: ['system-ui', 'Segoe UI', 'Roboto', 'sans-serif'],
        heading: ['system-ui', 'Segoe UI', 'Roboto', 'sans-serif'],
        mono: ['ui-monospace', 'Consolas', 'monospace'],
      },
      colors: {
        primary: '#0F6BDE',
        'primary-light': 'rgba(15, 109, 222, 0.2)',
        'primary-border': 'rgba(15, 109, 222, 0.5)',
        /* Statuts — codes exacts depuis les références design */
        'status-reel': '#22C55E',      /* réel — vert émeraude */
        'status-simule': '#F59E0B',   /* simulé — ambre (jamais utilisé comme décor general) */
        'status-maintenance': '#EF4444', /* maintenance — rouge */
        'status-mission': '#0F6BDE',   /* en mission — bleu électrique */
        /* Graphiques 4 routes — daltonienne Okabe-Ito adaptée, foncée */
        'graph-a': '#00579B', /* route A — bleu nuit */
        'graph-b': '#B45309', /* route B — orange foncé */
        'graph-c': '#047857', /* route C — vert forêt */
        'graph-d': '#B91C1C', /* route D — vermillon foncé */
        /* Mode clair fort contraste (espace chauffeur) */
        'light-bg': '#FFFFFF',
        'light-surface': '#F8FAFC',
        'light-text': '#0F172A',
        'light-secondary': '#334155',
        'light-border': '#64748B',
        'light-accent': '#0F6BDE',
        'light-accent-text': '#FFFFFF',
        /* Fond / texte */
        'muted': '#6B6375',
        'muted-hover': '#9CA3AF',
        'card': '#1E293B',
        'card-hover': '#334155',
        'bg-light': '#F8FAFC',
        'bg-dark': '#0F172A',
        'border-light': '#CBD5E1',
        'border-dark': '#475569',
      },
      borderRadius: {
        lg: 'var(--radius, 0.5rem)',
        md: 'calc(var(--radius, 0.5rem) - 2px)',
        sm: 'calc(var(--radius, 0.5rem) - 4px)',
        'radius-pill': '9999px',
      },
      keyframes: {
        'accordion-down': {
          from: { height: 0 },
          to: { height: 'var(--radix-accordion-height)' },
        },
        'accordion-up': {
          from: { height: 'var(--radix-accordion-height)' },
          to: { height: 0 },
        },
      },
      animation: {
        'accordion-down': 'accordion-down 0.2s ease-out',
        'accordion-up': 'accordion-up 0.2s ease-out',
      },
    },
  },
  plugins: [],
}
