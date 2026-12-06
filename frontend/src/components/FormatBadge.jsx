export default function FormatBadge({ format }) {
  if (!format) return null;
  return <span className={`format-badge format-${format.toLowerCase()}`}>{format}</span>;
}
