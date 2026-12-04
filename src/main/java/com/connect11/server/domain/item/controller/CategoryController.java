package com.connect11.server.domain.item.controller;

import com.connect11.server.domain.item.service.CategoryService;
import com.connect11.server.global.common.ApiResponse;
import com.connect11.server.global.common.ApiSpec;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/categories")
@RequiredArgsConstructor
public class CategoryController {

    private final CategoryService categoryService;

    @GetMapping
    public ApiResponse<List<String>> getCategories() {
        return ApiResponse.ok(ApiSpec.ITEM_CATEGORIES, categoryService.getCategories());
    }
}
