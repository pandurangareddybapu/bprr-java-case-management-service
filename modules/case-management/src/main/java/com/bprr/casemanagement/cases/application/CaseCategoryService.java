package com.bprr.casemanagement.cases.application;

import com.bprr.casemanagement.cases.application.CaseCommands.SaveCategory;
import com.bprr.casemanagement.cases.application.CaseViews.CategoryView;
import com.bprr.casemanagement.cases.domain.CaseCategory;
import com.bprr.casemanagement.cases.infrastructure.CaseCategoryRepository;
import com.bprr.casemanagement.shared.BusinessRuleException;
import com.bprr.casemanagement.shared.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

/** Configurable case categories. Codes are stored upper-case. */
@Service
@Transactional
public class CaseCategoryService {

    private final CaseCategoryRepository categories;

    public CaseCategoryService(CaseCategoryRepository categories) {
        this.categories = categories;
    }

    @Transactional(readOnly = true)
    public List<CategoryView> list() {
        return categories.findAllByOrderByCodeAsc().stream().map(CaseCategoryService::toView).toList();
    }

    public CategoryView create(SaveCategory command) {
        String code = normalize(command.code());
        if (categories.findByCode(code).isPresent()) {
            throw new BusinessRuleException("Category %s already exists.".formatted(code));
        }
        var category = new CaseCategory(code, command.name(), command.description());
        if (command.active() != null) {
            category.setActive(command.active());
        }
        return toView(categories.save(category));
    }

    public CategoryView update(String code, SaveCategory command) {
        var category = categories.findByCode(normalize(code))
                .orElseThrow(() -> new ResourceNotFoundException("Category", code));
        category.setName(command.name());
        category.setDescription(command.description());
        if (command.active() != null) {
            category.setActive(command.active());
        }
        return toView(category);
    }

    /** Returns the normalized code of an active category, or fails. */
    @Transactional(readOnly = true)
    public String requireActiveCode(String code) {
        var category = categories.findByCode(normalize(code))
                .orElseThrow(() -> new BusinessRuleException("Unknown case category: %s".formatted(code)));
        if (!category.isActive()) {
            throw new BusinessRuleException("Case category %s is inactive.".formatted(category.getCode()));
        }
        return category.getCode();
    }

    static String normalize(String code) {
        return code.trim().toUpperCase(Locale.ROOT);
    }

    private static CategoryView toView(CaseCategory c) {
        return new CategoryView(c.getCode(), c.getName(), c.getDescription(), c.isActive());
    }
}
