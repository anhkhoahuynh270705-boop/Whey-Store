package com.gymstore.branch.service;

import com.gymstore.branch.dto.request.BranchRequest;
import com.gymstore.branch.dto.response.BranchDto;

import java.util.List;

public interface IBranchService {
    List<BranchDto> list();
    BranchDto get(Long id);
    void delete(Long id);
    BranchDto create(BranchRequest request);
    BranchDto update(Long id, BranchRequest request);
    BranchDto setActive(Long id, boolean active);
}
