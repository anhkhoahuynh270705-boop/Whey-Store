package com.gymstore.inventory.service.impl;

import com.gymstore.common.contract.*;
import com.gymstore.common.exception.ConflictException;
import com.gymstore.common.exception.ResourceNotFoundException;
import com.gymstore.common.idempotency.IdempotencyExecutor;
import com.gymstore.inventory.dto.request.CreateInventoryItemRequest;
import com.gymstore.inventory.dto.response.InventoryItemDto;
import com.gymstore.inventory.entity.InventoryItem;
import com.gymstore.inventory.entity.StockReservation;
import com.gymstore.inventory.enums.ReservationStatus;
import com.gymstore.inventory.enums.StockMovementType;
import com.gymstore.inventory.mapper.InventoryMapper;
import com.gymstore.inventory.repository.*;
import com.gymstore.inventory.service.IInventoryService;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;

@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class InventoryServiceImpl implements IInventoryService {

    InventoryItemRepository itemRepository;
    StockReservationRepository reservationRepository;
    StockMovementRepository movementRepository;
    InventoryMapper mapper;
    IdempotencyExecutor idempotency;
    JdbcTemplate jdbc;

    @Override
    public List<InventoryItemDto> list() {
        return itemRepository.findAllByOrderByProductIdAsc().stream().map(mapper::toDto).toList();
    }

    @Override
    public InventoryItemDto getByProductId(Long productId) {
        return mapper.toDto(itemRepository.findByProductId(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Tồn kho", productId)));
    }

    @Override
    @Transactional
    public InventoryItemDto createItem(CreateInventoryItemRequest req) {
        if (itemRepository.existsByProductId(req.productId())) {
            throw new ConflictException("Sản phẩm đã có tồn kho");
        }
        return mapper.toDto(itemRepository.save(mapper.toEntity(req)));
    }

    @Override
    @Transactional
    public InventoryItemDto addStock(Long productId, int delta) {
        InventoryItem item = lockItem(productId);
        item.setAvailableQty(Math.addExact(item.getAvailableQty(), delta));
        if (item.getAvailableQty() < 0) {
            throw new ConflictException("Tồn kho không được âm");
        }
        return mapper.toDto(itemRepository.save(item));
    }

    @Override
    public ReserveResult reserve(ReserveRequest request) {
        if (request.orderId() == null || request.orderId().isBlank() || request.items() == null || request.items().isEmpty()) {
            throw new ConflictException("Yêu cầu giữ hàng không hợp lệ");
        }
        Set<Long> ids = new HashSet<>();
        for (ReserveItem item : request.items()) {
            if (item.productId() == null || item.quantity() <= 0 || !ids.add(item.productId())) {
                throw new ConflictException("Sản phẩm hoặc số lượng giữ hàng không hợp lệ");
            }
        }
        List<ReserveItem> items = request.items().stream().sorted(Comparator.comparing(ReserveItem::productId)).toList();
        return idempotency.execute("inventory-reserve", request.orderId(), items, ReserveResult.class, () -> {
            lockOperation(request.orderId());
            // Import an existing reservation safely when resuming a pre-upgrade workflow.
            List<StockReservation> old = reservationRepository.findByOrderId(request.orderId());
            if (!old.isEmpty()) {
                Map<Long, Integer> quantities = new TreeMap<>();
                old.forEach(r -> quantities.merge(r.getProductId(), r.getQuantity(), Integer::sum));
                Map<Long, Integer> expected = new TreeMap<>();
                items.forEach(i -> expected.put(i.productId(), i.quantity()));
                if (!quantities.equals(expected)) {
                    throw new ConflictException("Reservation cũ không khớp yêu cầu");
                }
                boolean active = old.stream().noneMatch(r -> r.getStatus() == ReservationStatus.RELEASED);
                return new ReserveResult(active, active ? "OK" : "Reservation đã hoàn", List.of());
            }
            // All products are locked in one deterministic order and one transaction.
            Map<Long, InventoryItem> inventory = new LinkedHashMap<>();
            List<ReserveItem> insufficient = new ArrayList<>();
            for (ReserveItem item : items) {
                InventoryItem inv = lockItem(item.productId());
                inventory.put(item.productId(), inv);
                if (inv.getAvailableQty() < item.quantity()) {
                    insufficient.add(item);
                }
            }
            if (!insufficient.isEmpty()) {
                return new ReserveResult(false, "Không đủ hàng", insufficient);
            }
            for (ReserveItem item : items) {
                InventoryItem inv = inventory.get(item.productId());
                inv.setAvailableQty(inv.getAvailableQty() - item.quantity());
                inv.setReservedQty(Math.addExact(inv.getReservedQty(), item.quantity()));
                itemRepository.save(inv);
                reservationRepository.save(mapper.toReservation(request.orderId(), item));
                movementRepository.save(mapper.toStockMovement(item.productId(), request.orderId(), item.quantity(), StockMovementType.RESERVE));
            }
            return new ReserveResult(true, "OK", List.of());
        });
    }

    @Override
    public StockActionResult commit(StockActionRequest request) {
        return finish(request, ReservationStatus.COMMITTED);
    }

    @Override
    public StockActionResult release(StockActionRequest request) {
        return finish(request, ReservationStatus.RELEASED);
    }

    private StockActionResult finish(StockActionRequest request, ReservationStatus target) {
        return idempotency.execute("inventory-" + target.name(), request.orderId(), request, StockActionResult.class, () -> {
            // Shared lifecycle mutex: reserve, commit and release serialize before reading any rows.
            lockOperation(request.orderId());
            List<StockReservation> rows = reservationRepository.findByOrderId(request.orderId()).stream()
                    .sorted(Comparator.comparing(StockReservation::getProductId)).toList();
            if (rows.isEmpty()) {
                throw new ConflictException("Chưa có reservation cho yêu cầu này");
            }
            for (StockReservation row : rows) {
                if (row.getStatus() == target) {
                    continue;
                }
                if (row.getStatus() != ReservationStatus.RESERVED) {
                    throw new ConflictException("Reservation đã kết thúc theo trạng thái khác");
                }
                InventoryItem inv = lockItem(row.getProductId());
                if (inv.getReservedQty() < row.getQuantity()) {
                    throw new ConflictException("Dữ liệu giữ hàng không nhất quán");
                }
                inv.setReservedQty(inv.getReservedQty() - row.getQuantity());
                if (target == ReservationStatus.RELEASED) {
                    inv.setAvailableQty(Math.addExact(inv.getAvailableQty(), row.getQuantity()));
                }
                itemRepository.save(inv);
                row.setStatus(target);
                reservationRepository.save(row);
                movementRepository.save(mapper.toStockMovement(row.getProductId(), request.orderId(), row.getQuantity(),
                        target == ReservationStatus.COMMITTED ? StockMovementType.COMMIT : StockMovementType.RELEASE));
            }
            return new StockActionResult(true, target.name());
        });
    }

    private void lockOperation(String operationId) {
        jdbc.queryForObject("select 1 from (select pg_advisory_xact_lock(hashtextextended(?, 0))) l",
                Integer.class, "inventory:" + operationId);
    }

    private InventoryItem lockItem(Long productId) {
        return itemRepository.findLockedByProductId(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Tồn kho", productId));
    }
}
