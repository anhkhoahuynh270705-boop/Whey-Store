package com.gymstore.inventory.mapper;

import com.gymstore.common.contract.ReserveItem;
import com.gymstore.inventory.dto.request.CreateInventoryItemRequest;
import com.gymstore.inventory.dto.response.InventoryItemDto;
import com.gymstore.inventory.entity.InventoryItem;
import com.gymstore.inventory.entity.StockReservation;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

@Mapper(componentModel = "spring")
public interface InventoryMapper {

    /** Entity → DTO response. */
    InventoryItemDto toDto(InventoryItem item);

    /**
     * Request → Entity mới.
     */
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "reservedQty", constant = "0")
    @Mapping(target = "version", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    InventoryItem toEntity(CreateInventoryItemRequest request);

    /**
     * Cập nhật entity từ DTO.
     */
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "version", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    void updateEntity(InventoryItemDto dto, @MappingTarget InventoryItem entity);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "orderId", source = "orderId")
    @Mapping(target = "productId", source = "item.productId")
    @Mapping(target = "quantity", source = "item.quantity")
    @Mapping(target = "status", expression = "java(com.gymstore.inventory.enums.ReservationStatus.RESERVED)")
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    StockReservation toReservation(String orderId, ReserveItem item);

    default com.gymstore.inventory.entity.StockMovement toStockMovement(Long productId, String orderId, int quantity, com.gymstore.inventory.enums.StockMovementType type) {
        return new com.gymstore.inventory.entity.StockMovement(productId, orderId, quantity, type);
    }
}
