package com.example.atlas.atlas_assist.supportcase;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record CreateCaseRequest(@NotNull UUID investigationId, @Size(max = 500) String note) {
}
