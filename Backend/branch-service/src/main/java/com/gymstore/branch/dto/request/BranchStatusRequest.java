package com.gymstore.branch.dto.request;

import jakarta.validation.constraints.NotNull;

public record BranchStatusRequest(@NotNull Boolean active) {}
