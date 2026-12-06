import { AbstractControl, ValidationErrors, ValidatorFn } from '@angular/forms';

export const PROMOTION_COEFFICIENT_MIN = 0.5;
export const PROMOTION_COEFFICIENT_MAX = 20;
const COEFFICIENT_SCALE_PATTERN = /^\d+(\.\d{1,2})?$/;

/** Validates that a text input is a non-blank string after trimming. */
export const nonBlankValidator: ValidatorFn = (
  control: AbstractControl
): ValidationErrors | null => {
  const value = control.value;
  if (typeof value !== 'string' || value.trim().length === 0) {
    return { required: true };
  }
  return null;
};

/** Validates that registrationDeadline is strictly after registrationOpeningDate. */
export const registrationDatesValidator: ValidatorFn = (
  group: AbstractControl
): ValidationErrors | null => {
  const opening = group.get('registrationOpeningDate')?.value;
  const deadline = group.get('registrationDeadline')?.value;
  if (!opening || !deadline) {
    return null;
  }
  return deadline > opening ? null : { registrationDateRange: true };
};

/** Validates registration dates and session start/end dates together. */
export const sessionDatesValidator: ValidatorFn = (
  group: AbstractControl
): ValidationErrors | null => {
  const opening = group.get('registrationOpeningDate')?.value;
  const deadline = group.get('registrationDeadline')?.value;
  const start = group.get('startDate')?.value;
  const end = group.get('endDate')?.value;

  const errors: ValidationErrors = {};

  if (opening && deadline && deadline <= opening) {
    errors['registrationDateRange'] = true;
  }
  if (start && end && end <= start) {
    errors['sessionDateRange'] = true;
  }
  if (deadline && start && deadline > start) {
    errors['registrationDeadlineAfterStart'] = true;
  }

  return Object.keys(errors).length > 0 ? errors : null;
};

/** Validates that minCapacity is less than or equal to capacity when both are provided. */
export const minCapacityValidator: ValidatorFn = (
  group: AbstractControl
): ValidationErrors | null => {
  const minRaw = group.get('minCapacity')?.value;
  const maxRaw = group.get('capacity')?.value;

  if (
    minRaw === null ||
    minRaw === undefined ||
    minRaw === '' ||
    maxRaw === null ||
    maxRaw === undefined ||
    maxRaw === ''
  ) {
    return null;
  }

  const minVal = Number(minRaw);
  const capVal = Number(maxRaw);
  if (!Number.isFinite(minVal) || !Number.isFinite(capVal)) {
    return null;
  }

  return minVal <= capVal ? null : { minCapacityExceedsCapacity: true };
};

/** Validates coefficient within [0.50, 20.00] and up to 2 decimals. */
export const coefficientValidator: ValidatorFn = (
  control: AbstractControl
): ValidationErrors | null => {
  const raw = control.value;
  if (raw === null || raw === undefined || raw === '') {
    return { required: true };
  }

  const numeric = typeof raw === 'number' ? raw : Number(String(raw).trim());
  if (!Number.isFinite(numeric)) {
    return { required: true };
  }

  if (numeric < PROMOTION_COEFFICIENT_MIN) {
    return { min: { min: PROMOTION_COEFFICIENT_MIN, actual: numeric } };
  }

  if (numeric > PROMOTION_COEFFICIENT_MAX) {
    return { max: { max: PROMOTION_COEFFICIENT_MAX, actual: numeric } };
  }

  if (!COEFFICIENT_SCALE_PATTERN.test(numeric.toString())) {
    return { precision: true };
  }

  return null;
};

/** Validates that theoryHours + practicalHours > 0 when both are valid numbers. */
export const promotionSubjectHoursValidator: ValidatorFn = (
  group: AbstractControl
): ValidationErrors | null => {
  const theoryRaw = group.get('theoryHours')?.value;
  const practicalRaw = group.get('practicalHours')?.value;

  if (
    theoryRaw === null ||
    theoryRaw === undefined ||
    theoryRaw === '' ||
    practicalRaw === null ||
    practicalRaw === undefined ||
    practicalRaw === ''
  ) {
    return null;
  }

  const theory = Number(theoryRaw);
  const practical = Number(practicalRaw);
  if (!Number.isFinite(theory) || !Number.isFinite(practical) || theory < 0 || practical < 0) {
    return null;
  }

  return theory + practical > 0 ? null : { totalHoursMustBePositive: true };
};

/** Computes clamped capacity fill percentage in [0, 100]. */
export function calculateCapacityPercentage(
  enrollmentCount?: number | null,
  capacity?: number | null
): number {
  if (!capacity || capacity <= 0) {
    return 0;
  }
  const count = Math.max(0, enrollmentCount ?? 0);
  return Math.min(100, Math.round((count / capacity) * 100));
}

const PROMOTION_ERROR_MESSAGES: Record<string, string> = {
  SESSION_PROMOTION_NAME_REQUIRED: 'Le nom de la session est obligatoire.',
  SESSION_PROMOTION_NAME_TOO_LONG: 'Le nom de la session ne doit pas dépasser 255 caractères.',
  SESSION_REGISTRATION_DEADLINE_MUST_BE_AFTER_OPENING_DATE:
    "La date limite d'inscription doit être postérieure à la date d'ouverture.",
  SESSION_END_DATE_MUST_BE_AFTER_START_DATE:
    'La date de fin doit être postérieure à la date de début.',
  SESSION_REGISTRATION_DEADLINE_MUST_BE_BEFORE_OR_EQUAL_START_DATE:
    "La date limite d'inscription doit être antérieure ou égale à la date de début.",
  SESSION_TRAINING_NOT_FOUND: 'La formation sélectionnée est introuvable.',
  SESSION_ACADEMIC_YEAR_NOT_FOUND: "L'année académique sélectionnée est introuvable.",
  SESSION_ACADEMIC_YEAR_MUST_BE_ACTIVE:
    "L'année académique doit être planifiée ou en période d'inscription.",
  SESSION_ACADEMIC_YEAR_IS_LOCKED:
    "L'année académique associée est verrouillée et interdit toute modification.",
  SESSION_ACADEMIC_YEAR_INVALID_LABEL_FORMAT:
    "Le libellé de l'année académique doit respecter le format AAAA-AAAA.",
  SESSION_TRAINING_MUST_BE_ACCREDITED: 'La formation sélectionnée doit être de type accréditée.',
  SESSION_TRAINING_TYPE_MUST_BE_ACCELERATED:
    'La formation sélectionnée doit être de type accélérée.',
  SESSION_TRAINING_TYPE_MUST_BE_CONTINUOUS:
    'La formation sélectionnée doit être de type continue.',
  SESSION_TRAINING_MUST_BE_ACTIVE: 'La formation sélectionnée doit être active.',
  SESSION_ACCREDITED_PROMOTION_ALREADY_EXISTS:
    'Une promotion homologuée existe déjà pour cette formation dans cette année académique.',
  SESSION_ACCREDITED_PROMOTION_NAME_ALREADY_EXISTS:
    'Une session avec ce nom existe déjà pour cette formation et cette année.',
  SESSION_PROMOTION_NAME_ALREADY_EXISTS: 'Une session avec ce nom existe déjà.',
  SESSION_PROMOTION_NOT_FOUND: 'La session demandée est introuvable.',
  SESSION_PROMOTION_CANNOT_BE_MODIFIED_IN_CURRENT_STATUS:
    'Cette session ne peut plus être modifiée dans son statut actuel.',
  SESSION_CANNOT_MODIFY_REGISTRATION_FEE_WITH_ENROLLMENTS:
    "Impossible de modifier les frais d'inscription lorsque des apprenants sont déjà inscrits.",
  SESSION_CANNOT_MODIFY_TUITION_FEE_WITH_ENROLLMENTS:
    'Impossible de modifier les frais de scolarité lorsque des apprenants sont déjà inscrits.',
  SESSION_CANNOT_MODIFY_FEES_WITH_ENROLLMENTS:
    'Impossible de modifier les tarifs lorsque des apprenants sont déjà inscrits.',
  SESSION_CAPACITY_LESS_THAN_ENROLLMENT_COUNT:
    "La capacité ne peut pas être inférieure au nombre d'inscrits actuel.",
  SESSION_MIN_CAPACITY_MUST_BE_POSITIVE: 'La capacité minimale doit être au moins égale à 1.',
  SESSION_MIN_CAPACITY_EXCEEDS_CAPACITY:
    'La capacité minimale ne peut pas dépasser la capacité maximale.',
  SESSION_CANNOT_MODIFY_MIN_CAPACITY_IN_CURRENT_STATUS:
    'La capacité minimale ne peut plus être modifiée une fois la session démarrée.',
  SESSION_CANNOT_MODIFY_START_DATE_IN_CURRENT_STATUS:
    'La date de début ne peut plus être modifiée une fois la session démarrée.',
  SESSION_CANNOT_MODIFY_REGISTRATION_OPENING_DATE_WITH_ENROLLMENTS:
    "La date d'ouverture des inscriptions ne peut plus être modifiée lorsque des apprenants sont déjà inscrits.",
  SESSION_CANNOT_MODIFY_REGISTRATION_DATES_IN_CURRENT_STATUS:
    "Les dates d'inscription ne peuvent plus être modifiées une fois la session démarrée.",
  SESSION_INVALID_STATUS_TRANSITION: 'Cette transition de statut est interdite.',
  SESSION_CANCELLATION_REASON_REQUIRED: "Le motif d'annulation est obligatoire.",
  SESSION_CANCELLATION_REASON_TOO_LONG:
    "Le motif d'annulation ne doit pas dépasser 500 caractères.",
  SESSION_PROMOTION_CANNOT_CANCEL_WITH_ENROLLMENTS:
    'Impossible d’annuler une session ayant déjà des inscriptions actives.',
  SESSION_PROMOTION_CANNOT_CANCEL_WITH_ACTIVE_CLASSES:
    'Impossible d’annuler une session rattachée à des classes non archivées.',
  SESSION_STATUS_EXCEEDS_ACADEMIC_YEAR_STATUS:
    "Le statut de la session ne peut pas dépasser celui de son année académique.",
  SESSION_PROMOTION_REQUIRES_ENROLLMENTS_BEFORE_START:
    'Impossible de démarrer la session : au moins un apprenant inscrit est requis.',
  SESSION_PROMOTION_REQUIRES_SUBJECTS_BEFORE_START:
    'Impossible de démarrer la session : au moins une matière doit y être affectée.',
  SESSION_PROMOTION_STATUS_FORBIDS_SUBJECT_ADDITION:
    'Le statut actuel de la session interdit l’ajout de matières.',
  SESSION_PROMOTION_STATUS_FORBIDS_SUBJECT_DELETION:
    'La suppression de matière n’est autorisée que lorsque la session est planifiée ou en période d’inscription.',
  SESSION_PROMOTION_SUBJECT_HAS_ASSESSMENTS:
    'Impossible de retirer cette matière : des évaluations y sont déjà rattachées.',
  SESSION_SUBJECT_NOT_FOUND: 'La matière sélectionnée est introuvable.',
  SESSION_SUBJECT_MUST_BE_ACTIVE: 'La matière sélectionnée doit être active.',
  SESSION_SUBJECT_TRAINING_MISMATCH:
    'Cette matière n’appartient pas à la formation de la session.',
  SESSION_ACADEMIC_PERIOD_REQUIRED_FOR_ACCREDITED:
    'La période académique est obligatoire pour une session accréditée.',
  SESSION_ACADEMIC_PERIOD_NOT_FOUND: 'La période académique est introuvable.',
  SESSION_ACADEMIC_PERIOD_IS_LOCKED:
    'La période académique sélectionnée est verrouillée et interdit toute modification.',
  SESSION_PERIOD_DOES_NOT_BELONG_TO_PROMOTION_YEAR:
    "La période sélectionnée n'appartient pas à l'année académique de la session.",
  SESSION_ACADEMIC_PERIOD_FORBIDDEN_FOR_PROMOTION_TYPE:
    'Aucune période académique ne doit être fournie pour ce type de session.',
  SESSION_SUBJECT_ALREADY_ASSIGNED: 'Cette matière est déjà affectée à ce programme.',
  SESSION_COEFFICIENT_REQUIRED: 'Le coefficient est obligatoire.',
  SESSION_COEFFICIENT_MIN_VALUE: 'Le coefficient doit être au moins égal à 0,50.',
  SESSION_COEFFICIENT_MAX_VALUE: 'Le coefficient ne peut pas dépasser 20,00.',
  SESSION_COEFFICIENT_INVALID_PRECISION:
    'Le coefficient doit comporter au maximum 2 décimales.',
  SESSION_THEORY_HOURS_REQUIRED: 'Le volume horaire théorique est obligatoire.',
  SESSION_THEORY_HOURS_INVALID: 'Le volume horaire théorique doit être supérieur ou égal à 0.',
  SESSION_THEORY_HOURS_EXCEEDS_MAX:
    'Le volume horaire théorique ne peut pas dépasser 1000 heures.',
  SESSION_PRACTICAL_HOURS_REQUIRED: 'Le volume horaire pratique est obligatoire.',
  SESSION_PRACTICAL_HOURS_INVALID: 'Le volume horaire pratique doit être supérieur ou égal à 0.',
  SESSION_PRACTICAL_HOURS_EXCEEDS_MAX:
    'Le volume horaire pratique ne peut pas dépasser 1000 heures.',
  SESSION_TOTAL_HOURS_MUST_BE_GREATER_THAN_ZERO:
    'Le volume horaire total (théorie + TP) doit être supérieur à 0 heure.',
  ENTITY_ALREADY_EXISTS: 'Cette ressource existe déjà.'
};

interface BackendErrorShape {
  message?: string;
  errorCode?: string;
  errors?: Array<{ field?: string; message?: string }>;
}

/** Translates backend ApiResponse error keys/details into user-friendly French messages. */
export function translatePromotionError(err: unknown, fallback: string): string {
  const errObj = err as { error?: BackendErrorShape } | BackendErrorShape | null | undefined;
  const body: BackendErrorShape | undefined =
    errObj && 'error' in errObj && errObj.error ? errObj.error : (errObj as BackendErrorShape);

  if (!body) {
    return fallback;
  }

  if (Array.isArray(body.errors) && body.errors.length > 0) {
    const firstKey = body.errors[0]?.message;
    if (firstKey && PROMOTION_ERROR_MESSAGES[firstKey]) {
      return PROMOTION_ERROR_MESSAGES[firstKey];
    }
    if (firstKey) {
      return firstKey;
    }
  }

  if (body.message && PROMOTION_ERROR_MESSAGES[body.message]) {
    return PROMOTION_ERROR_MESSAGES[body.message];
  }

  if (body.errorCode && PROMOTION_ERROR_MESSAGES[body.errorCode]) {
    return PROMOTION_ERROR_MESSAGES[body.errorCode];
  }

  return body.message || fallback;
}
