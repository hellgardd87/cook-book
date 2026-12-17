package ru.kultishov.cookbook.recipe;

import org.springframework.data.jpa.domain.Specification;
import ru.kultishov.cookbook.recipe.dto.RecipeFilter;

import java.util.List;
import java.util.Locale;

final class RecipeSpecifications {
    private RecipeSpecifications() {}

    static Specification<Recipe> matching(RecipeFilter filter) {
        Specification<Recipe> specification = Specification.unrestricted();
        if (!filter.q().isEmpty()) {
            String pattern = "%" + escapeLike(filter.q().toLowerCase(Locale.ROOT)) + "%";
            specification = specification.and((root, query, builder) ->
                    builder.like(builder.lower(root.get("title")), pattern, '!'));
        }
        if (filter.maxTotalMinutes() != null) {
            specification = specification.and((root, query, builder) ->
                    builder.lessThanOrEqualTo(root.get("totalMinutes"), filter.maxTotalMinutes()));
        }
        if (filter.freezable() != null) {
            specification = specification.and((root, query, builder) ->
                    builder.equal(root.get("freezable"), filter.freezable()));
        }
        if (!filter.categoryIds().isEmpty()) {
            specification = specification.and(hasAny("categories", filter.categoryIds()));
        }
        if (!filter.equipmentIds().isEmpty()) {
            specification = specification.and(hasAny("equipment", filter.equipmentIds()));
        }
        return specification;
    }

    private static Specification<Recipe> hasAny(String association, List<Integer> ids) {
        return (root, query, builder) -> {
            var matches = query.subquery(Integer.class);
            var related = matches.correlate(root).join(association);
            matches.select(builder.literal(1)).where(related.get("id").in(ids));
            return builder.exists(matches);
        };
    }

    private static String escapeLike(String search) {
        return search.replace("!", "!!").replace("%", "!%").replace("_", "!_");
    }
}
