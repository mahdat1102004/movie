export default function Field({ label, required, error, children, wide }) {
  return (
    <label className={`auth-field${error ? ' has-error' : ''}${wide ? ' wide' : ''}`}>
      <span>{label}{required && <b className="req">*</b>}</span>
      {children}
      {error && <small className="field-error">{error}</small>}
    </label>
  );
}
