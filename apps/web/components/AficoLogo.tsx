export function AficoLogo({
  size = 36,
  showText = true,
  subtitle,
}: {
  size?: number;
  showText?: boolean;
  subtitle?: string;
}) {
  return (
    <div className="inline-flex items-center gap-3">
      <svg
        width={size}
        height={size}
        viewBox="0 0 40 40"
        fill="none"
        xmlns="http://www.w3.org/2000/svg"
        aria-hidden="true"
        className="shrink-0"
      >
        <rect width="40" height="40" rx="10" fill="#0B2B48" />
        <rect
          x="0.75"
          y="0.75"
          width="38.5"
          height="38.5"
          rx="9.25"
          stroke="#E6A65D"
          strokeOpacity="0.45"
          strokeWidth="1.5"
        />
        <path
          d="M20 8L10 31H15.2L17.3 25.8H22.7L24.8 31H30L20 8ZM18.7 21.8L20 18.2L21.3 21.8H18.7Z"
          fill="#E6A65D"
        />
        <circle cx="20" cy="13.5" r="1.5" fill="#FFFFFF" />
      </svg>
      {showText && (
        <div>
          <span className="block text-sm font-bold tracking-tight text-foreground">AFICO</span>
          {subtitle && (
            <span className="block text-[11px] text-muted-foreground">{subtitle}</span>
          )}
        </div>
      )}
    </div>
  );
}
