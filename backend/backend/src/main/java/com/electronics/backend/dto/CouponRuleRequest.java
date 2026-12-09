package com.electronics.backend.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.AssertTrue;

import java.util.List;
import java.util.Set;

public record CouponRuleRequest(

    @NotNull
    List<@NotNull @Positive Long> includedProductIds,

    @NotNull
    List<@NotNull @Positive Long> excludedProductIds,

    @NotNull
    List<@NotNull @Positive Long> includedCategoryIds,

    @NotNull
    List<@NotNull @Positive Long> excludedCategoryIds,

    @NotNull
    List<@NotNull @Positive Long> includedBrandIds,

    @NotNull
    List<@NotNull @Positive Long> excludedBrandIds

) {

    @AssertTrue(message = "Duplicate product IDs are not allowed")
    public boolean hasUniqueProductIds() {
        return unique(includedProductIds)
            && unique(excludedProductIds);
    }

    @AssertTrue(message = "Duplicate category IDs are not allowed")
    public boolean hasUniqueCategoryIds() {
        return unique(includedCategoryIds)
            && unique(excludedCategoryIds);
    }

    @AssertTrue(message = "Duplicate brand IDs are not allowed")
    public boolean hasUniqueBrandIds() {
        return unique(includedBrandIds)
            && unique(excludedBrandIds);
    }

    @AssertTrue(message = "A product cannot be both included and excluded")
    public boolean hasNoProductOverlap() {
        return disjoint(includedProductIds, excludedProductIds);
    }

    @AssertTrue(message = "A category cannot be both included and excluded")
    public boolean hasNoCategoryOverlap() {
        return disjoint(includedCategoryIds, excludedCategoryIds);
    }

    @AssertTrue(message = "A brand cannot be both included and excluded")
    public boolean hasNoBrandOverlap() {
        return disjoint(includedBrandIds, excludedBrandIds);
    }

    private static boolean unique(List<Long> values) {
        return values != null
            && values.size() == Set.copyOf(values).size();
    }

    private static boolean disjoint(
        List<Long> included,
        List<Long> excluded
    ) {
        if (included == null || excluded == null) {
            return false;
        }

        Set<Long> includedSet = Set.copyOf(included);

        return excluded.stream().noneMatch(includedSet::contains);
    }
}