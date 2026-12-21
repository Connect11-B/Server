package com.connect11.server.domain.item.service.impl;

import com.connect11.server.domain.item.service.CategoryService;
import com.connect11.server.global.config.ItemCategoryProperties;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class CategoryServiceImpl implements CategoryService {

    private final ItemCategoryProperties properties;

    @Override
    public List<String> getCategories() {
        return properties.categories();
    }

    @Override
    public boolean isRegistered(String category) {
        return properties.categories().contains(category);
    }
}
