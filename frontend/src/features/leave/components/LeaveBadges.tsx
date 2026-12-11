import React from 'react';
import type { LeaveStatus, LeaveType } from '../../../types/leave';
import { LEAVE_STATUS_LABEL, LEAVE_STATUS_STYLE, LEAVE_TYPE_LABEL, LEAVE_TYPE_STYLE } from '../utils/leaveFormat';

const base = 'inline-flex items-center rounded-full px-2 py-0.5 text-xs font-semibold whitespace-nowrap';

export const LeaveTypeBadge: React.FC<{ type: LeaveType }> = ({ type }) => (
  <span className={`${base} ${LEAVE_TYPE_STYLE[type]}`}>{LEAVE_TYPE_LABEL[type]}</span>
);

export const LeaveStatusBadge: React.FC<{ status: LeaveStatus }> = ({ status }) => (
  <span className={`${base} ${LEAVE_STATUS_STYLE[status]}`}>{LEAVE_STATUS_LABEL[status]}</span>
);
