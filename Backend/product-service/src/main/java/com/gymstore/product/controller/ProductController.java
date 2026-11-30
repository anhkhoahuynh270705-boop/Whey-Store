package com.gymstore.product.controller;

import com.gymstore.common.dto.response.PageResponse;
import com.gymstore.product.dto.response.ImageUploadResponse;
import com.gymstore.product.dto.response.ProductDto;
import com.gymstore.product.dto.request.ProductFilter;
import com.gymstore.product.dto.response.ProductListItemDto;
import com.gymstore.product.dto.response.ProductSearchReindexResponse;
import com.gymstore.product.dto.request.ProductRequest;
import com.gymstore.product.enums.ProductStatus;
import com.gymstore.product.service.IProductService;
import com.gymstore.product.service.impl.CloudinaryService;
import com.gymstore.product.search.ProductSearchIndexService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;

@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final IProductService productService;
    private final CloudinaryService cloudinaryService;
    private final ProductSearchIndexService searchIndexService;

    public ProductController(IProductService productService, CloudinaryService cloudinaryService,
            ProductSearchIndexService searchIndexService) {
        this.productService = productService;
        this.cloudinaryService = cloudinaryService;
        this.searchIndexService = searchIndexService;
    }

    @GetMapping
    public PageResponse<ProductListItemDto> list(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) Long brandId,
            @RequestParam(required = false) String flavor,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(required = false) ProductStatus status,
            @RequestParam(defaultValue = "false") boolean includeInactive,
            @PageableDefault(size = 12) Pageable pageable
    ) {
        ProductFilter filter = new ProductFilter(search, categoryId, brandId, flavor,
                minPrice, maxPrice, status, includeInactive);
        return productService.list(com.gymstore.product.search.ProductSearchAccess.validate(filter, pageable), pageable);
    }

    @GetMapping("/search")
    public PageResponse<ProductListItemDto> search(
            @RequestParam String q,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) Long brandId,
            @RequestParam(required = false) String flavor,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(required = false) ProductStatus status,
            @RequestParam(defaultValue = "false") boolean includeInactive,
            @PageableDefault(size = 12) Pageable pageable) {
        ProductFilter filter = new ProductFilter(q, categoryId, brandId, flavor,
                minPrice, maxPrice, status, includeInactive);
        return productService.list(com.gymstore.product.search.ProductSearchAccess.validate(filter, pageable), pageable);
    }

    @PostMapping("/search/reindex")
    @PreAuthorize("hasRole('ADMIN')")
    public ProductSearchReindexResponse rebuildSearchIndex() {
        return new ProductSearchReindexResponse(ProductSearchIndexService.ALIAS, searchIndexService.rebuildIndex());
    }

    @GetMapping("/{id}")
    public ProductDto getById(@PathVariable Long id) {
        var product = productService.getById(id);
        com.gymstore.product.search.ProductSearchAccess.requireVisible(product.status());
        return product;
    }

    @GetMapping("/slug/{slug}")
    public ProductDto getBySlug(@PathVariable String slug) {
        var product = productService.getBySlug(slug);
        com.gymstore.product.search.ProductSearchAccess.requireVisible(product.status());
        return product;
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.CREATED)
    public ProductDto create(@Valid @RequestBody ProductRequest request) {
        return productService.create(request);
    }

    @PostMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ProductDto update(@PathVariable Long id, @Valid @RequestBody ProductRequest request) {
        return productService.update(id, request);
    }

    @PostMapping("/{id}/delete")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        productService.delete(id);
    }

    @PostMapping(value = "/images/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('ADMIN')")
    public ImageUploadResponse uploadImage(@RequestParam("file") MultipartFile file) {
        return cloudinaryService.upload(file);
    }

    @DeleteMapping("/images/{imageId}")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteImage(@PathVariable String imageId) {
        cloudinaryService.delete(imageId);
    }
}
