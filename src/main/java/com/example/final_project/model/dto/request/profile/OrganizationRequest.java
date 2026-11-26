package com.example.final_project.model.dto.request.profile;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class OrganizationRequest {
    @NotNull
    @NotBlank
    @Size(min = 1, max = 40)
    private String orgName;
    @NotNull
    @NotBlank
    private String address;
    // Optional: null/blank keeps the organization's current logo.
    private String logo;
}
