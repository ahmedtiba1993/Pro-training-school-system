package com.tiba.pts.modules.trainingsession.service;

import com.tiba.pts.core.exception.BusinessValidationException;
import com.tiba.pts.core.exception.EntityAlreadyExistsException;
import com.tiba.pts.core.exception.ResourceNotFoundException;
import com.tiba.pts.modules.academicyear.domain.entity.AcademicYear;
import com.tiba.pts.modules.academicyear.domain.entity.Period;
import com.tiba.pts.modules.academicyear.domain.enums.YearStatus;
import com.tiba.pts.modules.academicyear.domain.event.BeforePeriodDeleteEvent;
import com.tiba.pts.modules.academicyear.repository.PeriodRepository;
import com.tiba.pts.modules.examscheduling.domain.entity.ExamTimetable;
import com.tiba.pts.modules.examscheduling.repository.ExamTimetableRepository;
import com.tiba.pts.modules.grading.repository.AssessmentRepository;
import com.tiba.pts.modules.subject.domain.entity.Subject;
import com.tiba.pts.modules.subject.domain.enums.SubjectStatus;
import com.tiba.pts.modules.subject.repository.SubjectRepository;
import com.tiba.pts.modules.trainingsession.domain.entity.*;
import com.tiba.pts.modules.trainingsession.domain.enums.PromotionStatus;
import com.tiba.pts.modules.trainingsession.dto.request.PromotionSubjectRequest;
import com.tiba.pts.modules.trainingsession.dto.response.PromotionStatsResponse;
import com.tiba.pts.modules.trainingsession.dto.response.PromotionSubjectResponse;
import com.tiba.pts.modules.trainingsession.mapper.PromotionSubjectMapper;
import com.tiba.pts.modules.trainingsession.mapper.TrainingLabelMapper;
import com.tiba.pts.modules.trainingsession.repository.PromotionRepository;
import com.tiba.pts.modules.trainingsession.repository.PromotionSubjectRepository;
import com.tiba.pts.modules.trainingsession.repository.projection.PromotionStatsSummaryProjection;
import lombok.RequiredArgsConstructor;
import org.hibernate.Hibernate;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
@RequiredArgsConstructor
public class PromotionSubjectService {

  private final PromotionSubjectRepository promotionSubjectRepository;
  private final PromotionRepository promotionRepository;
  private final SubjectRepository subjectRepository;
  private final PeriodRepository periodRepository;
  private final ExamTimetableRepository examTimetableRepository;
  private final AssessmentRepository assessmentRepository;
  private final PromotionSubjectMapper promotionSubjectMapper;
  private final TrainingLabelMapper trainingLabelMapper;

  @Transactional
  public Long create(PromotionSubjectRequest request) {
    Promotion promotion =
        promotionRepository
            .findById(request.promotionId())
            .orElseThrow(() -> new ResourceNotFoundException("SESSION_PROMOTION_NOT_FOUND"));

    if (promotion.getStatus() != PromotionStatus.PLANNED
        && promotion.getStatus() != PromotionStatus.ENROLLMENT) {
      throw new BusinessValidationException("SESSION_PROMOTION_STATUS_FORBIDS_SUBJECT_ADDITION");
    }

    Subject subject =
        subjectRepository
            .findById(request.subjectId())
            .orElseThrow(() -> new ResourceNotFoundException("SESSION_SUBJECT_NOT_FOUND"));

    if (subject.getStatus() != SubjectStatus.ACTIVE) {
      throw new BusinessValidationException("SESSION_SUBJECT_MUST_BE_ACTIVE");
    }

    if (!subject.getTraining().getId().equals(promotion.getTraining().getId())) {
      throw new BusinessValidationException("SESSION_SUBJECT_TRAINING_MISMATCH");
    }

    Promotion unproxiedPromotion = (Promotion) Hibernate.unproxy(promotion);
    Period academicPeriod = null;

    if (unproxiedPromotion instanceof AccreditedPromotion accreditedPromotion) {
      AcademicYear academicYear = accreditedPromotion.getAcademicYear();
      if (academicYear == null
          || (academicYear.getStatus() != YearStatus.PLANNED
              && academicYear.getStatus() != YearStatus.ENROLLMENT)) {
        throw new BusinessValidationException("SESSION_ACADEMIC_YEAR_MUST_BE_ACTIVE");
      }

      if (Boolean.TRUE.equals(academicYear.getIsLocked())) {
        throw new BusinessValidationException("SESSION_ACADEMIC_YEAR_IS_LOCKED");
      }

      if (request.academicPeriodId() == null) {
        throw new BusinessValidationException("SESSION_ACADEMIC_PERIOD_REQUIRED_FOR_ACCREDITED");
      }

      academicPeriod =
          periodRepository
              .findById(request.academicPeriodId())
              .orElseThrow(() -> new ResourceNotFoundException("SESSION_ACADEMIC_PERIOD_NOT_FOUND"));

      if (!academicPeriod.getAcademicYear().getId().equals(academicYear.getId())) {
        throw new BusinessValidationException("SESSION_PERIOD_DOES_NOT_BELONG_TO_PROMOTION_YEAR");
      }

      if (Boolean.TRUE.equals(academicPeriod.getIsLocked())) {
        throw new BusinessValidationException("SESSION_ACADEMIC_PERIOD_IS_LOCKED");
      }
    } else if (unproxiedPromotion instanceof AcceleratedPromotion
        || unproxiedPromotion instanceof ContinuousPromotion) {
      if (request.academicPeriodId() != null) {
        throw new BusinessValidationException("SESSION_ACADEMIC_PERIOD_FORBIDDEN_FOR_PROMOTION_TYPE");
      }
    } else {
      throw new BusinessValidationException("SESSION_UNSUPPORTED_PROMOTION_TYPE");
    }

    boolean alreadyAssigned =
        academicPeriod != null
            ? promotionSubjectRepository.existsByPromotionIdAndSubjectIdAndAcademicPeriodId(
                unproxiedPromotion.getId(), subject.getId(), academicPeriod.getId())
            : promotionSubjectRepository.existsByPromotionIdAndSubjectIdAndAcademicPeriodIsNull(
                unproxiedPromotion.getId(), subject.getId());

    if (alreadyAssigned) {
      throw new EntityAlreadyExistsException("SESSION_SUBJECT_ALREADY_ASSIGNED");
    }

    int totalHours = request.theoryHours() + request.practicalHours();

    PromotionSubject promotionSubject =
        PromotionSubject.builder()
            .promotion(unproxiedPromotion)
            .subject(subject)
            .academicPeriod(academicPeriod)
            .coefficient(request.coefficient())
            .theoryHours(request.theoryHours())
            .practicalHours(request.practicalHours())
            .totalHours(totalHours)
            .build();

    return promotionSubjectRepository.save(promotionSubject).getId();
  }

  /** Retrieves the refined list of subjects assigned to a specific promotion. */
  @Transactional(readOnly = true)
  public List<PromotionSubjectResponse> getSubjectsByPromotion(Long promotionId) {
    List<PromotionSubjectResponse> subjects =
        promotionSubjectRepository.findResponsesByPromotionId(promotionId);

    if (subjects.isEmpty() && !promotionRepository.existsById(promotionId)) {
      throw new ResourceNotFoundException("SESSION_PROMOTION_NOT_FOUND");
    }

    return subjects;
  }

  /** Calculates and returns the overall statistical summary for all types of promotions. */
  @Transactional(readOnly = true)
  public PromotionStatsResponse getPromotionStats(Long promotionId) {
    PromotionStatsSummaryProjection stats =
        promotionSubjectRepository
            .findStatsSummaryByPromotionId(promotionId)
            .orElseThrow(() -> new ResourceNotFoundException("SESSION_PROMOTION_NOT_FOUND"));

    long totalSubjects = stats.getTotalSubjects() != null ? stats.getTotalSubjects() : 0L;
    BigDecimal totalCoef =
        stats.getTotalCoefficient() != null ? stats.getTotalCoefficient() : BigDecimal.ZERO;
    long globalHourlyVolume =
        stats.getGlobalHourlyVolume() != null ? stats.getGlobalHourlyVolume() : 0L;
    String type = stats.getTrainingType() != null ? stats.getTrainingType().name() : null;

    return PromotionStatsResponse.builder()
        .promotionName(stats.getPromotionName())
        .promotionType(type)
        .promotionStatus(stats.getPromotionStatus())
        .academicYearLabel(stats.getAcademicYearLabel())
        .totalSubjects(totalSubjects)
        .totalCoefficient(totalCoef)
        .globalHourlyVolume(globalHourlyVolume)
        .trainingLabel(
            trainingLabelMapper.mapTrainingLabel(stats.getLevelCode(), stats.getSpecialtyCode()))
        .build();
  }

  /** Retrieves the list of subjects of a promotion filtered by a specific academic period. */
  @Transactional(readOnly = true)
  public List<PromotionSubjectResponse> getSubjectsByPromotionAndPeriod(
      Long promotionId, Long periodId) {
    List<PromotionSubjectResponse> subjects =
        promotionSubjectRepository.findResponsesByPromotionIdAndAcademicPeriodId(
            promotionId, periodId);

    if (subjects.isEmpty()) {
      if (!promotionRepository.existsById(promotionId)) {
        throw new ResourceNotFoundException("SESSION_PROMOTION_NOT_FOUND");
      }

      if (!periodRepository.existsById(periodId)) {
        throw new ResourceNotFoundException("SESSION_ACADEMIC_PERIOD_NOT_FOUND");
      }
    }

    return subjects;
  }

  /**
   * Deletes the assignment of a subject to a promotion. The action is allowed when the promotion
   * status is PLANNED or ENROLLMENT, unlocked (for accredited year/period), and no assessments
   * exist.
   */
  @Transactional
  public void delete(Long id) {
    PromotionSubject promotionSubject =
        promotionSubjectRepository
            .findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("SESSION_PROMOTION_SUBJECT_NOT_FOUND"));

    Promotion promotion = (Promotion) Hibernate.unproxy(promotionSubject.getPromotion());
    if (promotion.getStatus() != PromotionStatus.PLANNED
        && promotion.getStatus() != PromotionStatus.ENROLLMENT) {
      throw new BusinessValidationException("SESSION_PROMOTION_STATUS_FORBIDS_SUBJECT_DELETION");
    }

    if (promotion instanceof AccreditedPromotion accreditedPromotion) {
      AcademicYear academicYear = accreditedPromotion.getAcademicYear();
      if (academicYear != null) {
        if (academicYear.getStatus() != YearStatus.PLANNED
            && academicYear.getStatus() != YearStatus.ENROLLMENT) {
          throw new BusinessValidationException("SESSION_ACADEMIC_YEAR_MUST_BE_ACTIVE");
        }
        if (Boolean.TRUE.equals(academicYear.getIsLocked())) {
          throw new BusinessValidationException("SESSION_ACADEMIC_YEAR_IS_LOCKED");
        }
      }
      if (promotionSubject.getAcademicPeriod() != null
          && Boolean.TRUE.equals(promotionSubject.getAcademicPeriod().getIsLocked())) {
        throw new BusinessValidationException("SESSION_ACADEMIC_PERIOD_IS_LOCKED");
      }
    }

    if (assessmentRepository.existsByPromotionSubjectId(id)) {
      throw new BusinessValidationException("SESSION_PROMOTION_SUBJECT_HAS_ASSESSMENTS");
    }

    promotionSubjectRepository.delete(promotionSubject);
  }

  /**
   * Retrieves the subjects assigned to a promotion based on the ExamTimetable ID.
   */
  @Transactional(readOnly = true)
  public List<PromotionSubjectResponse> getSubjectsByExamTimetable(Long examTimetableId) {
    ExamTimetable examTimetable =
        examTimetableRepository
            .findById(examTimetableId)
            .orElseThrow(() -> new ResourceNotFoundException("SESSION_EXAM_TIMETABLE_NOT_FOUND"));

    if (examTimetable.getClassGroup() == null
        || examTimetable.getClassGroup().getPromotion() == null) {
      throw new BusinessValidationException("SESSION_PROMOTION_NOT_FOUND");
    }

    Promotion promotion =
        (Promotion) Hibernate.unproxy(examTimetable.getClassGroup().getPromotion());
    Long promotionId = promotion.getId();

    List<PromotionSubject> promotionSubjects;
    if (promotion instanceof AccreditedPromotion) {
      Period period = examTimetable.getPeriod();
      if (period == null || period.getId() == null) {
        throw new BusinessValidationException("SESSION_EXAM_TIMETABLE_PERIOD_NOT_FOUND");
      }
      promotionSubjects =
          promotionSubjectRepository.findByPromotionIdAndAcademicPeriodId(
              promotionId, period.getId());
    } else {
      promotionSubjects = promotionSubjectRepository.findByPromotionId(promotionId);
    }

    return promotionSubjectMapper.toResponseList(promotionSubjects);
  }

  @EventListener
  public void onBeforePeriodDelete(BeforePeriodDeleteEvent event) {
    if (promotionSubjectRepository.existsByAcademicPeriodId(event.periodId())) {
      throw new BusinessValidationException("SESSION_PERIOD_CANNOT_DELETE_HAS_SUBJECTS");
    }
  }
}
