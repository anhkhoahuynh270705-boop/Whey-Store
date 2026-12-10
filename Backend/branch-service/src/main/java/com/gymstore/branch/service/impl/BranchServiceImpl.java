package com.gymstore.branch.service.impl;

import com.gymstore.common.exception.ConflictException;
import com.gymstore.common.exception.ResourceNotFoundException;
import com.gymstore.branch.dto.request.BranchRequest;
import com.gymstore.branch.dto.response.BranchDto;
import com.gymstore.branch.entity.Branch;
import com.gymstore.branch.repository.BranchRepository;
import com.gymstore.branch.service.IBranchService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class BranchServiceImpl implements IBranchService {
    private final BranchRepository branchRepository;

    @Override
    @Transactional(readOnly = true)
    public BranchDto get(Long id) {
        return toDto(findById(id));
    }

    @Override
    @Transactional
    public void delete(Long id) {
        branchRepository.delete(findById(id));
    }

    @Override
    @Transactional(readOnly = true)
    public List<BranchDto> list() {
        return branchRepository.findAllByOrderByNameAsc().stream().map(this::toDto).toList();
    }

    @Override
    @Transactional
    public BranchDto create(BranchRequest request) {
        if (branchRepository.existsByCodeIgnoreCase(request.code().trim())) {
            throw new ConflictException("Mã chi nhánh đã tồn tại");
        }
        Branch branch = new Branch();
        apply(branch, request);
        return toDto(branchRepository.save(branch));
    }

    @Override
    @Transactional
    public BranchDto update(Long id, BranchRequest request) {
        Branch branch = findById(id);
        if (branchRepository.existsByCodeIgnoreCaseAndIdNot(request.code().trim(), id)) {
            throw new ConflictException("Mã chi nhánh đã tồn tại");
        }
        apply(branch, request);
        return toDto(branchRepository.save(branch));
    }

    @Override
    @Transactional
    public BranchDto setActive(Long id, boolean active) {
        Branch branch = findById(id);
        branch.setActive(active);
        return toDto(branchRepository.save(branch));
    }

    private Branch findById(Long id) {
        return branchRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Chi nhánh", id));
    }

    private void apply(Branch branch, BranchRequest request) {
        branch.setCode(request.code().trim().toUpperCase());
        branch.setName(request.name().trim());
        branch.setAddress(request.address().trim());
        branch.setPhone(request.phone().trim());
        branch.setManagerName(cleanOptional(request.managerName()));
        branch.setEmail(cleanOptional(request.email()));
        branch.setActive(request.active());
    }

    private String cleanOptional(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private BranchDto toDto(Branch branch) {
        return new BranchDto(branch.getId(), branch.getCode(), branch.getName(), branch.getAddress(),
                branch.getPhone(), branch.getManagerName(), branch.getEmail(), branch.isActive(),
                branch.getCreatedAt(), branch.getUpdatedAt());
    }
}
