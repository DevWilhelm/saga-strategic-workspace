import React from 'react';
import { STAGE_STYLES } from '../utils/stageStyles';
import { STAGE_LABELS, type OpportunityStage } from '../../../types/opportunity';

export const StageBadge: React.FC<{ stage: OpportunityStage }> = ({ stage }) => (
  <span
    className={`inline-flex items-center rounded-full px-2 py-0.5 text-[11px] font-semibold whitespace-nowrap ${STAGE_STYLES[stage].badge}`}
  >
    {STAGE_LABELS[stage]}
  </span>
);
