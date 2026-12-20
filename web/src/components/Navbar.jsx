import { useState } from 'react'
import { Menu, X, Sun, Moon } from 'lucide-react'

const LANG_OPTIONS = [
  { code: 'en', label: 'EN' },
  { code: 'hi', label: 'हिं' },
  { code: 'mr', label: 'मरा' },
]

export default function Navbar({
  onOpenDownload,
  theme,
  onToggleTheme,
  lang,
  onChangeLang,
  t,
}) {
  const [mobileOpen, setMobileOpen] = useState(false)

  const links = [
    { label: t.nav.records, href: '#india-records' },
    { label: t.nav.solutions, href: '#solutions' },
    { label: t.nav.demo, href: '#demo' },
    { label: t.nav.offline, href: '#offline' },
    { label: t.nav.register, href: '#onboarding' },
  ]

  return (
    <header className="navbar">
      <div className="navbar-inner">
        <a href="#" className="brand-logo" aria-label="Lekhyam Home">
          <span className="brand-badge">ले</span>
          <span>Lekhyam</span>
        </a>

        <nav className="nav-links" aria-label="Primary Navigation">
          {links.map((item) => (
            <a key={item.href} href={item.href} className="nav-link">
              {item.label}
            </a>
          ))}
        </nav>

        <div className="nav-actions">
          <div className="lang-switcher" role="group" aria-label="Language selector">
            {LANG_OPTIONS.map((opt) => (
              <button
                key={opt.code}
                type="button"
                className={`lang-pill-btn ${lang === opt.code ? 'active' : ''}`}
                onClick={() => onChangeLang(opt.code)}
              >
                {opt.label}
              </button>
            ))}
          </div>

          <button
            type="button"
            className="theme-toggle-btn"
            onClick={onToggleTheme}
            aria-label={theme === 'dark' ? 'Switch to Light Mode' : 'Switch to Dark Mode'}
            title={theme === 'dark' ? 'Switch to Light Mode' : 'Switch to Dark Mode'}
          >
            {theme === 'dark' ? <Sun size={18} /> : <Moon size={18} />}
          </button>

          <button
            type="button"
            className="nav-cta nav-cta-desktop"
            onClick={onOpenDownload}
          >
            {t.nav.cta}
          </button>

          <button
            type="button"
            className="mobile-menu-btn"
            aria-label="Toggle menu"
            onClick={() => setMobileOpen((prev) => !prev)}
          >
            {mobileOpen ? <X size={24} /> : <Menu size={24} />}
          </button>
        </div>
      </div>

      {mobileOpen && (
        <div
          style={{
            background: 'var(--bg-card)',
            borderTop: '1px solid var(--border-color)',
            padding: '16px 24px 20px',
            display: 'flex',
            flexDirection: 'column',
            gap: '14px',
          }}
        >
          {links.map((item) => (
            <a
              key={item.href}
              href={item.href}
              className="nav-link"
              onClick={() => setMobileOpen(false)}
            >
              {item.label}
            </a>
          ))}
          <button
            type="button"
            className="nav-cta"
            style={{ width: 'fit-content' }}
            onClick={() => {
              setMobileOpen(false)
              onOpenDownload()
            }}
          >
            {t.nav.cta}
          </button>
        </div>
      )}
    </header>
  )
}
