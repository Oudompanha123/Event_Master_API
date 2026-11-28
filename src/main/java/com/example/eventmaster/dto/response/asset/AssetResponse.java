package com.example.eventmaster.dto.response.asset;

import com.example.eventmaster.dto.response.Organization;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class AssetResponse {
    private int assetId;
    private String assetName;
    private float qty;
    private String unit;
    private LocalDate addDate;
    private Organization organization;
}
