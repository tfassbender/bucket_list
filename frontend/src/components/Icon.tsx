/** A decorative Font Awesome icon; the surrounding control carries the accessible name. */
export function Icon({ name, className }: { name: string; className?: string }) {
  const style = name.startsWith('fa-') ? name : `fa-solid fa-${name}`
  return <i className={className ? `${style} ${className}` : style} aria-hidden="true" />
}
