export function LogoMark({ size = 38 }) {
  return (
    <svg className="logo-mark" width={size} height={size} viewBox="0 0 48 48" aria-hidden="true">
      <defs>
        <linearGradient id="logo-grad" x1="0" y1="0" x2="1" y2="1">
          <stop offset="0" stopColor="#8b5cf6" />
          <stop offset="1" stopColor="#5b21b6" />
        </linearGradient>
      </defs>
      <path
        d="M8 6h32a4 4 0 0 1 4 4v8a6 6 0 0 0 0 12v8a4 4 0 0 1-4 4H8a4 4 0 0 1-4-4v-8a6 6 0 0 0 0-12v-8a4 4 0 0 1 4-4z"
        fill="url(#logo-grad)"
      />
      <path d="M33 11v4M33 19v4M33 27v4M33 35v2" stroke="#f3ea28" strokeWidth="2" strokeLinecap="round" opacity="0.7" />
      <path d="M14 16.5v15a1.2 1.2 0 0 0 1.8 1l12.5-7.5a1.2 1.2 0 0 0 0-2L15.8 15.5a1.2 1.2 0 0 0-1.8 1z" fill="#f3ea28" />
    </svg>
  );
}

export default function Logo({ size }) {
  return (
    <>
      <LogoMark size={size} />
      <span>CINE<b>TICKET</b></span>
    </>
  );
}
