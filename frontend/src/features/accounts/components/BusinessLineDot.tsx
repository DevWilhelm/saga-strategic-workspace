import React from 'react';
import type { BusinessLineSummary } from '../../../types/account';

interface BusinessLineDotProps {
  businessLine: BusinessLineSummary | string;
  showLabel?: boolean;
  className?: string;
}

export const BusinessLineDot: React.FC<BusinessLineDotProps> = ({
  businessLine,
  showLabel = true,
  className = '',
}) => {
  const lineName =
    typeof businessLine === 'object' && businessLine !== null
      ? businessLine.name
      : String(businessLine || '');

  let dotColor = '#64748B'; // Slate, for any other service

  const lower = lineName.toLowerCase();
  if (lower.includes('strategy')) {
    dotColor = 'var(--business-healthcare)';
  } else if (lower.includes('financial')) {
    dotColor = 'var(--business-financial)';
  } else if (lower.includes('operation')) {
    dotColor = 'var(--business-networking)';
  } else if (lower.includes('custom')) {
    dotColor = '#7C3AED'; // Distinct visible violet
  } else if (lower.includes('digital')) {
    dotColor = '#0284C7'; // Distinct visible sky blue
  }

  return (
    <div
      className={`flex items-center gap-2 min-w-0 max-w-full overflow-hidden ${className}`}
      title={lineName}
    >
      <span
        style={{ backgroundColor: dotColor }}
        className="w-2 h-2 rounded-full shrink-0"
        aria-hidden="true"
      />
      {showLabel && (
        <span
          style={{ color: 'var(--text)' }}
          className="text-xs font-normal truncate block"
          title={lineName}
        >
          {lineName}
        </span>
      )}
    </div>
  );
};

