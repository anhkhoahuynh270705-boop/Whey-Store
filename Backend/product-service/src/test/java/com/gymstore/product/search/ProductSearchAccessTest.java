package com.gymstore.product.search;

import com.gymstore.product.dto.request.ProductFilter;
import com.gymstore.product.enums.ProductStatus;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import com.gymstore.common.exception.BusinessException;
import java.util.List;
import static org.assertj.core.api.Assertions.*;

class ProductSearchAccessTest {
    private ProductFilter filter = new ProductFilter(" whey ", null, null, null, null, null, ProductStatus.INACTIVE, true);
    @AfterEach void clear() { SecurityContextHolder.clearContext(); }

    @Test void publicRequestsCannotRevealInactiveProducts() {
        var result = ProductSearchAccess.validate(filter, PageRequest.of(0, 12));
        assertThat(result.status()).isEqualTo(ProductStatus.ACTIVE);
        assertThat(result.includeInactive()).isFalse();
        assertThat(result.search()).isEqualTo("whey");
        assertThatThrownBy(() -> ProductSearchAccess.requireVisible("INACTIVE")).isInstanceOf(BusinessException.class);
    }

    @Test void staffCanManageInactiveProducts() {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("staff", "",
                List.of(new SimpleGrantedAuthority("ROLE_STAFF"))));
        assertThat(ProductSearchAccess.validate(filter, PageRequest.of(0, 12)).includeInactive()).isTrue();
        assertThatCode(() -> ProductSearchAccess.requireVisible("INACTIVE")).doesNotThrowAnyException();
    }

    @Test void rejectsDeepPagesAndUnknownSorts() {
        assertThatThrownBy(() -> ProductSearchAccess.validate(filter, PageRequest.of(1000, 12)))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> ProductSearchAccess.validate(filter, PageRequest.of(0, 101)))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> ProductSearchAccess.validate(filter, PageRequest.of(0, 12, Sort.by("notAField"))))
                .isInstanceOf(BusinessException.class);
    }
}
