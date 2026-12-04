package com.connect11.server.domain.item.service.impl;

import com.connect11.server.domain.item.repository.ItemCategoryRepository;
import com.connect11.server.domain.item.service.CategoryService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class CategoryServiceImpl implements CategoryService {

    private final ItemCategoryRepository itemCategoryRepository;

    @Override
    public List<String> getCategories() {
        return itemCategoryRepository.findDistinctCategories();
    }
}
