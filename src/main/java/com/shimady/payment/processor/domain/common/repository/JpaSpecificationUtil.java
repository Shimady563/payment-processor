package com.shimady.payment.processor.domain.common.repository;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.metamodel.SingularAttribute;
import org.springframework.data.jpa.domain.Specification;

import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

public class JpaSpecificationUtil {

    public static <T, R> Specification<T> equalIfNotNull(
            R value,
            SingularAttribute<T, R> attribute
    ) {
        return (root, query, cb) ->
                conditionalPredicate(
                        () -> value != null,
                        () -> cb.equal(root.get(attribute), value),
                        cb
                );
    }

    public static Predicate conditionalPredicate(BooleanSupplier condition,
                                                 Supplier<Predicate> predicateSupplier,
                                                 CriteriaBuilder cb) {
        return condition.getAsBoolean() ? predicateSupplier.get() : cb.conjunction();
    }
}
