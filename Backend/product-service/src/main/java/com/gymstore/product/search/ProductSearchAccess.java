package com.gymstore.product.search;

import com.gymstore.product.dto.request.ProductFilter;
import com.gymstore.product.enums.ProductStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.context.SecurityContextHolder;
import com.gymstore.common.exception.BusinessException;
import java.util.Set;

public final class ProductSearchAccess {
    private ProductSearchAccess() {}
    public static boolean canViewInactive() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.isAuthenticated() && auth.getAuthorities().stream()
                .anyMatch(a -> Set.of("ROLE_ADMIN", "ROLE_STAFF").contains(a.getAuthority()));
    }

    public static ProductFilter validate(ProductFilter filter, Pageable page) {
        if (filter.search() != null && filter.search().length() > 200
                || filter.minPrice() != null && filter.minPrice().signum() < 0
                || filter.maxPrice() != null && filter.maxPrice().signum() < 0
                || filter.minPrice() != null && filter.maxPrice() != null && filter.minPrice().compareTo(filter.maxPrice()) > 0
                || page.getPageSize() > 100 || page.getOffset() + page.getPageSize() > 10_000
                || page.getSort().stream().anyMatch(o -> !Set.of("id", "name", "price", "_score").contains(o.getProperty()))) {
            throw new BusinessException(400, "Bộ lọc không hợp lệ: từ khóa tối đa 200 ký tự, giá không âm, tối đa 100 sản phẩm/trang và 10.000 kết quả.");
        }
        return new ProductFilter(filter.search() == null ? null : filter.search().trim(),
                filter.categoryId(), filter.brandId(), filter.flavor(), filter.minPrice(), filter.maxPrice(),
                canViewInactive() ? filter.status() : ProductStatus.ACTIVE,
                canViewInactive() && filter.includeInactive());
    }

    public static void requireVisible(String status) {
        if (!"ACTIVE".equals(status) && !canViewInactive()) {
            throw new BusinessException(404, "Không tìm thấy sản phẩm");
        }
    }
}
