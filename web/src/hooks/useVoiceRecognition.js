import { useRef, useState } from 'react'

const SPEECH_LANG_MAP = {
  mr: 'mr-IN',
  hi: 'hi-IN',
  en: 'en-IN',
}

export function useVoiceRecognition(onTranscript) {
  const [listening, setListening] = useState(false)
  const [error, setError] = useState('')
  const recognitionRef = useRef(null)

  const supported =
    typeof window !== 'undefined' &&
    Boolean(window.SpeechRecognition || window.webkitSpeechRecognition)

  const startListening = (langCode = 'mr') => {
    setError('')
    if (!supported) {
      setError('Live mic requires Chrome/Edge. You can type any sale text below!')
      return
    }

    const SpeechRecognition =
      window.SpeechRecognition || window.webkitSpeechRecognition
    const recognition = new SpeechRecognition()
    recognition.lang = SPEECH_LANG_MAP[langCode] || 'mr-IN'
    recognition.interimResults = true
    recognition.continuous = false

    recognition.onstart = () => setListening(true)
    recognition.onresult = (event) => {
      const transcript = Array.from(event.results)
        .map((r) => r[0].transcript)
        .join(' ')
      onTranscript(transcript)
    }
    recognition.onerror = (event) => {
      setListening(false)
      if (event.error === 'not-allowed') {
        setError('Mic permission blocked. Type any sale text below to test!')
      } else {
        setError('Could not capture voice. Try again or type below.')
      }
    }
    recognition.onend = () => setListening(false)

    recognitionRef.current = recognition
    recognition.start()
  }

  const stopListening = () => {
    if (recognitionRef.current) {
      recognitionRef.current.stop()
    }
    setListening(false)
  }

  return { listening, error, supported, startListening, stopListening }
}
