package com.tiba.pts.core.service;

import com.tiba.pts.core.domain.CodeSequence;
import com.tiba.pts.core.repository.CodeSequenceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

@Service
@RequiredArgsConstructor
public class CodeSequenceService {

  private static final int MAX_ATTEMPTS = 3;

  private final CodeSequenceRepository codeSequenceRepository;
  private final PlatformTransactionManager transactionManager;

  /**
   * Atomically increments and returns the next sequence value for the given scope key.
   */
  public long nextValue(String scopeKey) {
    if (scopeKey == null || scopeKey.isBlank()) {
      throw new IllegalArgumentException("scopeKey must not be blank");
    }

    TransactionTemplate txTemplate = new TransactionTemplate(transactionManager);
    txTemplate.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);

    for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
      try {
        Long value =
            txTemplate.execute(
                status ->
                    codeSequenceRepository
                        .findByScopeKeyForUpdate(scopeKey)
                        .map(
                            seq -> {
                              long next = seq.getLastValue() + 1L;
                              seq.setLastValue(next);
                              codeSequenceRepository.saveAndFlush(seq);
                              return next;
                            })
                        .orElseGet(
                            () -> {
                              CodeSequence created =
                                  CodeSequence.builder().scopeKey(scopeKey).lastValue(1L).build();
                              codeSequenceRepository.saveAndFlush(created);
                              return 1L;
                            }));
        if (value == null) {
          throw new IllegalStateException("Failed to generate sequence value for " + scopeKey);
        }
        return value;
      } catch (DataIntegrityViolationException ex) {
        if (attempt == MAX_ATTEMPTS - 1) {
          throw ex;
        }
      }
    }

    throw new IllegalStateException("Failed to generate sequence value for " + scopeKey);
  }
}
