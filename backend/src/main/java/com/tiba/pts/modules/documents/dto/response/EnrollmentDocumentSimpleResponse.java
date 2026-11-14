package com.tiba.pts.modules.documents.dto.response;

import lombok.Builder;

@Builder
public record EnrollmentDocumentSimpleResponse(Long id, String label) {}
