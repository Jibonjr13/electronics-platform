
package com.electronics.backend.specification;

import com.electronics.backend.entity.Product;
import com.electronics.backend.entity.ProductSpecification;
import com.electronics.backend.enums.SpecificationDataType;

import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Subquery;

import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.electronics.backend.entity.ProductDiscount;
import com.electronics.backend.enums.DiscountStatus;
import com.electronics.backend.enums.DiscountType;
import com.electronics.backend.enums.ProductPriceStatus;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Root;

import java.time.LocalDateTime;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class ProductSearchSpecification {

    private ProductSearchSpecification() {
    }

    public static Specification<Product> filter(
            String keyword,
            Set<Long> categoryIds,
            Long brandId,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            Boolean inStock,
            Map<String, String> specifications,
            LocalDateTime now,
            String priceSortDirection
    ) {
        return (root, query, cb) -> {

            List<Predicate> predicates = new ArrayList<>();

            predicates.add(cb.isTrue(root.get("isActive")));

            if (keyword != null && !keyword.isBlank()) {
                String search = "%" + keyword.trim().toLowerCase() + "%";

                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("name")), search),
                        cb.like(cb.lower(root.get("description")), search),
                        cb.like(cb.lower(root.get("sku")), search),
                        cb.like(cb.lower(root.join("brand").get("name")), search),
                        cb.like(cb.lower(root.join("category").get("name")), search)
                ));
            }

            // Selected category + all descendant categories
            if (categoryIds != null && !categoryIds.isEmpty()) {
                predicates.add(
                        root.get("category").get("id").in(categoryIds)
                );
            }

            if (brandId != null) {
                predicates.add(
                        cb.equal(root.get("brand").get("id"), brandId)
                );
            }

            Expression<BigDecimal> effectivePrice = null;

                if (minPrice != null
                        || maxPrice != null
                        || priceSortDirection != null) {

                effectivePrice = effectivePriceExpression(
                        root,
                        query,
                        cb,
                        now
                );
                }

                // Price filtering excludes TBA and null-priced products.
                if (minPrice != null || maxPrice != null) {

                predicates.add(
                        cb.equal(
                                root.get("priceStatus"),
                                ProductPriceStatus.AVAILABLE
                        )
                );

                predicates.add(
                        cb.isNotNull(root.get("price"))
                );
                }

                if (minPrice != null) {
                predicates.add(
                        cb.greaterThanOrEqualTo(
                                effectivePrice,
                                minPrice
                        )
                );
                }

                if (maxPrice != null) {
                predicates.add(
                        cb.lessThanOrEqualTo(
                                effectivePrice,
                                maxPrice
                        )
                );
                }

            if (inStock != null) {
                predicates.add(
                        inStock
                                ? cb.greaterThan(root.get("stockQuantity"), 0)
                                : cb.lessThanOrEqualTo(root.get("stockQuantity"), 0)
                );
            }

            if (specifications != null) {
                for (Map.Entry<String, String> entry : specifications.entrySet()) {

                    String key = entry.getKey();
                    String value = entry.getValue();

                    if (key == null || value == null || value.isBlank()) {
                        continue;
                    }

                    String suffix = null;
                    String attributeCode = key;

                    if (key.endsWith(".min")) {
                        suffix = "min";
                        attributeCode = key.substring(0, key.length() - 4);
                    } else if (key.endsWith(".max")) {
                        suffix = "max";
                        attributeCode = key.substring(0, key.length() - 4);
                    }

                    if (attributeCode.isBlank()) {
                        throw new ResponseStatusException(
                                HttpStatus.BAD_REQUEST,
                                "Invalid specification filter"
                        );
                    }

                    Subquery<Long> subquery = query.subquery(Long.class);
                    var specRoot = subquery.from(ProductSpecification.class);
                    var attribute = specRoot.join("attribute");

                    List<Predicate> specPredicates = new ArrayList<>();

                    specPredicates.add(
                            cb.equal(
                                    specRoot.get("product").get("id"),
                                    root.get("id")
                            )
                    );

                    specPredicates.add(
                            cb.equal(attribute.get("code"), attributeCode)
                    );

                    specPredicates.add(cb.isTrue(attribute.get("isFilterable")));
                    specPredicates.add(cb.isTrue(attribute.get("isActive")));

                    if (suffix != null) {

                        BigDecimal number;

                        try {
                            number = new BigDecimal(value);
                        } catch (NumberFormatException ex) {
                            throw new ResponseStatusException(
                                    HttpStatus.BAD_REQUEST,
                                    "Numeric specification filter requires a number: " + key
                            );
                        }

                        specPredicates.add(
                                cb.equal(
                                        attribute.get("dataType"),
                                        SpecificationDataType.NUMBER
                                )
                        );

                        if (suffix.equals("min")) {
                            specPredicates.add(
                                    cb.greaterThanOrEqualTo(
                                            specRoot.get("numberValue"),
                                            number
                                    )
                            );
                        } else {
                            specPredicates.add(
                                    cb.lessThanOrEqualTo(
                                            specRoot.get("numberValue"),
                                            number
                                    )
                            );
                        }

                    } else {

                        List<Predicate> valuePredicates = new ArrayList<>();

                        // NUMBER: exact value
                        try {
                            BigDecimal number = new BigDecimal(value);

                            valuePredicates.add(cb.and(
                                    cb.equal(
                                            attribute.get("dataType"),
                                            SpecificationDataType.NUMBER
                                    ),
                                    cb.equal(
                                            specRoot.get("numberValue"),
                                            number
                                    )
                            ));
                        } catch (NumberFormatException ignored) {
                            // Value may belong to another data type.
                        }

                        // TEXT: case-insensitive partial match
                        valuePredicates.add(cb.and(
                                cb.equal(
                                        attribute.get("dataType"),
                                        SpecificationDataType.TEXT
                                ),
                                cb.like(
                                        cb.lower(specRoot.get("textValue")),
                                        "%" + value.trim().toLowerCase() + "%"
                                )
                        ));

                        // BOOLEAN
                        if (value.equalsIgnoreCase("true")
                                || value.equalsIgnoreCase("false")) {

                            valuePredicates.add(cb.and(
                                    cb.equal(
                                            attribute.get("dataType"),
                                            SpecificationDataType.BOOLEAN
                                    ),
                                    cb.equal(
                                            specRoot.get("booleanValue"),
                                            Boolean.parseBoolean(value)
                                    )
                            ));
                        }

                        // OPTION
                        var option = specRoot.join(
                                "option",
                                jakarta.persistence.criteria.JoinType.LEFT
                        );

                        valuePredicates.add(cb.and(
                                cb.equal(
                                        attribute.get("dataType"),
                                        SpecificationDataType.OPTION
                                ),
                                cb.equal(
                                        cb.lower(option.get("value")),
                                        value.trim().toLowerCase()
                                )
                        ));

                        specPredicates.add(
                                cb.or(valuePredicates.toArray(new Predicate[0]))
                        );
                    }

                    subquery.select(specRoot.get("product").get("id"))
                            .where(specPredicates.toArray(new Predicate[0]));

                    predicates.add(cb.exists(subquery));
                }
            }

            // Database-level sorting by effective discounted price.
                if (priceSortDirection != null
                        && !priceSortDirection.isBlank()
                        && query.getResultType() != Long.class) {

                Expression<BigDecimal> effectivePriceForSorting =
                        effectivePrice != null
                                ? effectivePrice
                                : effectivePriceExpression(
                                        root,
                                        query,
                                        cb,
                                        now
                                );

                Expression<Boolean> hasValidPrice = cb.and(
                        cb.equal(
                                root.get("priceStatus"),
                                ProductPriceStatus.AVAILABLE
                        ),
                        cb.isNotNull(root.get("price"))
                );

                Expression<Integer> nullRank = cb.<Integer>selectCase()
                        .when(hasValidPrice, 0)
                        .otherwise(1);

                Expression<BigDecimal> sortablePrice =
                        cb.<BigDecimal>selectCase()
                                .when(
                                        hasValidPrice,
                                        effectivePriceForSorting
                                )
                                .otherwise(
                                        cb.nullLiteral(BigDecimal.class)
                                );

                if ("asc".equalsIgnoreCase(priceSortDirection)) {

                        query.orderBy(
                                cb.asc(nullRank),
                                cb.asc(sortablePrice),
                                cb.asc(root.get("id"))
                        );

                } else {

                        query.orderBy(
                                cb.asc(nullRank),
                                cb.desc(sortablePrice),
                                cb.asc(root.get("id"))
                        );
                }
                }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }


    private static Expression<BigDecimal> effectivePriceExpression(
                Root<Product> root,
                CriteriaQuery<?> query,
                CriteriaBuilder cb,
                LocalDateTime now
        ) {

        Subquery<BigDecimal> discountAmountQuery =
                query.subquery(BigDecimal.class);

        Root<ProductDiscount> discountRoot =
                discountAmountQuery.from(ProductDiscount.class);

        Expression<BigDecimal> percentageDiscount =
                cb.function(
                        "ROUND",
                        BigDecimal.class,
                        cb.quot(
                                cb.prod(
                                        root.<BigDecimal>get("price"),
                                        discountRoot.<BigDecimal>get("discountValue")
                                ),
                                cb.literal(new BigDecimal("100"))
                        ),
                        cb.literal(2)
                );

        Expression<BigDecimal> discountAmount =
                cb.<BigDecimal>selectCase()
                        .when(
                                cb.equal(
                                        discountRoot.get("discountType"),
                                        DiscountType.PERCENTAGE
                                ),
                                percentageDiscount
                        )
                        .otherwise(
                                discountRoot.<BigDecimal>get("discountValue")
                        );

       Expression<BigDecimal> cappedDiscount =
                cb.<BigDecimal>selectCase()
                        .when(
                                cb.greaterThan(
                                        discountAmount,
                                        root.<BigDecimal>get("price")
                                ),
                                root.<BigDecimal>get("price")
                        )
                        .otherwise(discountAmount);

        discountAmountQuery
                .select(cappedDiscount)
                .where(
                        cb.equal(
                                discountRoot.get("product").get("id"),
                                root.get("id")
                        ),
                        cb.equal(
                                discountRoot.get("status"),
                                DiscountStatus.ENABLED
                        ),
                        cb.lessThanOrEqualTo(
                                discountRoot.<LocalDateTime>get("startsAt"),
                                now
                        ),
                        cb.greaterThan(
                                discountRoot.<LocalDateTime>get("endsAt"),
                                now
                        )
                );

        Expression<BigDecimal> actualDiscount =
                cb.coalesce(
                        discountAmountQuery,
                        BigDecimal.ZERO
                );

        return cb.diff(
                root.<BigDecimal>get("price"),
                actualDiscount
        );
        }
}
