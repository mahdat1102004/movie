import { useEffect, useState } from 'react';
import { createPortal } from 'react-dom';
import { CirclePlay, X } from 'lucide-react';
import { youtubeEmbed } from '../utils/youtube';

export default function TrailerButton({ url, title, className = 'btn btn-outline btn-lg', iconSize = 20 }) {
  const [open, setOpen] = useState(false);
  const embed = youtubeEmbed(url);

  useEffect(() => {
    if (!open) return undefined;
    const onKey = (e) => e.key === 'Escape' && setOpen(false);
    document.addEventListener('keydown', onKey);
    const prev = document.body.style.overflow;
    document.body.style.overflow = 'hidden';
    return () => {
      document.removeEventListener('keydown', onKey);
      document.body.style.overflow = prev;
    };
  }, [open]);

  if (!url) return null;
  if (!embed) {
    return <a href={url} target="_blank" rel="noopener noreferrer" className={className}><CirclePlay size={iconSize} /> Xem trailer</a>;
  }
  return (
    <>
      <button type="button" className={className} onClick={(e) => { e.preventDefault(); setOpen(true); }}>
        <CirclePlay size={iconSize} /> Xem trailer
      </button>
      {open && createPortal(
        <div className="trailer-modal" role="dialog" aria-modal="true" aria-label={`Trailer ${title || ''}`} onClick={() => setOpen(false)}>
          <div className="trailer-box" onClick={(e) => e.stopPropagation()}>
            <div className="trailer-head">
              <b>{title ? `Trailer · ${title}` : 'Trailer'}</b>
              <button type="button" onClick={() => setOpen(false)} aria-label="Đóng trailer"><X size={22} /></button>
            </div>
            <div className="trailer-frame">
              <iframe src={embed} title={`Trailer ${title || ''}`} allow="autoplay; encrypted-media; picture-in-picture; fullscreen"
                allowFullScreen referrerPolicy="strict-origin-when-cross-origin" />
            </div>
          </div>
        </div>,
        document.body,
      )}
    </>
  );
}
