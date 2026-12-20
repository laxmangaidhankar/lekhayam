import { useState } from 'react'
import {
  Mic,
  MicOff,
  ArrowRight,
  FileCheck2,
  WifiOff,
  Sparkles,
} from 'lucide-react'
import { parseSaleText } from '../utils/saleParser'
import { useVoiceRecognition } from '../hooks/useVoiceRecognition'

const HERO_PRESETS = {
  mr: 'दोन किलो तांदूळ साठ रुपये किलो, अर्धा किलो तूर डाळ ऐंशी रुपये आणि एक लिटर तेल एकशे पंचेचाळीस रुपये',
  hi: 'तीन किलो आटा पैंतालीस रुपये किलो, एक किलो चीनी बयालीस रुपये और दो साबुन साठ रुपये',
  en: '2 kg Rice 60 rupees per kg, 500 g Sugar 25 rupees and 1 L Oil 145 rupees',
}

export default function HeroSection({ onOpenDownload, t }) {
  const [voiceLang, setVoiceLang] = useState('mr')
  const [spokenText, setSpokenText] = useState(HERO_PRESETS.mr)

  const { listening, error, startListening, stopListening } =
    useVoiceRecognition((transcript) => {
      setSpokenText(transcript)
    })

  const parsedItems = parseSaleText(spokenText)
  const totalAmount = parsedItems.reduce((sum, item) => sum + item.amount, 0)

  const handlePresetLang = (code) => {
    setVoiceLang(code)
    setSpokenText(HERO_PRESETS[code])
  }

  return (
    <section id="company" className="hero-section">
      <div className="container">
        {/* Minimal Centered Hero Copy */}
        <div className="hero-centered">
          <div className="hero-pill">
            <WifiOff size={14} />
            <span>{t.hero.pill}</span>
          </div>

          <h1 className="hero-title">
            {t.hero.titleStart}
            <span>{t.hero.titleAccent}</span>
          </h1>

          <p className="hero-subtitle">{t.hero.subtitle}</p>

          <div className="hero-actions">
            <button
              type="button"
              className="btn-primary"
              onClick={onOpenDownload}
            >
              {t.hero.primaryCta} <ArrowRight size={17} />
            </button>
            <a href="#demo" className="btn-secondary">
              {t.hero.secondaryCta}
            </a>
          </div>
        </div>

        
      </div>
    </section>
  )
}
