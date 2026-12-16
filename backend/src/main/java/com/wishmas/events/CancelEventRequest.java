package com.wishmas.events;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CancelEventRequest(
        @NotBlank(message = "Give a reason so participants understand why")
                @Size(min = 5, max = 500)
                @Pattern(regexp = EventInput.MULTILINE, message = "contains invalid characters")
                String reason) {}
