package com.gymstore.product.search;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.elasticsearch.annotations.Document;
import org.springframework.data.elasticsearch.annotations.Field;
import org.springframework.data.elasticsearch.annotations.FieldType;
import org.springframework.data.elasticsearch.annotations.Setting;

/** Denormalized search projection; PostgreSQL remains the source of truth. */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Document(indexName = "gymstore_products_live", createIndex = false)
@Setting(settingPath = "/elasticsearch/product-index-settings.json")
public class ProductSearchDocument {

    @Id
    private String id;

    @Field(type = FieldType.Long)
    private Long productId;

    @Field(type = FieldType.Text, analyzer = "folded_text", searchAnalyzer = "folded_text")
    private String name;

    @Field(type = FieldType.Keyword)
    private String nameSort;

    @Field(type = FieldType.Keyword)
    private String slug;

    @Field(type = FieldType.Text, analyzer = "folded_text", searchAnalyzer = "folded_text")
    private String searchText;

    @Field(type = FieldType.Long)
    private Long categoryId;

    @Field(type = FieldType.Text, analyzer = "folded_text", searchAnalyzer = "folded_text")
    private String categoryName;

    @Field(type = FieldType.Long)
    private Long brandId;

    @Field(type = FieldType.Text, analyzer = "folded_text", searchAnalyzer = "folded_text")
    private String brandName;

    @Field(type = FieldType.Double)
    private Double price;

    @Field(type = FieldType.Double)
    private Double salePrice;

    @Field(type = FieldType.Text, analyzer = "folded_text", searchAnalyzer = "folded_text")
    private String flavor;

    @Field(type = FieldType.Keyword, index = false, docValues = false, ignoreAbove = 2048)
    private String primaryImage;

    @Field(type = FieldType.Keyword)
    private String status;
}
