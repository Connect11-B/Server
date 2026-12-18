package com.connect11.server.domain.item.repository;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class ItemCategoryRepository {

    private final JdbcTemplate jdbcTemplate;

    public List<String> findDistinctCategories() {
        // • 비즈니스 규칙: GET /api/v1/items와 동일하게 ACTIVE 물품이 하나 이상 있는 카테고리만 공개합니다.
        return jdbcTemplate.queryForList(
                "SELECT DISTINCT category FROM items WHERE category IS NOT NULL AND operation_status = 'ACTIVE' ORDER BY category",
                String.class
        );
    }
}
