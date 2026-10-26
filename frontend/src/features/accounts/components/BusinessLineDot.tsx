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

  let dotColor = 'var(--business-healthcare)';

  if (lineName === 'Financial Advisory') {
    dotColor = 'var(--business-financial)';
  } else if (lineName === 'Networking & Partnerships') {
    dotColor = 'var(--business-networking)';
  } else if (lineName.toLowerCase().includes('equity') || lineName.toLowerCase().includes('fund')) {
    dotColor = 'var(--primary)';
  } else if (lineName.toLowerCase().includes('tech') || lineName.toLowerCase().includes('digital')) {
    dotColor = 'var(--business-networking)';
  }

  return (
    <span className={`inline-flex items-center gap-2 whitespace-nowrap ${className}`}>
      <span
        style={{ backgroundColor: dotColor }}
        className="w-2.5 h-2.5 rounded-full shrink-0"
        title={lineName}
      />
      {showLabel && (
        <span style={{ color: 'var(--text)' }} className="text-sm font-normal">
          {lineName}
        </span>
      )}
    </span>
  );
};

