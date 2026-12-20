import { ArrowRight } from 'lucide-react'

const PILLAR_ICONS = [
  {
    href: '#demo',
    icon: (
      <svg width="72" height="72" viewBox="0 0 72 72" fill="none">
        <rect x="12" y="14" width="48" height="44" rx="14" fill="#EDE9FE" />
        <rect x="29" y="20" width="14" height="22" rx="7" fill="#5F259F" />
        <path
          d="M23 34C23 41.18 28.82 47 36 47C43.18 47 49 41.18 49 34"
          stroke="#A78BFA"
          strokeWidth="3.5"
          strokeLinecap="round"
        />
        <path d="M36 47V53" stroke="#5F259F" strokeWidth="3.5" strokeLinecap="round" />
        <circle cx="52" cy="20" r="6" fill="#F9A8D4" />
      </svg>
    ),
  },
  {
    href: '#demo',
    icon: (
      <svg width="72" height="72" viewBox="0 0 72 72" fill="none">
        <rect x="16" y="42" width="10" height="16" rx="3" fill="#A78BFA" />
        <rect x="31" y="30" width="10" height="28" rx="3" fill="#F9A8D4" />
        <rect x="46" y="18" width="10" height="40" rx="3" fill="#5F259F" />
        <circle cx="24" cy="22" r="8" fill="#FDE68A" />
        <text x="21" y="26" fill="#5F259F" fontSize="11" fontWeight="800">
          ₹
        </text>
      </svg>
    ),
  },
  {
    href: '#demo',
    icon: (
      <svg width="72" height="72" viewBox="0 0 72 72" fill="none">
        <path
          d="M22 14H44L52 22V56C52 57.6569 50.6569 59 49 59H22C20.3431 59 19 57.6569 19 56V17C19 15.3431 20.3431 14 22 14Z"
          fill="#DBEAFE"
        />
        <path d="M44 14L52 22H44V14Z" fill="#93C5FD" />
        <rect x="25" y="28" width="20" height="3.5" rx="1.75" fill="#5F259F" />
        <rect x="25" y="36" width="14" height="3.5" rx="1.75" fill="#818CF8" />
        <circle cx="48" cy="48" r="10" fill="#34D399" />
        <path
          d="M44 48L47 51L52.5 45"
          stroke="#FFFFFF"
          strokeWidth="2.5"
          strokeLinecap="round"
          strokeLinejoin="round"
        />
      </svg>
    ),
  },
  {
    href: '#offline',
    icon: (
      <svg width="72" height="72" viewBox="0 0 72 72" fill="none">
        <rect x="14" y="22" width="44" height="28" rx="8" fill="#5EEAD4" />
        <rect x="20" y="28" width="20" height="16" rx="4" fill="#FFFFFF" />
        <circle cx="30" cy="36" r="5" fill="#5F259F" />
        <circle cx="50" cy="20" r="8" fill="#C4B5FD" />
        <path
          d="M47 20L53 20M50 17L50 23"
          stroke="#5F259F"
          strokeWidth="2.2"
          strokeLinecap="round"
        />
      </svg>
    ),
  },
]

export default function SolutionPillars({ t }) {
  return (
    <section id="solutions" className="pillars-section">
      <div className="container">
        <div className="pillars-grid">
          {t.pillars.map((item, idx) => (
            <a key={item.title} href={PILLAR_ICONS[idx].href} className="pillar-card">
              <div>
                <div className="pillar-icon-wrap">{PILLAR_ICONS[idx].icon}</div>
                <h2 className="pillar-title">{item.title}</h2>
                <p className="pillar-desc">{item.desc}</p>
              </div>
              <div className="pillar-arrow">
                <ArrowRight size={20} />
              </div>
            </a>
          ))}
        </div>
      </div>
    </section>
  )
}
