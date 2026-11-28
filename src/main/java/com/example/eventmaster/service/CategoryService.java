package com.example.eventmaster.service;

import com.example.eventmaster.dto.response.Category;

import java.util.List;

public interface CategoryService {
    List<Category> getAllCategories(Integer offset, Integer limit);

    Category createCategory(String categoryName);

    void deleteCategoryById(Integer categoryId);

    Category updateCategory(Integer categoryId, String categoryName);

    Integer getTotalCategoryRecords();

    Category getCategoryByCategoryName(String cateName);
}
