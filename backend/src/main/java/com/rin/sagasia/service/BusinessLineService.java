package com.rin.sagasia.service;

import com.rin.sagasia.dto.*;
import com.rin.sagasia.enums.CommonStatus;
import com.rin.sagasia.security.UserPrincipal;

import java.util.List;

public interface BusinessLineService {

    PaginatedBusinessLinesResponse getBusinessLines(
            String q,
            String status,
            String hasDealSide,
            int page,
            int size,
            String sort
    );

    List<BusinessLineOptionResponse> getBusinessLineOptions();

    BusinessLineResponse getBusinessLineById(String id);

    BusinessLineResponse createBusinessLine(CreateBusinessLineRequest request, UserPrincipal principal);

    BusinessLineResponse updateBusinessLine(String id, UpdateBusinessLineRequest request, UserPrincipal principal);

    BusinessLineResponse updateBusinessLineStatus(String id, CommonStatus status, UserPrincipal principal);

    void deleteBusinessLine(String id);
}
