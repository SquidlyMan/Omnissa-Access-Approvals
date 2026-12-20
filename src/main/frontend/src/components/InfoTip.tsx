import { useEffect, useId, useRef, useState } from 'react'
import type { ReactNode } from 'react'
import { createPortal } from 'react-dom'

const WIDTH = 300
const MARGIN = 8

/**
 * A small "i" that explains the thing next to it. It opens on hover, on
 * keyboard focus and on tap, because hover alone is out of reach on a phone or
 * with a keyboard. Drawn into <body>, since the cards it sits in clip whatever
 * leaves them.
 */
export default function InfoTip({ label, children }: { label: string; children: ReactNode }) {
  const id = useId()
  const button = useRef<HTMLButtonElement>(null)
  const [place, setPlace] = useState<{ left: number; top?: number; bottom?: number } | null>(null)

  function open() {
    const r = button.current?.getBoundingClientRect()
    if (!r) return
    const width = Math.min(WIDTH, window.innerWidth - 2 * MARGIN)
    const left = Math.max(MARGIN, Math.min(r.left + r.width / 2 - width / 2, window.innerWidth - width - MARGIN))
    // Above when the lower part of the window has no room for it.
    setPlace(r.bottom > window.innerHeight * 0.65
      ? { left, bottom: window.innerHeight - r.top + 6 }
      : { left, top: r.bottom + 6 })
  }

  const shown = place !== null
  useEffect(() => {
    if (!shown) return
    const close = () => setPlace(null)
    const onKey = (e: KeyboardEvent) => { if (e.key === 'Escape') close() }
    window.addEventListener('scroll', close, true)
    window.addEventListener('resize', close)
    window.addEventListener('keydown', onKey)
    return () => {
      window.removeEventListener('scroll', close, true)
      window.removeEventListener('resize', close)
      window.removeEventListener('keydown', onKey)
    }
  }, [shown])

  return (
    <>
      <button
        ref={button}
        type="button"
        aria-label={label}
        aria-describedby={shown ? id : undefined}
        onMouseEnter={open}
        onMouseLeave={() => setPlace(null)}
        onFocus={open}
        onBlur={() => setPlace(null)}
        onClick={open}
        className="inline-flex h-4 w-4 shrink-0 items-center justify-center rounded-full border border-gray-300 bg-white align-middle text-[10px] font-semibold leading-none text-gray-500 hover:border-omnissa hover:text-omnissa focus:outline-none focus:ring-2 focus:ring-omnissa"
      >
        i
      </button>
      {place && createPortal(
        <div
          id={id}
          role="tooltip"
          style={{ ...place, width: Math.min(WIDTH, window.innerWidth - 2 * MARGIN) }}
          className="pointer-events-none fixed z-[60] space-y-2 rounded-lg bg-gray-900 px-3 py-2.5 text-left text-xs font-normal leading-relaxed text-white shadow-lg"
        >
          {children}
        </div>,
        document.body,
      )}
    </>
  )
}
