package com.pollpulse.election;

import jakarta.validation.constraints.NotNull;

public record StatusChangeRequest(
        @NotNull
        ElectionStatus status) {
}
