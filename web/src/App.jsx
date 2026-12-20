import { useEffect, useState } from 'react'
import { TRANSLATIONS } from './i18n/translations'
import Navbar from './components/Navbar'
import HeroSection from './components/HeroSection'
import HighlightsStrip from './components/HighlightsStrip'
import IndiaRecordsSection from './components/IndiaRecordsSection'
import SolutionPillars from './components/SolutionPillars'
import ShowcaseSection from './components/ShowcaseSection'
import ShopTypesSection from './components/ShopTypesSection'
import WorkflowFieldsSection from './components/WorkflowFieldsSection'
import ComparisonSection from './components/ComparisonSection'
import OfflineBharatSection from './components/OfflineBharatSection'
import Footer from './components/Footer'
import { DownloadModal, PitchModal } from './components/Modals'

export default function App() {
  const [downloadOpen, setDownloadOpen] = useState(false)
  const [pitchOpen, setPitchOpen] = useState(false)
  const [theme, setTheme] = useState(() => {
    const saved = localStorage.getItem('lekhyam-theme')
    return saved === 'dark' ? 'dark' : 'light'
  })
  const [lang, setLang] = useState(() => {
    const saved = localStorage.getItem('lekhyam-lang')
    return saved === 'hi' || saved === 'mr' ? saved : 'en'
  })

  useEffect(() => {
    document.documentElement.setAttribute('data-theme', theme)
    localStorage.setItem('lekhyam-theme', theme)
  }, [theme])

  useEffect(() => {
    localStorage.setItem('lekhyam-lang', lang)
  }, [lang])

  const toggleTheme = () => {
    setTheme((prev) => (prev === 'dark' ? 'light' : 'dark'))
  }

  const t = TRANSLATIONS[lang]

  return (
    <>
      <Navbar
        onOpenDownload={() => setDownloadOpen(true)}
        theme={theme}
        onToggleTheme={toggleTheme}
        lang={lang}
        onChangeLang={setLang}
        t={t}
      />
      <main>
        <HeroSection onOpenDownload={() => setDownloadOpen(true)} t={t} />
        <HighlightsStrip t={t} />
        <IndiaRecordsSection t={t} />
        <SolutionPillars t={t} />
        <ShowcaseSection onOpenDownload={() => setDownloadOpen(true)} t={t} />
        <ShopTypesSection />
        <WorkflowFieldsSection />
        <ComparisonSection />
        <OfflineBharatSection t={t} />
      </main>
      <Footer
        onOpenDownload={() => setDownloadOpen(true)}
        onOpenPitch={() => setPitchOpen(true)}
      />
      <DownloadModal open={downloadOpen} onClose={() => setDownloadOpen(false)} />
      <PitchModal open={pitchOpen} onClose={() => setPitchOpen(false)} />
    </>
  )
}
