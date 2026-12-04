package com.server.esgcafe.domain.dto.food;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class FoodCheckResponse {

    private Long attemptNo;
    private String foodName;
    private int doughCount;
    private boolean canMake;
}

