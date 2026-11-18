import React, { useState } from 'react';
import { AlertCircle, AlertTriangle } from 'lucide-react';
import { Modal } from '../../../components/common/Modal';
import { Button } from '../../../components/common/Button';
import { FieldShell } from '../../../components/common/FormField';
import { fieldClass } from '../../../components/common/fieldClass';
import { StageBadge } from './StageBadge';
import { getApiErrorInfo } from '../../../api/errors';
import { useAuth } from '../../../context/AuthContext';
import { canManageOpportunity } from '../../../lib/permissions';
import { useUserOptions } from '../../users/hooks/useUsers';
import { useBusinessLineOptions } from '../../business-lines/hooks/useBusinessLineOptions';
import { useContactOptions } from '../../follow-ups/hooks/useFollowUps';
import { useCreateOpportunity, useStageHistory, useUpdateOpportunity } from '../hooks/usePipeline';
import { faCommission, formatMoney } from '../utils/pipelineMath';
import { addDaysISO, formatISODate, isISODate, todayISO } from '../../../utils/dates';
import {
  LOST_REASON_LABELS,
  OPPORTUNITY_NAME_MAX,
  OPPORTUNITY_NOTE_MAX,
  FA_STAGES,
  STAGE_LABELS,
  isOpenStage,
  stageProbability,
  type Opportunity,
  type OpportunityStage,
  type PipelineKind,
} from '../../../types/opportunity';

export interface FixedContact {
  id: string;
  name: string;
  companyName: string | null;
}

interface OpportunityFormModalProps {
  // Edit this deal, or create a new one when null.
  deal: Opportunity | null;
  // Create from a contact page: the contact is fixed.
  fixedContact?: FixedContact;
  // Which pipeline a new deal goes in. An existing deal stays in its own.
  pipeline?: PipelineKind;
  onClose: () => void;
  onSaved: (deal: Opportunity, mode: 'created' | 'updated') => void;
}

const FIELDS = ['contactId', 'businessLineId', 'name', 'projectValue', 'projectFee', 'commissionPercent', 'estimatedValue', 'expectedCloseDate', 'probability', 'ownerId', 'note'] as const;
type Field = (typeof FIELDS)[number];
type FieldErrors = Partial<Record<Field, string>>;

interface FormValues {
  contactId: string;
  businessLineId: string;
  name: string;
  startStage: OpportunityStage;
  projectValue: string;
  projectFee: string;
  commissionPercent: string;
  estimatedValue: string;
  expectedCloseDate: string;
  probability: string;
  ownerId: string;
  note: string;
}

const optionalNumber = (text: string) => (text.trim() === '' ? null : Number(text));

const validate = (v: FormValues, lockedToNote: boolean, isFa: boolean): FieldErrors => {
  const errors: FieldErrors = {};
  if (v.note.trim().length > OPPORTUNITY_NOTE_MAX) errors.note = `Keep the note to ${OPPORTUNITY_NOTE_MAX} characters or fewer.`;
  if (lockedToNote) return errors;
  if (!v.contactId) errors.contactId = isFa ? 'Choose a contact.' : 'Choose an interviewed contact.';
  if (!isFa && !v.businessLineId) errors.businessLineId = 'Choose the service they would buy.';
  if (v.name.trim().length > OPPORTUNITY_NAME_MAX) errors.name = `Keep the name to ${OPPORTUNITY_NAME_MAX} characters or fewer.`;
  if (isFa) {
    // Everything about the money is optional: an early deal may be just a contact.
    const projectValue = optionalNumber(v.projectValue);
    if (projectValue != null && !(projectValue > 0)) errors.projectValue = 'Enter a project value above zero, or leave it empty.';
    const fee = optionalNumber(v.projectFee);
    if (fee != null && !(fee > 0)) errors.projectFee = 'Enter a project fee above zero, or leave it empty.';
    const share = optionalNumber(v.commissionPercent);
    if (share != null && !(share > 0 && share <= 100)) errors.commissionPercent = 'Enter a share from 0 to 100, or leave it empty.';
    if (v.expectedCloseDate && !isISODate(v.expectedCloseDate)) errors.expectedCloseDate = 'Choose a valid date, or leave it empty.';
  } else {
    const value = Number(v.estimatedValue);
    if (!v.estimatedValue || !Number.isFinite(value) || value <= 0) errors.estimatedValue = 'Enter an estimated value above zero.';
    if (!isISODate(v.expectedCloseDate)) errors.expectedCloseDate = 'Choose when you expect it to close.';
  }
  if (v.probability) {
    const p = Number(v.probability);
    if (!Number.isInteger(p) || p < 0 || p > 100) errors.probability = 'Enter a whole number from 0 to 100, or leave it empty.';
  }
  if (!v.ownerId) errors.ownerId = 'Choose an owner.';
  return errors;
};

export const OpportunityFormModal: React.FC<OpportunityFormModalProps> = ({ deal, fixedContact, pipeline = 'GENERAL', onClose, onSaved }) => {
  const isEdit = !!deal;
  const isFa = (deal?.pipeline ?? pipeline) === 'FA';
  const locked = !!deal && !isOpenStage(deal.stage); // Won/Lost: only the note changes
  const { user, role } = useAuth();
  const canAssign = role === 'SUPER_ADMIN' || role === 'ADMIN';
  const [values, setValues] = useState<FormValues>({
    contactId: deal?.contactId ?? fixedContact?.id ?? '',
    businessLineId: deal?.businessLineId ?? '',
    name: deal?.name ?? '',
    startStage: 'OUTREACH',
    projectValue: deal?.projectValue != null ? String(deal.projectValue) : '',
    projectFee: deal?.projectFee != null ? String(deal.projectFee) : '',
    commissionPercent: deal?.commissionPercent != null ? String(deal.commissionPercent) : '',
    estimatedValue: deal ? String(deal.estimatedValue) : '',
    expectedCloseDate: deal ? (deal.expectedCloseDate ?? '') : isFa ? '' : addDaysISO(todayISO(), 60),
    probability: deal?.probability != null ? String(deal.probability) : '',
    ownerId: deal?.ownerId ?? '',
    note: deal?.note ?? '',
  });
  const [fieldErrors, setFieldErrors] = useState<FieldErrors>({});
  const [formError, setFormError] = useState<string | null>(null);
  const [duplicateWarning, setDuplicateWarning] = useState<string | null>(null);

  const contacts = useContactOptions();
  const services = useBusinessLineOptions();
  const owners = useUserOptions();
  const history = useStageHistory(deal?.id);
  const create = useCreateOpportunity();
  const update = useUpdateOpportunity();
  const saving = create.isPending || update.isPending;

  const set = (field: keyof FormValues) => (
    e: React.ChangeEvent<HTMLInputElement | HTMLSelectElement | HTMLTextAreaElement>
  ) => {
    setValues((prev) => ({ ...prev, [field]: e.target.value }));
    if (field === 'businessLineId' || field === 'contactId') setDuplicateWarning(null);
  };

  // Open contacts on active accounts this user may add deals for: interviewed ones,
  // or any in the FA Pipeline.
  const eligibleContacts = (contacts.data ?? []).filter(
    (c) => c.companyStatus !== 'INACTIVE' && (isFa || c.stage === 'INTERVIEWED') && canManageOpportunity({ ownerId: c.ownerId, ownerManagerId: c.ownerManagerId }, user)
  );
  const selectedContact = (contacts.data ?? []).find((c) => c.id === values.contactId);
  // A new deal goes to the contact's owner unless an Admin picks someone else.
  const ownerId = values.ownerId || deal?.ownerId || selectedContact?.ownerId || user?.id || '';

  const valueNumber = Number(values.estimatedValue);
  const stageForChance = deal?.stage ?? (isFa ? values.startStage : 'QUALIFIED');
  const chancePipeline: PipelineKind = isFa ? 'FA' : 'GENERAL';
  const previewCommission = faCommission(optionalNumber(values.projectFee), optionalNumber(values.commissionPercent));
  // Financial / M&A deals belong in the FA Pipeline, so it isn't offered here.
  const serviceOptions = (services.data ?? []).filter((s) => !s.usesFaPipeline);

  const applyServerErrors = (error: Error) => {
    const apiError = getApiErrorInfo(error);
    if (apiError.status === 409) {
      setDuplicateWarning(apiError.message);
      return;
    }
    const serverErrors: FieldErrors = {};
    apiError.fieldErrors.forEach((detail) => {
      const field = FIELDS.find((f) => f === detail.field);
      if (field) serverErrors[field] = detail.message;
    });
    setFieldErrors(serverErrors);
    if (!FIELDS.some((f) => serverErrors[f])) setFormError(apiError.message);
  };

  const submit = (allowDuplicate = false) => {
    setFormError(null);
    const errors = validate({ ...values, ownerId }, locked, isFa);
    setFieldErrors(errors);
    if (FIELDS.some((f) => errors[f])) return;

    const note = values.note.trim() || null;
    const faFields = {
      name: values.name.trim() || null,
      projectValue: optionalNumber(values.projectValue),
      projectFee: optionalNumber(values.projectFee),
      commissionPercent: optionalNumber(values.commissionPercent),
      expectedCloseDate: values.expectedCloseDate || null,
      probability: values.probability ? Number(values.probability) : null,
      ownerId,
      note,
    };
    if (deal) {
      update.mutate(
        {
          id: deal.id,
          input: locked
            ? { note }
            : isFa
              ? faFields
              : {
                businessLineId: values.businessLineId,
                name: values.name.trim() || null,
                estimatedValue: valueNumber,
                expectedCloseDate: values.expectedCloseDate,
                probability: values.probability ? Number(values.probability) : null,
                ownerId,
                note,
              },
        },
        { onSuccess: (saved) => onSaved(saved, 'updated'), onError: applyServerErrors }
      );
      return;
    }
    create.mutate(
      isFa
        ? { contactId: values.contactId, pipeline: 'FA', stage: values.startStage, ...faFields, allowDuplicate }
        : {
        contactId: values.contactId,
        businessLineId: values.businessLineId,
        name: values.name.trim() || null,
        estimatedValue: valueNumber,
        expectedCloseDate: values.expectedCloseDate,
        probability: values.probability ? Number(values.probability) : null,
        ownerId,
        note,
        allowDuplicate,
      },
      { onSuccess: (saved) => onSaved(saved, 'created'), onError: applyServerErrors }
    );
  };

  const contactLabel = deal
    ? `${deal.contactName} · ${deal.accountName}`
    : fixedContact
      ? `${fixedContact.name}${fixedContact.companyName ? ` · ${fixedContact.companyName}` : ''}`
      : null;

  return (
    <Modal
      open
      title={isEdit ? (locked ? 'Deal details' : 'Edit deal') : isFa ? 'Add FA deal' : 'Add deal to pipeline'}
      description={
        isEdit
          ? deal.name
          : isFa
            ? 'A contact is enough to start. Add the project, fee and share when you know them.'
            : 'A deal is one service you are selling to an account, through an interviewed contact. It starts in Qualified.'
      }
      onClose={onClose}
      busy={saving}
    >
      <form
        onSubmit={(e) => {
          e.preventDefault();
          submit();
        }}
        noValidate
        className="space-y-4"
      >
        <div className="max-h-[62vh] space-y-4 overflow-y-auto pr-1">
          {formError && (
            <div
              role="alert"
              className="flex items-start gap-2 rounded-lg bg-[var(--status-overdue-bg)] px-3 py-2.5 text-sm text-[var(--status-overdue-text)]"
            >
              <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
              <span>{formError}</span>
            </div>
          )}

          {locked && deal && (
            <div className="space-y-1 rounded-lg bg-[var(--background)] px-3 py-2.5 text-sm text-[var(--text)]">
              <div className="flex items-center gap-2">
                <StageBadge stage={deal.stage} />
                <span className="font-semibold tabular-nums">{formatMoney(deal.value)}</span>
              </div>
              {isFa && deal.projectFee != null && deal.commissionPercent != null && (
                <p className="text-xs text-[var(--text-secondary)] tabular-nums">
                  Fee {formatMoney(deal.projectFee)} × {deal.commissionPercent}%
                </p>
              )}
              <p className="text-xs text-[var(--text-secondary)]">
                {deal.stage === 'WON' ? 'Signed' : 'Lost'} {formatISODate(deal.closedDate)}
                {deal.lostReason && ` · ${LOST_REASON_LABELS[deal.lostReason]}`} · {deal.businessLineName} · {deal.ownerName}
              </p>
              <p className="text-xs text-[var(--text-secondary)]">Won and lost deals are locked. You can still update the note.</p>
            </div>
          )}

          {!locked && (
            <>
              <FieldShell
                label="Contact"
                required
                hint={
                  contactLabel
                    ? 'A deal stays with its contact.'
                    : isFa
                      ? 'Open contacts you manage, on active accounts, are listed.'
                      : 'Only interviewed contacts you manage, on active accounts, are listed.'
                }
                error={fieldErrors.contactId}
              >
                {({ inputId, describedBy, invalid }) =>
                  contactLabel ? (
                    <input id={inputId} value={contactLabel} disabled aria-describedby={describedBy} className={`${fieldClass(false)} opacity-70`} />
                  ) : (
                    <select
                      id={inputId}
                      value={values.contactId}
                      onChange={set('contactId')}
                      disabled={contacts.isLoading}
                      aria-invalid={invalid}
                      aria-describedby={describedBy}
                      aria-required
                      className={`${fieldClass(invalid)} cursor-pointer`}
                    >
                      <option value="">{contacts.isLoading ? 'Loading contacts…' : isFa ? 'Choose a contact' : 'Choose an interviewed contact'}</option>
                      {eligibleContacts.map((c) => (
                        <option key={c.id} value={c.id}>
                          {c.companyName ? `${c.name} · ${c.companyName}` : c.name}
                        </option>
                      ))}
                    </select>
                  )
                }
              </FieldShell>

              {!isFa && (
              <FieldShell label="Service" required error={fieldErrors.businessLineId}>
                {({ inputId, describedBy, invalid }) => (
                  <select
                    id={inputId}
                    value={values.businessLineId}
                    onChange={set('businessLineId')}
                    disabled={services.isLoading}
                    aria-invalid={invalid}
                    aria-describedby={describedBy}
                    aria-required
                    className={`${fieldClass(invalid)} cursor-pointer`}
                  >
                    <option value="">{services.isLoading ? 'Loading services…' : 'Choose a service'}</option>
                    {serviceOptions.map((s) => (
                      <option key={s.id} value={s.id}>
                        {s.name}
                      </option>
                    ))}
                    {deal && !serviceOptions.some((s) => s.id === deal.businessLineId) && (
                      <option value={deal.businessLineId}>{deal.businessLineName}</option>
                    )}
                  </select>
                )}
              </FieldShell>
              )}

              {duplicateWarning && (
                <div
                  role="alert"
                  className="space-y-2 rounded-lg bg-[var(--status-warning-bg)] px-3 py-2.5 text-sm text-[var(--status-warning-text)]"
                >
                  <p className="flex items-start gap-2">
                    <AlertTriangle className="mt-0.5 h-4 w-4 shrink-0" />
                    <span>{duplicateWarning} Add another one anyway?</span>
                  </p>
                  <Button variant="secondary" onClick={() => submit(true)} loading={create.isPending} className="text-xs">
                    Yes, add a second deal
                  </Button>
                </div>
              )}

              <FieldShell
                label="Deal name"
                hint={isFa ? 'Optional. For example, “Siam Care – Clinic Acquisition”.' : 'Optional. Leave empty to use “Account – Service”.'}
                error={fieldErrors.name}
                count={{ value: values.name.trim().length, max: OPPORTUNITY_NAME_MAX }}
              >
                {({ inputId, describedBy, invalid }) => (
                  <input
                    id={inputId}
                    type="text"
                    value={values.name}
                    onChange={set('name')}
                    aria-invalid={invalid}
                    aria-describedby={describedBy}
                    className={fieldClass(invalid)}
                  />
                )}
              </FieldShell>

              <div className="grid gap-4 sm:grid-cols-2">
                {isFa ? (
                  <>
                    {!isEdit && (
                      <FieldShell label="Start at">
                        {({ inputId, describedBy }) => (
                          <select
                            id={inputId}
                            value={values.startStage}
                            onChange={set('startStage')}
                            aria-describedby={describedBy}
                            className={`${fieldClass(false)} cursor-pointer`}
                          >
                            {FA_STAGES.filter(isOpenStage).map((s) => (
                              <option key={s} value={s}>
                                {STAGE_LABELS[s]}
                              </option>
                            ))}
                          </select>
                        )}
                      </FieldShell>
                    )}
                    <FieldShell label="Project value (USD)" hint="For information. Not counted as income." error={fieldErrors.projectValue}>
                      {({ inputId, describedBy, invalid }) => (
                        <input
                          id={inputId}
                          type="number"
                          inputMode="decimal"
                          min={0}
                          step="any"
                          value={values.projectValue}
                          onChange={set('projectValue')}
                          placeholder="e.g. 5000000"
                          aria-invalid={invalid}
                          aria-describedby={describedBy}
                          className={fieldClass(invalid)}
                        />
                      )}
                    </FieldShell>
                    <FieldShell label="Project fee (USD)" error={fieldErrors.projectFee}>
                      {({ inputId, describedBy, invalid }) => (
                        <input
                          id={inputId}
                          type="number"
                          inputMode="decimal"
                          min={0}
                          step="any"
                          value={values.projectFee}
                          onChange={set('projectFee')}
                          placeholder="e.g. 100000"
                          aria-invalid={invalid}
                          aria-describedby={describedBy}
                          className={fieldClass(invalid)}
                        />
                      )}
                    </FieldShell>
                    <FieldShell
                      label="SAGASIA share (%)"
                      hint={previewCommission != null ? `Commission: ${formatMoney(previewCommission)}.` : 'Not priced yet.'}
                      error={fieldErrors.commissionPercent}
                    >
                      {({ inputId, describedBy, invalid }) => (
                        <input
                          id={inputId}
                          type="number"
                          inputMode="decimal"
                          min={0}
                          max={100}
                          step="any"
                          value={values.commissionPercent}
                          onChange={set('commissionPercent')}
                          placeholder="e.g. 20"
                          aria-invalid={invalid}
                          aria-describedby={describedBy}
                          className={fieldClass(invalid)}
                        />
                      )}
                    </FieldShell>
                  </>
                ) : (
                  <FieldShell label="Estimated value (USD)" required error={fieldErrors.estimatedValue}>
                    {({ inputId, describedBy, invalid }) => (
                      <input
                        id={inputId}
                        type="number"
                        inputMode="decimal"
                        min={0}
                        step="any"
                        value={values.estimatedValue}
                        onChange={set('estimatedValue')}
                        placeholder="e.g. 45000"
                        aria-invalid={invalid}
                        aria-describedby={describedBy}
                        aria-required
                        className={fieldClass(invalid)}
                      />
                    )}
                  </FieldShell>
                )}

                <FieldShell label="Expected close date" required={!isFa} error={fieldErrors.expectedCloseDate}>
                  {({ inputId, describedBy, invalid }) => (
                    <input
                      id={inputId}
                      type="date"
                      value={values.expectedCloseDate}
                      onChange={set('expectedCloseDate')}
                      aria-invalid={invalid}
                      aria-describedby={describedBy}
                      aria-required={!isFa}
                      className={fieldClass(invalid)}
                    />
                  )}
                </FieldShell>

                <FieldShell
                  label="Chance of winning (%)"
                  hint={`Optional. Empty uses the ${STAGE_LABELS[stageForChance]} default, ${stageProbability(chancePipeline, stageForChance)}%.`}
                  error={fieldErrors.probability}
                >
                  {({ inputId, describedBy, invalid }) => (
                    <input
                      id={inputId}
                      type="number"
                      inputMode="numeric"
                      min={0}
                      max={100}
                      value={values.probability}
                      onChange={set('probability')}
                      placeholder={String(stageProbability(chancePipeline, stageForChance))}
                      aria-invalid={invalid}
                      aria-describedby={describedBy}
                      className={fieldClass(invalid)}
                    />
                  )}
                </FieldShell>

                <FieldShell
                  label="Owner"
                  required
                  hint={canAssign ? 'Defaults to the contact’s owner.' : 'The contact’s owner owns the deal.'}
                  error={fieldErrors.ownerId}
                >
                  {({ inputId, describedBy, invalid }) => (
                    <select
                      id={inputId}
                      value={ownerId}
                      onChange={set('ownerId')}
                      disabled={!canAssign || owners.isLoading}
                      aria-invalid={invalid}
                      aria-describedby={describedBy}
                      aria-required
                      className={`${fieldClass(invalid)} cursor-pointer disabled:cursor-not-allowed disabled:opacity-70`}
                    >
                      <option value="">Choose an owner</option>
                      {(owners.data ?? []).map((o) => (
                        <option key={o.id} value={o.id}>
                          {o.name}
                        </option>
                      ))}
                      {deal && !(owners.data ?? []).some((o) => o.id === deal.ownerId) && (
                        <option value={deal.ownerId}>{deal.ownerName}</option>
                      )}
                    </select>
                  )}
                </FieldShell>
              </div>
            </>
          )}

          <FieldShell
            label="Note"
            hint="Optional. What the client needs, who decides, anything the next person should know."
            error={fieldErrors.note}
            count={{ value: values.note.trim().length, max: OPPORTUNITY_NOTE_MAX }}
          >
            {({ inputId, describedBy, invalid }) => (
              <textarea
                id={inputId}
                rows={3}
                value={values.note}
                onChange={set('note')}
                aria-invalid={invalid}
                aria-describedby={describedBy}
                className={`${fieldClass(invalid)} resize-y`}
              />
            )}
          </FieldShell>

          {isEdit && (
            <section aria-labelledby="deal-history-heading" className="space-y-2">
              <h3 id="deal-history-heading" className="text-sm font-semibold text-[var(--text)]">
                Stage history
              </h3>
              {history.isLoading ? (
                <p className="text-xs text-[var(--text-secondary)]">Loading history…</p>
              ) : (
                <ol className="space-y-1.5 border-l-2 border-[var(--border)] pl-3">
                  {(history.data ?? []).map((h) => (
                    <li key={h.id} className="text-xs text-[var(--text-secondary)]">
                      <span className="font-semibold text-[var(--text)]">
                        {h.fromStage ? `${STAGE_LABELS[h.fromStage]} → ${STAGE_LABELS[h.toStage]}` : `Added in ${STAGE_LABELS[h.toStage]}`}
                      </span>
                      {' · '}
                      {formatISODate(h.changedDate.slice(0, 10))} · {h.changedByName}
                      {h.note && <span className="block">“{h.note}”</span>}
                    </li>
                  ))}
                </ol>
              )}
            </section>
          )}
        </div>

        <div className="flex flex-col-reverse gap-2 border-t border-[var(--border)] pt-4 sm:flex-row sm:justify-end">
          <Button variant="secondary" onClick={onClose} disabled={saving}>
            Cancel
          </Button>
          <Button type="submit" loading={saving}>
            {isEdit ? 'Save changes' : isFa ? 'Add FA deal' : 'Add to pipeline'}
          </Button>
        </div>
      </form>
    </Modal>
  );
};
