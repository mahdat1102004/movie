import { useEffect, useRef, useState } from 'react';
import { createPortal } from 'react-dom';
import { CirclePlay, ExternalLink, X } from 'lucide-react';
import { youtubeEmbed, youtubeId } from '../utils/youtube';

function TrailerModal({ url, title, onClose }) {
  const [loaded, setLoaded] = useState(false);
  const closeRef = useRef(null);
  const embed = youtubeEmbed(url);
  const watchUrl = `https://www.youtube.com/watch?v=${youtubeId(url)}`;

  useEffect(() => {
    const trigger = document.activeElement;
    const onKey = (e) => e.key === 'Escape' && onClose();
    document.addEventListener('keydown', onKey);
    const prev = document.body.style.overflow;
    document.body.style.overflow = 'hidden';
    closeRef.current?.focus();
    return () => {
      document.removeEventListener('keydown', onKey);
      document.body.style.overflow = prev;
      if (trigger instanceof HTMLElement) trigger.focus();
    };
  }, [onClose]);

  return createPortal(
    <div className="trailer-modal" role="dialog" aria-modal="true" aria-label={`Trailer ${title || ''}`} onClick={onClose}>
      <div className="trailer-box" onClick={(e) => e.stopPropagation()}>
        <div className="trailer-head">
          <div className="trailer-title">
            <CirclePlay size={18} />
            <b>{title ? `Trailer · ${title}` : 'Trailer'}</b>
          </div>
          <div className="trailer-tools">
            <a href={watchUrl} target="_blank" rel="noopener noreferrer" title="Mở trên YouTube">
              <ExternalLink size={18} /><span>YouTube</span>
            </a>
            <button ref={closeRef} type="button" onClick={onClose} aria-label="Đóng trailer"><X size={22} /></button>
          </div>
        </div>
        <div className="trailer-frame">
          {!loaded && (
            <div className="trailer-loading">
              <div className="page-spinner" />
              <span>Đang tải trailer...</span>
            </div>
          )}
          <iframe src={embed} title={`Trailer ${title || ''}`} onLoad={() => setLoaded(true)}
            allow="autoplay; encrypted-media; picture-in-picture; fullscreen"
            allowFullScreen referrerPolicy="strict-origin-when-cross-origin" />
        </div>
      </div>
    </div>,
    document.body,
  );
}

export default function TrailerButton({ url, title, className = 'btn btn-outline btn-lg', iconSize = 20 }) {
  const [open, setOpen] = useState(false);
  const close = useRef(() => setOpen(false)).current;

  if (!url) return null;
  if (!youtubeEmbed(url)) {
    return <a href={url} target="_blank" rel="noopener noreferrer" className={className}><CirclePlay size={iconSize} /> Xem trailer</a>;
  }
  return (
    <>
      <button type="button" className={className} onClick={(e) => { e.preventDefault(); e.stopPropagation(); setOpen(true); }}>
        <CirclePlay size={iconSize} /> Xem trailer
      </button>
      {open && <TrailerModal url={url} title={title} onClose={close} />}
    </>
  );
}
