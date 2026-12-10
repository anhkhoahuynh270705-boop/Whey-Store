package com.gymstore.branch.controller;

import com.gymstore.branch.dto.request.BranchRequest;
import com.gymstore.branch.dto.request.BranchStatusRequest;
import com.gymstore.branch.dto.response.BranchDto;
import com.gymstore.branch.service.IBranchService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/branches")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class BranchController {
    private final IBranchService branchService;

    @GetMapping
    public List<BranchDto> list() {
        return branchService.list();
    }

    @GetMapping("/{id}")
    public BranchDto get(@PathVariable Long id) {
        return branchService.get(id);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        branchService.delete(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BranchDto create(@Valid @RequestBody BranchRequest request) {
        return branchService.create(request);
    }

    @PutMapping("/{id}")
    public BranchDto update(@PathVariable Long id, @Valid @RequestBody BranchRequest request) {
        return branchService.update(id, request);
    }

    @PatchMapping("/{id}/status")
    public BranchDto setActive(@PathVariable Long id, @Valid @RequestBody BranchStatusRequest request) {
        return branchService.setActive(id, request.active());
    }
}
