package com.connect11.server.domain.item.service;

import java.util.List;

public interface CategoryService {

    List<String> getCategories();

    boolean isRegistered(String category);
}
